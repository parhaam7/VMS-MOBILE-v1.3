package com.example.ui.live

import android.view.LayoutInflater
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.Camera
import com.example.data.LiveSlot
import com.example.data.LiveTransportProtocol
import com.example.data.PlaybackCatalog
import com.example.data.StreamFailureClass
import com.example.data.StreamQuality
import com.example.data.StreamTelemetry
import com.example.data.ZagrosGateway
import com.example.network.DecoderBudgetScheduler
import com.example.network.StreamBackend
import com.example.network.ZagrosDnsPrecheck
import com.example.network.ZagrosSoftwareStreamController
import com.example.network.ZagrosStreamController
import com.example.ui.components.PulsingLiveDot
import com.example.ui.theme.VmsColors
import com.example.ui.theme.VmsMonoStyle
import java.util.Locale

@Composable
fun LiveCameraTile(
    slot: LiveSlot,
    camera: Camera?,
    isSelected: Boolean,
    isSolo: Boolean,
    isStreamActive: Boolean,
    backend: StreamBackend,
    staggerDelayMs: Long,
    networkGeneration: Int,
    activeGridLiveCount: Int,
    showLabels: Boolean,
    topOverlayInset: Dp,
    bottomOverlayInset: Dp,
    motionClockSec: Float,
    bandwidthHistory: List<Float>,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onEmptyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pingAlpha = remember { Animatable(0f) }

    LaunchedEffect(slot.pingNonce) {
        if (slot.pingNonce > 0) {
            pingAlpha.snapTo(1f)
            pingAlpha.animateTo(0f, tween(900))
        }
    }

    val borderColor = when {
        pingAlpha.value > 0.05f -> VmsColors.BrandCrimson.copy(alpha = pingAlpha.value)
        isSelected && !isSolo -> Color.White.copy(alpha = 0.45f)
        else -> Color.White.copy(alpha = 0.10f)
    }

    // Bug 6: Perfectly rectangular (square-cornered, 0dp radius) camera frames on black canvas
    Box(
        modifier = modifier
            .clip(RectangleShape)
            .background(Color.Black)
            .border(if (isSelected && !isSolo) 1.5.dp else 0.5.dp, borderColor, RectangleShape)
            .testTag("live_tile_${slot.index}")
            .pointerInput(camera?.id, isSolo) {
                detectTapGestures(
                    onTap = {
                        if (camera == null) onEmptyClick() else onTap()
                    },
                    onDoubleTap = {
                        if (camera != null) onDoubleTap()
                    }
                )
            }
    ) {
        if (camera == null) {
            EmptySlotContent()
        } else {
            val (_, resolvedProfile) = camera.resolveStreamProfile(slot.fx.stream, isSolo = isSolo)
            val telemetry = if (camera.isLiveStream && isStreamActive) {
                if (!isSolo && backend == StreamBackend.LIBVLC_SW) {
                    ZagrosSoftwareVideoSurface(
                        camera = camera,
                        quality = slot.fx.stream,
                        staggerDelayMs = staggerDelayMs,
                        networkGeneration = networkGeneration,
                        topOverlayInset = topOverlayInset,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    ZagrosMedia3VideoSurface(
                        camera = camera,
                        quality = slot.fx.stream,
                        isSolo = isSolo,
                        unmuteAudio = isSolo && slot.fx.audioUnmuted,
                        staggerDelayMs = staggerDelayMs,
                        networkGeneration = networkGeneration,
                        activeGridLiveCount = activeGridLiveCount,
                        topOverlayInset = topOverlayInset,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                StaticOrPosterFeed(camera = camera, modifier = Modifier.fillMaxSize())
                if (!camera.online) {
                    StreamTelemetry(
                        cameraId = camera.id,
                        profile = resolvedProfile,
                        protocol = LiveTransportProtocol.OFFLINE,
                        hasFirstFrame = false
                    )
                } else if (camera.isLiveStream) {
                    StreamTelemetry(
                        cameraId = camera.id,
                        profile = resolvedProfile,
                        protocol = LiveTransportProtocol.SNAPSHOT,
                        hasFirstFrame = false
                    )
                } else {
                    StreamTelemetry(
                        cameraId = camera.id,
                        profile = resolvedProfile,
                        protocol = LiveTransportProtocol.RTSP,
                        hasFirstFrame = true
                    )
                }
            }

            // Optional 3x3 calibration grid overlay
            if (slot.fx.grid) {
                RuleOfThirdsGridOverlay()
            }

            // Top-left protocol / live status badge + PTZ chip (positioned below Solo top bar when in Solo)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = topOverlayInset, start = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProtocolStatusPill(
                    camera = camera,
                    telemetry = telemetry,
                    quality = telemetry.profile
                )
                if (camera.ptz) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.62f),
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        Text(
                            text = "PTZ",
                            style = VmsMonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                            color = VmsColors.InkPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Bug 3: Top-right Bandwidth Sparkline pill positioned cleanly below top-right controls/status zone
            if (slot.fx.bandwidth && bandwidthHistory.isNotEmpty()) {
                BandwidthSparklinePill(
                    samples = bandwidthHistory,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = topOverlayInset, end = 8.dp)
                )
            }

            // Bug 7: Real-Time Motion Curve overlay positioned cleanly ABOVE the bottom Solo control panel
            if (slot.fx.motion) {
                val motionBottomPad = if (isSolo) {
                    bottomOverlayInset + (if (showLabels) 46.dp else 8.dp)
                } else {
                    if (showLabels) 30.dp else 6.dp
                }
                LiveMotionGraphOverlay(
                    seed = camera.id.hashCode(),
                    clockSec = motionClockSec,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = motionBottomPad, start = 8.dp, end = 8.dp)
                        .height(if (isSolo) 72.dp else 46.dp)
                )
            }

            // Bottom subtle legibility scrim & camera label (placed above Solo control toolbar when in Solo)
            if (showLabels) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = if (isSolo) bottomOverlayInset else 0.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = camera.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = if (isSolo) 13.5.sp else 11.5.sp),
                                color = VmsColors.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isSolo) {
                                val resLabel = if (telemetry.videoWidth > 0 && telemetry.videoHeight > 0) {
                                    "${telemetry.videoWidth}×${telemetry.videoHeight}"
                                } else camera.resolution
                                val decShort = telemetry.decoderName.substringAfterLast('.').ifEmpty { "HW" }
                                Text(
                                    text = "${camera.zone} · $resLabel · $decShort",
                                    style = VmsMonoStyle.copy(fontSize = 10.sp),
                                    color = VmsColors.InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (!isSolo && camera.ip.isNotEmpty()) {
                            Text(
                                text = camera.ip.substringAfterLast('.'),
                                style = VmsMonoStyle.copy(fontSize = 9.5.sp),
                                color = VmsColors.InkTertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Media3 Hardware Video Surface:
 * - Uses PlayerView with RESIZE_MODE_FIT so 16:9 / 4:3 cameras preserve natural aspect ratio
 *   with black bars (letterboxing) in portrait mode — ZERO stretching!
 * - Uses TextureView in Grid and low-power SurfaceView in Solo.
 * - Ties session cleanly to Lifecycle ON_START / ON_STOP and ConnectivityManager recovery.
 */
@OptIn(UnstableApi::class)
@Composable
private fun ZagrosMedia3VideoSurface(
    camera: Camera,
    quality: StreamQuality,
    isSolo: Boolean,
    unmuteAudio: Boolean,
    staggerDelayMs: Long,
    networkGeneration: Int,
    activeGridLiveCount: Int,
    topOverlayInset: Dp,
    modifier: Modifier = Modifier
): StreamTelemetry {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val controller = remember(camera.id, isSolo) {
        ZagrosStreamController(
            context = context,
            scope = scope,
            onDecoderExhaustion = { failedCam ->
                if (!isSolo) {
                    DecoderBudgetScheduler.reportHardwareDecoderExhaustion(failedCam, activeGridLiveCount)
                }
            }
        )
    }

    val telemetry by controller.telemetry.collectAsState()

    LaunchedEffect(camera.id, quality, isSolo, unmuteAudio) {
        controller.start(
            camera = camera,
            quality = quality,
            isSolo = isSolo,
            unmuteAudio = unmuteAudio,
            staggerDelayMs = staggerDelayMs
        )
    }

    // Staggered recovery when Wi-Fi / LAN returns
    LaunchedEffect(networkGeneration) {
        if (networkGeneration > 0 && telemetry.protocol == LiveTransportProtocol.OFFLINE) {
            controller.retryNow()
        }
    }

    // Strict Lifecycle binding: pause/release decoder on ON_STOP, resume cleanly on ON_START
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> controller.pauseForBackground()
                Lifecycle.Event.ON_START -> controller.resumeFromForeground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.release()
        }
    }

    val layoutRes = if (isSolo) R.layout.view_media3_surface_player else R.layout.view_media3_texture_player

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(layoutRes, null, false) as PlayerView).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    player = controller.player
                }
            },
            update = { pv ->
                if (pv.player !== controller.player) {
                    pv.player = controller.player
                }
                pv.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
            modifier = Modifier.fillMaxSize()
        )

        // Show letterboxed poster only until first decoded frame renders on surface
        if (!telemetry.hasFirstFrame) {
            StaticOrPosterFeed(camera = camera, modifier = Modifier.fillMaxSize())
        }

        if (telemetry.protocol == LiveTransportProtocol.OFFLINE) {
            RetryChip(
                onClick = { controller.retryNow() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = topOverlayInset, end = 8.dp)
            )
        }
    }

    return telemetry
}

/**
 * Bounded LibVLC Software (`avcodec`) RTSP/TCP Video Surface for lightweight Grid Sub/Mobile tiles
 * when hardware MediaCodec slots are constrained.
 */
@Composable
private fun ZagrosSoftwareVideoSurface(
    camera: Camera,
    quality: StreamQuality,
    staggerDelayMs: Long,
    networkGeneration: Int,
    topOverlayInset: Dp,
    modifier: Modifier = Modifier
): StreamTelemetry {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val controller = remember(camera.id) {
        ZagrosSoftwareStreamController(context = context, scope = scope)
    }

    val telemetry by controller.telemetry.collectAsState()

    LaunchedEffect(camera.id, quality) {
        controller.start(camera = camera, quality = quality, staggerDelayMs = staggerDelayMs)
    }

    LaunchedEffect(networkGeneration) {
        if (networkGeneration > 0 && telemetry.protocol == LiveTransportProtocol.OFFLINE) {
            controller.retryNow()
        }
    }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> controller.pauseForBackground()
                Lifecycle.Event.ON_START -> controller.resumeFromForeground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.release()
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).also { tv ->
                    controller.attachTextureView(tv)
                }
            },
            update = { tv ->
                controller.attachTextureView(tv)
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!telemetry.hasFirstFrame) {
            StaticOrPosterFeed(camera = camera, modifier = Modifier.fillMaxSize())
        }

        if (telemetry.protocol == LiveTransportProtocol.OFFLINE) {
            RetryChip(
                onClick = { controller.retryNow() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = topOverlayInset, end = 8.dp)
            )
        }
    }

    return telemetry
}

@Composable
private fun RetryChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.68f),
        border = BorderStroke(0.5.dp, VmsColors.BorderRim),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                Icons.Filled.Refresh,
                contentDescription = "Reconnect stream",
                tint = VmsColors.InkSecondary,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = "Retry",
                style = VmsMonoStyle.copy(fontSize = 9.sp),
                color = VmsColors.InkSecondary
            )
        }
    }
}

@Composable
private fun StaticOrPosterFeed(
    camera: Camera,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // Bug 4: ContentScale.Fit on pure black canvas guarantees natural aspect ratio (letterboxing)
    Box(modifier = modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        if (camera.fallbackDrawableRes != null) {
            Image(
                painter = painterResource(camera.fallbackDrawableRes),
                contentDescription = camera.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
        val snapUuid = camera.subStreamId ?: camera.mainStreamId
        if (camera.isLiveStream && snapUuid != null && camera.online && ZagrosDnsPrecheck.isLastKnownReachable()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(ZagrosGateway.snapshotUrl(snapUuid))
                    .crossfade(true)
                    .build(),
                contentDescription = camera.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (!camera.online) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "NO SIGNAL",
                    style = VmsMonoStyle.copy(fontSize = 10.sp, letterSpacing = 1.5.sp),
                    color = VmsColors.AccentInk
                )
            }
        }
    }
}

@Composable
private fun ProtocolStatusPill(
    camera: Camera,
    telemetry: StreamTelemetry,
    quality: StreamQuality
) {
    val (dotColor, textColor, label) = when {
        !camera.online && !telemetry.isLive -> Triple(VmsColors.BrandCrimson, VmsColors.AccentInk, "OFFLINE")
        !camera.isLiveStream -> Triple(VmsColors.LiveEmerald, VmsColors.LiveEmeraldInk, "LIVE · ${quality.code}")
        telemetry.protocol == LiveTransportProtocol.RTSP && telemetry.hasFirstFrame ->
            Triple(VmsColors.LiveEmerald, VmsColors.LiveEmeraldInk, "RTSP · ${quality.code}")
        telemetry.protocol == LiveTransportProtocol.RTSP_SW && telemetry.hasFirstFrame ->
            Triple(VmsColors.LiveEmerald, VmsColors.LiveEmeraldInk, "RTSP·SW · ${quality.code}")
        telemetry.protocol == LiveTransportProtocol.HLS && telemetry.hasFirstFrame ->
            Triple(VmsColors.InfoSky, VmsColors.InfoSkyInk, "HLS · ${quality.code}")
        telemetry.protocol == LiveTransportProtocol.MP4 && telemetry.hasFirstFrame ->
            Triple(VmsColors.InfoSky, VmsColors.InfoSkyInk, "MP4 · ${quality.code}")
        telemetry.protocol == LiveTransportProtocol.CONNECTING ->
            Triple(VmsColors.WarnAmber, VmsColors.WarnAmber, "SYNC · ${quality.code}")
        telemetry.failureClass == StreamFailureClass.DNS_UNREACHABLE ->
            Triple(VmsColors.WarnAmber, VmsColors.InkSecondary, "LAN · ${quality.code}")
        else -> Triple(VmsColors.BrandCrimson, VmsColors.AccentInk, "OFF · ${quality.code}")
    }

    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.66f),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            PulsingLiveDot(
                color = dotColor,
                size = 5.5.dp,
                active = telemetry.isLive || telemetry.protocol == LiveTransportProtocol.CONNECTING
            )
            Text(
                text = label,
                style = VmsMonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                color = textColor
            )
        }
    }
}

@Composable
private fun EmptySlotContent() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = VmsColors.BgSubtle,
            border = BorderStroke(0.75.dp, VmsColors.BorderRim),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "Add camera to slot",
                    tint = VmsColors.InkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Add camera",
            style = MaterialTheme.typography.labelMedium,
            color = VmsColors.InkTertiary
        )
    }
}

@Composable
private fun RuleOfThirdsGridOverlay() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val c = Color.White.copy(alpha = 0.28f)
        drawLine(c, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1f)
        drawLine(c, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1f)
        drawLine(c, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1f)
        drawLine(c, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), 1f)
    }
}

@Composable
private fun BandwidthSparklinePill(
    samples: List<Float>,
    modifier: Modifier = Modifier
) {
    val latest = samples.lastOrNull() ?: 0f
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color.Black.copy(alpha = 0.72f),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Canvas(modifier = Modifier.width(34.dp).height(14.dp)) {
                if (samples.size >= 2) {
                    val maxVal = (samples.maxOrNull() ?: 1f).coerceAtLeast(0.5f)
                    val path = Path()
                    samples.forEachIndexed { idx, v ->
                        val x = idx.toFloat() / (samples.size - 1) * size.width
                        val y = size.height - (v / maxVal).coerceIn(0.08f, 0.96f) * size.height
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = VmsColors.LiveEmerald,
                        style = Stroke(width = 1.6f, cap = StrokeCap.Round)
                    )
                }
            }
            Text(
                text = String.format(Locale.US, "%.1f Mbps", latest),
                style = VmsMonoStyle.copy(fontSize = 9.5.sp),
                color = VmsColors.LiveEmeraldInk
            )
        }
    }
}

@Composable
fun LiveMotionGraphOverlay(
    seed: Int,
    clockSec: Float,
    modifier: Modifier = Modifier
) {
    val (points, currentVal) = remember(seed, clockSec) {
        PlaybackCatalog.buildMotionPoints(seed, clockSec)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.56f))
            .border(0.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val (strokePath, fillPath) = PlaybackCatalog.buildMotionPath(points, size.width, size.height)
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    listOf(VmsColors.BrandCrimson.copy(alpha = 0.34f), Color.Transparent)
                )
            )
            drawPath(
                path = strokePath,
                color = VmsColors.BrandCrimson,
                style = Stroke(width = 2.2f, cap = StrokeCap.Round)
            )
            val head = points.lastOrNull()
            if (head != null) {
                drawCircle(
                    color = Color.White,
                    radius = 3.5f,
                    center = Offset(head.x * size.width, head.y * size.height)
                )
            }
        }
        Text(
            text = "MOTION ${currentVal.toInt()}%",
            style = VmsMonoStyle.copy(fontSize = 8.5.sp),
            color = VmsColors.AccentInk,
            modifier = Modifier.align(Alignment.TopEnd)
        )
    }
}
