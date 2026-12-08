package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.example.data.Camera
import com.example.data.LiveTransportProtocol
import com.example.data.StreamFailureClass
import com.example.data.StreamQuality
import com.example.data.StreamTelemetry
import com.example.data.ZagrosGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLHandshakeException
import kotlin.random.Random

/**
 * Lightweight cached DNS reachability probe for zagros.prod.didenegar.local.
 * Prevents hammering ExoPlayer across RTSP -> HLS -> MP4 tiers (and logging repeated
 * E/ExoPlayerImplInternal UnknownHostException errors) when the device is off corporate LAN.
 * Automatically invalidated when ConnectivityManager reports a network switch.
 */
object ZagrosDnsPrecheck {
    private const val CACHE_TTL_MS = 5_000L

    @Volatile
    private var lastCheckedAtMs: Long = 0L

    @Volatile
    private var lastReachable: Boolean? = null

    fun isLastKnownReachable(): Boolean = lastReachable != false

    fun invalidate() {
        lastCheckedAtMs = 0L
        lastReachable = null
    }

    suspend fun canResolveGateway(): Boolean {
        val now = SystemClock.elapsedRealtime()
        val cached = lastReachable
        if (cached != null && now - lastCheckedAtMs < CACHE_TTL_MS) {
            return cached
        }
        val resolved = withContext(Dispatchers.IO) {
            runCatching {
                InetAddress.getByName(ZagrosGateway.HOST)
                true
            }.getOrDefault(false)
        }
        lastReachable = resolved
        lastCheckedAtMs = SystemClock.elapsedRealtime()
        return resolved
    }
}

/**
 * Shared OkHttp client configured for Zagros gateway probing and fMP4 HLS/MP4 streaming.
 * Relies on Android's res/xml/network_security_config.xml for corporate CA & hostname verification.
 */
object ZagrosNetworkClient {
    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * Queries https://zagros.prod.didenegar.local/api/streams to detect active producers.
     * Returns null if unreachable (e.g. off corporate LAN), allowing graceful fallback.
     */
    suspend fun fetchOnlineStreamIds(): Set<String>? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(ZagrosGateway.STREAMS_STATUS_URL)
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val root = JSONObject(body)
                val online = mutableSetOf<String>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val uuid = keys.next()
                    val obj = root.optJSONObject(uuid) ?: continue
                    val producers = obj.optJSONArray("producers") ?: continue
                    var hasMedia = false
                    for (i in 0 until producers.length()) {
                        val p = producers.optJSONObject(i) ?: continue
                        val medias = p.optJSONArray("medias")
                        if (medias != null && medias.length() > 0) {
                            hasMedia = true
                            break
                        }
                    }
                    if (hasMedia) online.add(uuid)
                }
                online
            }
        }.getOrNull()
    }
}

/**
 * Tracks Android network availability changes (Wi-Fi / Ethernet / VPN switches) via ConnectivityManager
 * so offline camera tiles recover cleanly in staggered fashion when corporate LAN returns.
 */
class ZagrosNetworkMonitor(context: Context) {
    private val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val _networkGeneration = MutableStateFlow(0)
    val networkGeneration: StateFlow<Int> = _networkGeneration.asStateFlow()

    private var registered = false
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            ZagrosDnsPrecheck.invalidate()
            _networkGeneration.value += 1
        }
    }

    fun start() {
        val manager = cm ?: return
        if (registered) return
        runCatching {
            manager.registerDefaultNetworkCallback(callback)
            registered = true
        }.onFailure {
            runCatching {
                val req = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                manager.registerNetworkCallback(req, callback)
                registered = true
            }
        }
    }

    fun stop() {
        val manager = cm ?: return
        if (!registered) return
        runCatching { manager.unregisterNetworkCallback(callback) }
        registered = false
    }
}

/**
 * Production Media3 ExoPlayer controller implementing the VMS Android Debug & Mobile Handoff:
 * - Tier 1: Bare RTSP over TCP (`rtsp://zagros.prod.didenegar.local:8554/<uuid>`, NO query params!)
 * - Tier 2: fMP4 HLS over HTTPS (`&mp4=h264`)
 * - Tier 3: Progressive HTTP fMP4
 * - Audio suppressed via TrackSelectionParameters in Grid; enabled only in Solo on AAC-capable Main
 * - Exact tuned buffers: 1500/5000/350/850 ms, RTSP timeout 10s, startup deadline 14s
 * - Independent post-first-frame frame-advancement stall watchdog (12s)
 * - Decoder-resource failures separated from transport fallback & reported to DecoderBudgetScheduler
 * - Monotonic sessionId guard drops stale callbacks after layout/solo/lifecycle transitions
 * - Independent per-camera backoff 5s / 15s / 30s / 60s + jitter, reset after 30s healthy playback
 */
@OptIn(UnstableApi::class)
class ZagrosStreamController(
    context: Context,
    private val scope: CoroutineScope,
    private val onDecoderExhaustion: ((Camera) -> Unit)? = null
) {
    companion object {
        private const val TAG = "ZagrosLive"
        private const val STARTUP_TIMEOUT_MS = 14_000L
        private const val STALL_TIMEOUT_MS = 12_000L
        private const val HEALTHY_RESET_MS = 30_000L
        private val BACKOFF_MS = longArrayOf(5_000L, 15_000L, 30_000L, 60_000L)
        private val sessionGen = AtomicLong(1L)
    }

    private val appContext = context.applicationContext
    private val okHttpDataSourceFactory = OkHttpDataSource.Factory(ZagrosNetworkClient.okHttpClient)

    private val _telemetry = MutableStateFlow(StreamTelemetry())
    val telemetry: StateFlow<StreamTelemetry> = _telemetry.asStateFlow()

    val player: ExoPlayer = ExoPlayer.Builder(
        appContext,
        DefaultRenderersFactory(appContext).setEnableDecoderFallback(true)
    )
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 1_500,
                    /* maxBufferMs = */ 5_000,
                    /* bufferForPlaybackMs = */ 350,
                    /* bufferForPlaybackAfterRebufferMs = */ 850
                )
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        )
        .build()
        .apply {
            playWhenReady = true
            volume = 0f
        }

    private var activeSessionId: Long = 0L
    private var currentCamera: Camera? = null
    private var currentStreamUuid: String? = null
    private var currentProfile: StreamQuality = StreamQuality.SUB
    private var allowSoloAudio: Boolean = false
    private var currentTierIndex: Int = 0 // 0 = RTSP, 1 = HLS_FMP4, 2 = HTTP_FMP4
    private var retryCount: Int = 0
    private var startElapsedMs: Long = 0L
    private var firstFrameElapsedMs: Long = 0L
    private var staggerMs: Long = 0L

    private var startupJob: Job? = null
    private var stallMonitorJob: Job? = null
    private var retryJob: Job? = null
    private var pausedByLifecycle = false
    private var released = false

    private val analyticsListener = object : AnalyticsListener {
        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            if (released || activeSessionId == 0L) return
            _telemetry.value = _telemetry.value.copy(decoderName = decoderName)
            Log.i(TAG, "decoder cameraId=${currentCamera?.id} sessionId=$activeSessionId decoder=$decoderName")
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            if (released || pausedByLifecycle) return
            val sid = activeSessionId
            startupJob?.cancel()
            retryJob?.cancel()

            val now = SystemClock.elapsedRealtime()
            firstFrameElapsedMs = now
            val ffMs = (now - startElapsedMs).coerceAtLeast(0L)
            val proto = protocolForTier(currentTierIndex)
            val counters = player.videoDecoderCounters

            _telemetry.value = _telemetry.value.copy(
                sessionId = sid,
                protocol = proto,
                hasFirstFrame = true,
                firstFrameMs = ffMs,
                renderedFrames = (counters?.renderedOutputBufferCount ?: 1).toLong(),
                droppedFrames = (counters?.droppedBufferCount ?: 0).toLong(),
                failureClass = StreamFailureClass.NONE,
                retryDelayMs = 0L,
                errorDetail = null
            )
            Log.i(
                TAG,
                "first_frame cameraId=${currentCamera?.id} sessionId=$sid profile=${currentProfile.code} " +
                    "protocol=${proto.badge} decoder=${_telemetry.value.decoderName} firstFrameMs=$ffMs"
            )
            startFrameAdvancementWatchdog(sid)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (released || videoSize.width <= 0 || videoSize.height <= 0) return
            _telemetry.value = _telemetry.value.copy(
                videoWidth = videoSize.width,
                videoHeight = videoSize.height
            )
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (released || pausedByLifecycle) return
            if (playbackState == Player.STATE_ENDED && currentStreamUuid != null) {
                handleTransportFailure(activeSessionId, StreamFailureClass.SOURCE_UNAVAILABLE, "Stream ended")
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (released || pausedByLifecycle) return
            val sid = activeSessionId
            val failureClass = classifyException(error)
            Log.w(
                TAG,
                "error cameraId=${currentCamera?.id} sessionId=$sid tier=${protocolForTier(currentTierIndex).badge} " +
                    "code=${error.errorCodeName} failureClass=$failureClass msg=${error.message}"
            )

            if (failureClass == StreamFailureClass.DECODER_RESOURCE) {
                // Separate decoder exhaustion from transport fallback:
                // Free decoder slot immediately, notify scheduler, and retry same tier after backoff.
                startupJob?.cancel()
                stallMonitorJob?.cancel()
                player.stop()
                player.clearMediaItems()
                currentCamera?.let { onDecoderExhaustion?.invoke(it) }
                scheduleBackoffRetry(sid, sameTier = true, failureClass = failureClass, detail = error.errorCodeName)
            } else if (failureClass == StreamFailureClass.DNS_UNREACHABLE) {
                // Unresolvable gateway hostname affects all 3 tiers identically; jump directly to backoff.
                startupJob?.cancel()
                stallMonitorJob?.cancel()
                scheduleBackoffRetry(sid, sameTier = false, failureClass = failureClass, detail = "LAN host unreachable (DNS)")
            } else {
                handleTransportFailure(sid, failureClass, error.errorCodeName)
            }
        }
    }

    init {
        player.addListener(playerListener)
        player.addAnalyticsListener(analyticsListener)
    }

    fun start(
        camera: Camera,
        quality: StreamQuality,
        isSolo: Boolean,
        unmuteAudio: Boolean = false,
        staggerDelayMs: Long = 0L
    ) {
        if (released) return
        val (uuid, resolvedProfile) = camera.resolveStreamProfile(quality, isSolo = isSolo)
        if (uuid == null) return

        val wantAudio = isSolo && unmuteAudio && resolvedProfile == StreamQuality.MAIN && camera.hasAacAudioOnMain

        if (uuid == currentStreamUuid &&
            wantAudio == allowSoloAudio &&
            currentCamera?.id == camera.id &&
            !pausedByLifecycle &&
            _telemetry.value.protocol != LiveTransportProtocol.OFFLINE
        ) {
            applyAudioTrackPolicy(wantAudio)
            return
        }

        currentCamera = camera
        currentStreamUuid = uuid
        currentProfile = resolvedProfile
        allowSoloAudio = wantAudio
        staggerMs = staggerDelayMs
        currentTierIndex = 0
        retryCount = 0
        pausedByLifecycle = false

        val sid = sessionGen.incrementAndGet()
        activeSessionId = sid
        cancelAllJobs()
        applyAudioTrackPolicy(wantAudio)

        if (staggerDelayMs > 0L) {
            _telemetry.value = StreamTelemetry(
                cameraId = camera.id,
                sessionId = sid,
                profile = resolvedProfile,
                protocol = LiveTransportProtocol.CONNECTING
            )
            startupJob = scope.launch {
                delay(staggerDelayMs)
                if (!released && !pausedByLifecycle && activeSessionId == sid) {
                    prepareCurrentTier(sid)
                }
            }
        } else {
            prepareCurrentTier(sid)
        }
    }

    fun retryNow() {
        if (released || currentStreamUuid == null || currentCamera == null) return
        pausedByLifecycle = false
        val sid = sessionGen.incrementAndGet()
        activeSessionId = sid
        cancelAllJobs()
        currentTierIndex = 0
        retryCount = 0
        prepareCurrentTier(sid)
    }

    fun pauseForBackground() {
        if (released || pausedByLifecycle) return
        pausedByLifecycle = true
        activeSessionId = sessionGen.incrementAndGet()
        cancelAllJobs()
        player.stop()
        player.clearMediaItems()
    }

    fun resumeFromForeground() {
        if (released || !pausedByLifecycle) return
        pausedByLifecycle = false
        if (currentCamera != null && currentStreamUuid != null) {
            val sid = sessionGen.incrementAndGet()
            activeSessionId = sid
            currentTierIndex = 0
            startupJob = scope.launch {
                if (staggerMs > 0L) delay(staggerMs)
                if (!released && !pausedByLifecycle && activeSessionId == sid) {
                    prepareCurrentTier(sid)
                }
            }
        }
    }

    private fun applyAudioTrackPolicy(enableAudio: Boolean) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, !enableAudio)
            .build()
        player.volume = if (enableAudio) 1f else 0f
    }

    private fun prepareCurrentTier(sid: Long) {
        val uuid = currentStreamUuid ?: return
        val cam = currentCamera ?: return
        if (released || pausedByLifecycle || sid != activeSessionId) return

        startupJob?.cancel()
        stallMonitorJob?.cancel()
        startElapsedMs = SystemClock.elapsedRealtime()
        firstFrameElapsedMs = 0L

        _telemetry.value = _telemetry.value.copy(
            cameraId = cam.id,
            sessionId = sid,
            profile = currentProfile,
            protocol = LiveTransportProtocol.CONNECTING,
            hasFirstFrame = false,
            retryCount = retryCount
        )

        // Pre-flight DNS check avoids spamming ExoPlayerImplInternal UnknownHostException off-LAN
        startupJob = scope.launch {
            val dnsOk = ZagrosDnsPrecheck.canResolveGateway()
            if (released || pausedByLifecycle || sid != activeSessionId) return@launch
            if (!dnsOk) {
                scheduleBackoffRetry(
                    sid = sid,
                    sameTier = false,
                    failureClass = StreamFailureClass.DNS_UNREACHABLE,
                    detail = "LAN host unreachable (DNS)"
                )
                return@launch
            }

            val mediaSource = when (currentTierIndex) {
                0 -> {
                    // Bare RTSP/TCP URL (NO ?video=h264 query — fixes Media3 1.4.1 / go2rtc SETUP 400)
                    val url = ZagrosGateway.rtspUrl(uuid)
                    RtspMediaSource.Factory()
                        .setForceUseRtpTcp(true)
                        .setTimeoutMs(10_000L)
                        .createMediaSource(MediaItem.fromUri(url))
                }
                1 -> {
                    val url = ZagrosGateway.hlsFmp4Url(uuid)
                    HlsMediaSource.Factory(okHttpDataSourceFactory)
                        .setAllowChunklessPreparation(true)
                        .createMediaSource(MediaItem.fromUri(url))
                }
                else -> {
                    val url = ZagrosGateway.httpFmp4Url(uuid)
                    ProgressiveMediaSource.Factory(okHttpDataSourceFactory)
                        .createMediaSource(MediaItem.fromUri(url))
                }
            }

            val prepared = runCatching {
                applyAudioTrackPolicy(allowSoloAudio)
                player.stop()
                player.setMediaSource(mediaSource)
                player.prepare()
                player.playWhenReady = true
            }
            if (prepared.isFailure) {
                handleTransportFailure(
                    sid,
                    StreamFailureClass.NETWORK_TRANSPORT,
                    prepared.exceptionOrNull()?.message ?: "Prepare failed"
                )
                return@launch
            }

            // 14-second startup watchdog strictly gated on first rendered frame
            delay(STARTUP_TIMEOUT_MS)
            if (!released && !pausedByLifecycle && sid == activeSessionId && !_telemetry.value.hasFirstFrame) {
                handleTransportFailure(sid, StreamFailureClass.STALL_TIMEOUT, "First frame timeout (${STARTUP_TIMEOUT_MS}ms)")
            }
        }
    }

    private fun startFrameAdvancementWatchdog(sid: Long) {
        stallMonitorJob?.cancel()
        stallMonitorJob = scope.launch {
            var lastRendered = (player.videoDecoderCounters?.renderedOutputBufferCount ?: 0).toLong()
            var lastAdvanceAt = SystemClock.elapsedRealtime()
            var lastLogAt = lastAdvanceAt

            while (isActive && !released && !pausedByLifecycle && sid == activeSessionId) {
                delay(1_000L)
                val now = SystemClock.elapsedRealtime()
                val counters = player.videoDecoderCounters
                val rendered = (counters?.renderedOutputBufferCount ?: 0).toLong()
                val dropped = (counters?.droppedBufferCount ?: 0).toLong()

                if (rendered > lastRendered) {
                    lastRendered = rendered
                    lastAdvanceAt = now
                    if (firstFrameElapsedMs > 0L && now - firstFrameElapsedMs >= HEALTHY_RESET_MS && retryCount > 0) {
                        retryCount = 0
                    }
                    val elapsed = if (firstFrameElapsedMs > 0L) (now - firstFrameElapsedMs).coerceAtLeast(1L) else 1L
                    val fps = (rendered * 1000f) / elapsed.toFloat()
                    _telemetry.value = _telemetry.value.copy(
                        renderedFrames = rendered,
                        droppedFrames = dropped,
                        measuredFps = fps,
                        elapsedMs = elapsed,
                        retryCount = retryCount
                    )
                    if (now - lastLogAt >= 30_000L) {
                        lastLogAt = now
                        Log.i(
                            TAG,
                            "health cameraId=${currentCamera?.id} sessionId=$sid profile=${currentProfile.code} " +
                                "protocol=${_telemetry.value.protocol.badge} decoder=${_telemetry.value.decoderName} " +
                                "resolution=${_telemetry.value.videoWidth}x${_telemetry.value.videoHeight} " +
                                "renderedFrames=$rendered droppedFrames=$dropped elapsedMs=$elapsed"
                        )
                    }
                } else if (now - lastAdvanceAt >= STALL_TIMEOUT_MS) {
                    Log.w(TAG, "stall cameraId=${currentCamera?.id} sessionId=$sid noFrameAdvanceMs=${now - lastAdvanceAt}")
                    handleTransportFailure(sid, StreamFailureClass.STALL_TIMEOUT, "Video frame stalled >12s")
                    break
                }
            }
        }
    }

    private fun handleTransportFailure(sid: Long, failureClass: StreamFailureClass, detail: String?) {
        if (released || pausedByLifecycle || sid != activeSessionId) return
        startupJob?.cancel()
        stallMonitorJob?.cancel()

        if (currentTierIndex < 2) {
            currentTierIndex += 1
            prepareCurrentTier(sid)
        } else {
            scheduleBackoffRetry(sid, sameTier = false, failureClass = failureClass, detail = detail)
        }
    }

    private fun scheduleBackoffRetry(
        sid: Long,
        sameTier: Boolean,
        failureClass: StreamFailureClass,
        detail: String?
    ) {
        if (released || pausedByLifecycle || sid != activeSessionId) return
        player.stop()
        player.clearMediaItems()

        val baseDelay = BACKOFF_MS[retryCount.coerceAtMost(BACKOFF_MS.lastIndex)]
        val jitter = Random.nextLong(0L, 1_200L)
        val waitMs = baseDelay + jitter
        retryCount++

        _telemetry.value = _telemetry.value.copy(
            protocol = LiveTransportProtocol.OFFLINE,
            hasFirstFrame = false,
            failureClass = failureClass,
            retryCount = retryCount,
            retryDelayMs = waitMs,
            errorDetail = detail
        )
        Log.w(TAG, "offline cameraId=${currentCamera?.id} sessionId=$sid failureClass=$failureClass retryDelayMs=$waitMs detail=$detail")

        retryJob?.cancel()
        retryJob = scope.launch {
            delay(waitMs)
            if (!released && !pausedByLifecycle && sid == activeSessionId && currentStreamUuid != null) {
                if (!sameTier) currentTierIndex = 0
                prepareCurrentTier(sid)
            }
        }
    }

    private fun classifyException(error: PlaybackException): StreamFailureClass {
        val code = error.errorCode
        if (code in PlaybackException.ERROR_CODE_DECODER_INIT_FAILED..PlaybackException.ERROR_CODE_DECODING_FAILED) {
            return StreamFailureClass.DECODER_RESOURCE
        }
        var cause: Throwable? = error.cause
        while (cause != null) {
            if (cause is SSLHandshakeException) return StreamFailureClass.TLS_ERROR
            if (cause is UnknownHostException) return StreamFailureClass.DNS_UNREACHABLE
            cause = cause.cause
        }
        if (code == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
            code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED
        ) {
            return StreamFailureClass.SOURCE_UNAVAILABLE
        }
        return StreamFailureClass.NETWORK_TRANSPORT
    }

    private fun protocolForTier(tier: Int): LiveTransportProtocol = when (tier) {
        0 -> LiveTransportProtocol.RTSP
        1 -> LiveTransportProtocol.HLS
        else -> LiveTransportProtocol.MP4
    }

    private fun cancelAllJobs() {
        startupJob?.cancel()
        stallMonitorJob?.cancel()
        retryJob?.cancel()
    }

    fun release() {
        if (released) return
        released = true
        activeSessionId = sessionGen.incrementAndGet()
        cancelAllJobs()
        player.removeListener(playerListener)
        player.removeAnalyticsListener(analyticsListener)
        player.release()
    }
}
