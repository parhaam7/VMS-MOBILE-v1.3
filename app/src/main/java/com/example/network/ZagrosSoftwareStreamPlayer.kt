package com.example.network

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.view.TextureView
import com.example.data.Camera
import com.example.data.LiveTransportProtocol
import com.example.data.StreamFailureClass
import com.example.data.StreamQuality
import com.example.data.StreamTelemetry
import com.example.data.ZagrosGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IVLCVout
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

/**
 * Reference-counted shared LibVLC engine with safe JNI pre-loading so LinkageError never triggers
 * LibVLC's internal System.exit(1) on JVM tests or unsupported ABIs.
 */
object ZagrosSoftwareEngine {
    private const val TAG = "ZagrosSoftwareRTSP"

    @Volatile
    private var jniChecked = false
    @Volatile
    private var jniLoaded = false

    private var sharedLibVlc: LibVLC? = null
    private var refCount = 0

    @Synchronized
    fun isAvailable(): Boolean {
        if (jniChecked) return jniLoaded
        jniChecked = true
        jniLoaded = try {
            System.loadLibrary("c++_shared")
            System.loadLibrary("vlc")
            System.loadLibrary("vlcjni")
            true
        } catch (t: Throwable) {
            Log.w(TAG, "LibVLC native libs unavailable on this ABI/runtime: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
        return jniLoaded
    }

    @Synchronized
    fun acquire(context: Context): LibVLC? {
        if (!isAvailable()) return null
        val existing = sharedLibVlc
        if (existing != null) {
            refCount++
            return existing
        }
        return try {
            // CRITICAL: LibVLC constructor mutates the passed list; MUST pass a mutable ArrayList!
            val args = arrayListOf(
                "--quiet",
                "--no-drop-late-frames",
                "--no-skip-frames"
            )
            val created = LibVLC(context.applicationContext, args)
            sharedLibVlc = created
            refCount = 1
            created
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialize shared LibVLC: ${t.message}")
            null
        }
    }

    @Synchronized
    fun release() {
        if (refCount > 0) refCount--
        if (refCount == 0) {
            val inst = sharedLibVlc
            sharedLibVlc = null
            if (inst != null) {
                runCatching { inst.release() }
            }
        }
    }
}

/**
 * Bounded LibVLC software (avcodec) RTSP/TCP player for lightweight Sub/Mobile streams.
 * Follows Section 4 of VMS Android Debug Handoff:
 * - Exact options: :codec=avcodec, :avcodec-threads=2, :rtsp-tcp, :network-caching=1000, :no-audio, :no-spu
 * - True frame-advancement LIVE gating via displayedPictures counter
 * - 14s startup timeout, 12s post-first-frame stall watchdog, 5/15/30/60s backoff with jitter
 * - Aspect-ratio-preserving Matrix transform on TextureView (letterboxing, zero stretching)
 */
class ZagrosSoftwareStreamController(
    context: Context,
    private val scope: CoroutineScope
) {
    companion object {
        private const val TAG = "ZagrosSoftwareRTSP"
        private const val STARTUP_TIMEOUT_MS = 14_000L
        private const val STALL_TIMEOUT_MS = 12_000L
        private const val HEALTHY_RESET_MS = 30_000L
        private val BACKOFF_MS = longArrayOf(5_000L, 15_000L, 30_000L, 60_000L)
        private val sessionGen = AtomicLong(10_000L)
    }

    private val appContext = context.applicationContext
    private val _telemetry = MutableStateFlow(StreamTelemetry(decoderName = "libvlc/avcodec"))
    val telemetry: StateFlow<StreamTelemetry> = _telemetry.asStateFlow()

    private var activeSessionId: Long = 0L
    private var textureView: TextureView? = null
    private var videoW = 0
    private var videoH = 0
    private var sessionJob: Job? = null
    private var activeCamera: Camera? = null
    private var activeQuality: StreamQuality = StreamQuality.SUB
    private var activeStaggerMs: Long = 0L

    @Volatile
    private var released = false

    fun attachTextureView(view: TextureView?) {
        textureView = view
        if (view != null) {
            view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                    applyAspectFitTransform(view, videoW, videoH)
                }
                override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                    applyAspectFitTransform(view, videoW, videoH)
                }
                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true
                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
            }
            applyAspectFitTransform(view, videoW, videoH)
        }
    }

    fun start(camera: Camera, quality: StreamQuality, staggerDelayMs: Long = 0L) {
        if (released) return
        activeCamera = camera
        activeQuality = quality
        activeStaggerMs = staggerDelayMs
        restartSession(staggerDelayMs)
    }

    fun retryNow() {
        if (released) return
        restartSession(0L)
    }

    fun pauseForBackground() {
        activeSessionId = sessionGen.incrementAndGet()
        sessionJob?.cancel()
        sessionJob = null
    }

    fun resumeFromForeground() {
        if (released || activeCamera == null) return
        restartSession(activeStaggerMs)
    }

    private fun restartSession(staggerMs: Long) {
        val cam = activeCamera ?: return
        val (uuid, resolvedProfile) = cam.resolveStreamProfile(activeQuality, isSolo = false)
        if (uuid == null) return

        val mySessionId = sessionGen.incrementAndGet()
        activeSessionId = mySessionId
        sessionJob?.cancel()

        sessionJob = scope.launch {
            if (staggerMs > 0L) delay(staggerMs)
            if (mySessionId != activeSessionId || released) return@launch

            var retryCount = 0
            while (isActive && mySessionId == activeSessionId && !released) {
                val startElapsed = SystemClock.elapsedRealtime()
                _telemetry.value = StreamTelemetry(
                    cameraId = cam.id,
                    sessionId = mySessionId,
                    profile = resolvedProfile,
                    protocol = LiveTransportProtocol.CONNECTING,
                    hasFirstFrame = false,
                    decoderName = "libvlc/avcodec",
                    retryCount = retryCount
                )

                val dnsOk = ZagrosDnsPrecheck.canResolveGateway()
                if (!dnsOk) {
                    val baseDelay = BACKOFF_MS[retryCount.coerceAtMost(BACKOFF_MS.lastIndex)]
                    val jitter = Random.nextLong(0L, 1_200L)
                    val waitBackoff = baseDelay + jitter
                    retryCount++
                    _telemetry.value = _telemetry.value.copy(
                        protocol = LiveTransportProtocol.OFFLINE,
                        hasFirstFrame = false,
                        failureClass = StreamFailureClass.DNS_UNREACHABLE,
                        retryCount = retryCount,
                        retryDelayMs = waitBackoff,
                        errorDetail = "LAN host unreachable (DNS)"
                    )
                    delay(waitBackoff)
                    continue
                }

                val libVlc = ZagrosSoftwareEngine.acquire(appContext)
                if (libVlc == null) {
                    _telemetry.value = _telemetry.value.copy(
                        protocol = LiveTransportProtocol.OFFLINE,
                        failureClass = StreamFailureClass.DECODER_RESOURCE,
                        errorDetail = "LibVLC unavailable"
                    )
                    return@launch
                }

                var player: MediaPlayer? = null
                var media: Media? = null
                var voutCallback: IVLCVout.OnNewVideoLayoutListener? = null
                var sessionError: StreamFailureClass? = null

                try {
                    val rtspUri = Uri.parse(ZagrosGateway.rtspUrl(uuid))
                    media = Media(libVlc, rtspUri).apply {
                        addOption(":codec=avcodec")
                        addOption(":avcodec-threads=2")
                        addOption(":rtsp-tcp")
                        addOption(":network-caching=1000")
                        addOption(":no-audio")
                        addOption(":no-spu")
                    }
                    player = MediaPlayer(libVlc)
                    player.media = media

                    // Wait briefly until TextureView is laid out & available
                    var waitMs = 0L
                    while (textureView?.isAvailable != true && waitMs < 4_000L && isActive && mySessionId == activeSessionId) {
                        delay(80L)
                        waitMs += 80L
                    }
                    val tv = textureView
                    if (tv == null || !tv.isAvailable || mySessionId != activeSessionId) {
                        sessionError = StreamFailureClass.STALL_TIMEOUT
                    } else {
                        val vout = player.vlcVout
                        voutCallback = IVLCVout.OnNewVideoLayoutListener { _, width, height, _, _, _, _ ->
                            if (mySessionId == activeSessionId && width > 0 && height > 0) {
                                videoW = width
                                videoH = height
                                tv.post { applyAspectFitTransform(tv, width, height) }
                                _telemetry.value = _telemetry.value.copy(videoWidth = width, videoHeight = height)
                            }
                        }

                        var vlcFatal = false
                        player.setEventListener { ev ->
                            if (mySessionId != activeSessionId) return@setEventListener
                            if (ev.type == MediaPlayer.Event.EncounteredError || ev.type == MediaPlayer.Event.EndReached) {
                                vlcFatal = true
                            }
                        }

                        withContext(Dispatchers.Main) {
                            vout.setVideoView(tv)
                            vout.setWindowSize(tv.width.coerceAtLeast(1), tv.height.coerceAtLeast(1))
                            vout.attachViews(voutCallback)
                            player.play()
                        }

                        var firstFrameSeen = false
                        var firstFrameAt = 0L
                        var lastPictures = 0
                        var lastAdvanceAt = SystemClock.elapsedRealtime()
                        var lastLogAt = lastAdvanceAt

                        while (isActive && mySessionId == activeSessionId && !released && !vlcFatal) {
                            delay(1_000L)
                            val now = SystemClock.elapsedRealtime()
                            val currentTv = textureView
                            if (currentTv != null && currentTv.width > 0 && currentTv.height > 0) {
                                withContext(Dispatchers.Main) {
                                    runCatching { vout.setWindowSize(currentTv.width, currentTv.height) }
                                }
                            }
                            val pics = runCatching { media.stats?.displayedPictures ?: 0 }.getOrDefault(0)
                            val lost = runCatching { media.stats?.lostPictures ?: 0 }.getOrDefault(0)

                            if (pics > lastPictures) {
                                lastPictures = pics
                                lastAdvanceAt = now
                                if (!firstFrameSeen) {
                                    firstFrameSeen = true
                                    firstFrameAt = now
                                    val ffMs = now - startElapsed
                                    _telemetry.value = _telemetry.value.copy(
                                        protocol = LiveTransportProtocol.RTSP_SW,
                                        hasFirstFrame = true,
                                        firstFrameMs = ffMs,
                                        renderedFrames = pics.toLong(),
                                        droppedFrames = lost.toLong(),
                                        failureClass = StreamFailureClass.NONE,
                                        retryDelayMs = 0L
                                    )
                                    Log.i(TAG, "first_frame cameraId=${cam.id} sessionId=$mySessionId profile=${resolvedProfile.code} decoder=libvlc/avcodec firstFrameMs=$ffMs")
                                } else {
                                    if (now - firstFrameAt >= HEALTHY_RESET_MS && retryCount > 0) {
                                        retryCount = 0
                                    }
                                    val elapsed = (now - firstFrameAt).coerceAtLeast(1L)
                                    val fps = (pics * 1000f) / elapsed.toFloat()
                                    _telemetry.value = _telemetry.value.copy(
                                        protocol = LiveTransportProtocol.RTSP_SW,
                                        hasFirstFrame = true,
                                        renderedFrames = pics.toLong(),
                                        droppedFrames = lost.toLong(),
                                        measuredFps = fps,
                                        elapsedMs = elapsed,
                                        retryCount = retryCount
                                    )
                                }
                                if (now - lastLogAt >= 30_000L) {
                                    lastLogAt = now
                                    Log.i(TAG, "health cameraId=${cam.id} sessionId=$mySessionId renderedFrames=$pics droppedFrames=$lost elapsedMs=${now - firstFrameAt}")
                                }
                            } else {
                                if (!firstFrameSeen && now - startElapsed >= STARTUP_TIMEOUT_MS) {
                                    sessionError = StreamFailureClass.STALL_TIMEOUT
                                    break
                                }
                                if (firstFrameSeen && now - lastAdvanceAt >= STALL_TIMEOUT_MS) {
                                    sessionError = StreamFailureClass.STALL_TIMEOUT
                                    break
                                }
                            }
                        }

                        if (vlcFatal && sessionError == null) {
                            sessionError = StreamFailureClass.NETWORK_TRANSPORT
                        }
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "LibVLC session error cameraId=${cam.id}: ${t.message}")
                    sessionError = StreamFailureClass.NETWORK_TRANSPORT
                } finally {
                    withContext(NonCancellable) {
                        val p = player
                        val m = media
                        if (p != null) {
                            withContext(Dispatchers.Main) {
                                runCatching {
                                    p.setEventListener(null)
                                    if (p.vlcVout.areViewsAttached()) {
                                        p.vlcVout.detachViews()
                                    }
                                }
                            }
                            withContext(Dispatchers.IO) {
                                runCatching { p.stop() }
                                runCatching { p.release() }
                            }
                        }
                        if (m != null) {
                            withContext(Dispatchers.IO) {
                                runCatching { m.release() }
                            }
                        }
                        ZagrosSoftwareEngine.release()
                    }
                }

                if (mySessionId != activeSessionId || released) break

                val baseDelay = BACKOFF_MS[retryCount.coerceAtMost(BACKOFF_MS.lastIndex)]
                val jitter = Random.nextLong(0L, 1_200L)
                val waitBackoff = baseDelay + jitter
                retryCount++

                _telemetry.value = _telemetry.value.copy(
                    protocol = LiveTransportProtocol.OFFLINE,
                    hasFirstFrame = false,
                    failureClass = sessionError ?: StreamFailureClass.NETWORK_TRANSPORT,
                    retryCount = retryCount,
                    retryDelayMs = waitBackoff
                )
                Log.w(TAG, "retry cameraId=${cam.id} sessionId=$mySessionId failure=${sessionError} retryDelayMs=$waitBackoff")
                delay(waitBackoff)
            }
        }
    }

    private fun applyAspectFitTransform(view: TextureView, vw: Int, vh: Int) {
        if (vw <= 0 || vh <= 0 || view.width <= 0 || view.height <= 0) return
        val viewW = view.width.toFloat()
        val viewH = view.height.toFloat()
        val videoAspect = vw.toFloat() / vh.toFloat()
        val viewAspect = viewW / viewH

        val scaleX: Float
        val scaleY: Float
        if (videoAspect > viewAspect) {
            // Video is wider than view (e.g. 16:9 inside portrait) -> letterbox top & bottom
            scaleX = 1f
            scaleY = viewAspect / videoAspect
        } else {
            // Video is taller than view -> pillarbox left & right
            scaleX = videoAspect / viewAspect
            scaleY = 1f
        }
        val matrix = Matrix().apply {
            setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
        }
        view.setTransform(matrix)
    }

    fun release() {
        if (released) return
        released = true
        activeSessionId = sessionGen.incrementAndGet()
        sessionJob?.cancel()
        sessionJob = null
        textureView = null
    }
}
