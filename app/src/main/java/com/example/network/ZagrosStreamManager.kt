package com.example.network

import android.content.Context
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.example.data.Camera
import com.example.data.LiveTransportProtocol
import com.example.data.StreamQuality
import com.example.data.ZagrosGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class StreamPlaybackStatus(
    val protocol: LiveTransportProtocol = LiveTransportProtocol.CONNECTING,
    val hasFirstFrame: Boolean = false,
    val retryCount: Int = 0
)

/**
 * Shared OkHttp client configured for fast Zagros gateway probing and fMP4 HLS/MP4 streaming.
 * Relies on Android's res/xml/network_security_config.xml to trust corporate user/system CAs.
 */
object ZagrosNetworkClient {
    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * Queries https://zagros.prod.didenegar.local/api/streams to detect live active producers.
     * Returns null if unreachable (e.g. off corporate LAN), allowing graceful fallback to defaultOnline.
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
 * Production Media3 ExoPlayer controller implementing the mandatory Zagros protocol fallback waterfall:
 *   Tier 1 (Primary):   RTSP over TCP (?video=h264, or &audio=aac only when unmuted on AAC-capable main)
 *   Tier 2 (Fallback):  fMP4 HLS over HTTPS (&mp4=h264)
 *   Tier 3 (Fallback):  Progressive HTTP fMP4
 *   Tier 4 (Fallback):  Offline/Snapshot state with exponential backoff reconnect (3s -> 6s -> 12s -> 20s)
 */
@OptIn(UnstableApi::class)
class ZagrosStreamController(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val okHttpDataSourceFactory = OkHttpDataSource.Factory(ZagrosNetworkClient.okHttpClient)

    private val _status = MutableStateFlow(StreamPlaybackStatus())
    val status: StateFlow<StreamPlaybackStatus> = _status.asStateFlow()

    val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 400,
                    /* maxBufferMs = */ 1500,
                    /* bufferForPlaybackMs = */ 200,
                    /* bufferForPlaybackAfterRebufferMs = */ 400
                )
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        )
        .build()
        .apply {
            playWhenReady = true
            volume = 0f
        }

    private var currentStreamUuid: String? = null
    private var includeAacAudio: Boolean = false
    private var currentTierIndex: Int = 0 // 0 = RTSP, 1 = HLS_FMP4, 2 = HTTP_FMP4
    private var stallWatchdogJob: Job? = null
    private var retryJob: Job? = null
    private var released = false

    private val playerListener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            stallWatchdogJob?.cancel()
            retryJob?.cancel()
            val activeProto = when (currentTierIndex) {
                0 -> LiveTransportProtocol.RTSP
                1 -> LiveTransportProtocol.HLS
                else -> LiveTransportProtocol.MP4
            }
            _status.value = StreamPlaybackStatus(
                protocol = activeProto,
                hasFirstFrame = true,
                retryCount = 0
            )
        }

        override fun onPlayerError(error: PlaybackException) {
            if (!released) {
                advanceFallbackTier()
            }
        }
    }

    init {
        player.addListener(playerListener)
    }

    fun attachTextureView(textureView: TextureView?) {
        if (!released) {
            player.setVideoTextureView(textureView)
        }
    }

    fun start(camera: Camera, quality: StreamQuality, unmuteAudio: Boolean = false) {
        if (released) return
        val uuid = camera.resolveStreamUuid(quality) ?: return
        val allowAac = unmuteAudio && quality == StreamQuality.MAIN && camera.hasAacAudioOnMain

        // Skip restart if already targeting the exact same UUID & audio setting and not offline
        if (uuid == currentStreamUuid &&
            allowAac == includeAacAudio &&
            _status.value.protocol != LiveTransportProtocol.OFFLINE
        ) {
            player.volume = if (allowAac) 1f else 0f
            return
        }

        currentStreamUuid = uuid
        includeAacAudio = allowAac
        currentTierIndex = 0
        player.volume = if (allowAac) 1f else 0f
        retryJob?.cancel()
        prepareCurrentTier()
    }

    fun setMuted(muted: Boolean, camera: Camera, quality: StreamQuality) {
        if (released) return
        val wantAac = !muted && quality == StreamQuality.MAIN && camera.hasAacAudioOnMain
        player.volume = if (wantAac) 1f else 0f
        if (wantAac != includeAacAudio && currentStreamUuid != null) {
            includeAacAudio = wantAac
            currentTierIndex = 0
            prepareCurrentTier()
        }
    }

    fun retryNow() {
        if (released || currentStreamUuid == null) return
        retryJob?.cancel()
        currentTierIndex = 0
        prepareCurrentTier()
    }

    private fun prepareCurrentTier() {
        val uuid = currentStreamUuid ?: return
        if (released) return

        stallWatchdogJob?.cancel()
        _status.value = _status.value.copy(
            protocol = LiveTransportProtocol.CONNECTING,
            hasFirstFrame = false
        )

        val mediaSource = when (currentTierIndex) {
            0 -> {
                val url = ZagrosGateway.rtspUrl(uuid, includeAacAudio)
                RtspMediaSource.Factory()
                    .setForceUseRtpTcp(true)
                    .setTimeoutMs(6_000L)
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

        runCatching {
            player.stop()
            player.setMediaSource(mediaSource)
            player.prepare()
            player.playWhenReady = true
        }.onFailure {
            advanceFallbackTier()
            return
        }

        // Stall watchdog: if no first frame arrives within 6s, cascade to next protocol tier
        stallWatchdogJob = scope.launch {
            delay(6_000L)
            if (!released && !_status.value.hasFirstFrame) {
                advanceFallbackTier()
            }
        }
    }

    private fun advanceFallbackTier() {
        stallWatchdogJob?.cancel()
        if (released) return

        if (currentTierIndex < 2) {
            currentTierIndex += 1
            prepareCurrentTier()
        } else {
            val nextRetry = _status.value.retryCount + 1
            _status.value = StreamPlaybackStatus(
                protocol = LiveTransportProtocol.OFFLINE,
                hasFirstFrame = false,
                retryCount = nextRetry
            )
            player.stop()
            // Exponential backoff reconnect: 3s -> 6s -> 12s -> 20s
            val backoffMs = when (nextRetry) {
                1 -> 3_000L
                2 -> 6_000L
                3 -> 12_000L
                else -> 20_000L
            }
            retryJob?.cancel()
            retryJob = scope.launch {
                delay(backoffMs)
                if (!released && currentStreamUuid != null) {
                    currentTierIndex = 0
                    prepareCurrentTier()
                }
            }
        }
    }

    fun release() {
        if (released) return
        released = true
        stallWatchdogJob?.cancel()
        retryJob?.cancel()
        player.removeListener(playerListener)
        player.setVideoTextureView(null)
        player.release()
    }
}
