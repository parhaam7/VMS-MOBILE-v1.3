package com.example.ui.live

import android.view.TextureView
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.Camera
import com.example.data.LiveSlot
import com.example.data.LiveTransportProtocol
import com.example.data.PlaybackCatalog
import com.example.data.StreamQuality
import com.example.data.ZagrosGateway
import com.example.network.StreamPlaybackStatus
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
    showLabels: Boolean,
    compactCornerRadius: Dp,
    motionClockSec: Float,
    bandwidthHistory: List<Float>,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onEmptyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(compactCornerRadius)
    val pingAlpha = remember { Animatable(0f) }

    LaunchedEffect(slot.pingNonce) {
        if (slot.pingNonce > 0) {
            pingAlpha.snapTo(1f)
            pingAlpha.animateTo(0f, tween(900))
        }
    }

    val borderColor = when {
        pingAlpha.value > 0.05f -> VmsColors.BrandCrimson.copy(alpha = pingAlpha.value)
        isSelected && !isSolo -> Color.White.copy(alpha = 0.42f)
        else -> Color.White.copy(alpha = 0.08f)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0E0E13))
            .border(if (isSelected && !isSolo) 1.25.dp else 0.75.dp, borderColor, shape)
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
            val effectiveQuality = if (isSolo) slot.fx.stream else slot.fx.stream
            val streamStatus = if (camera.isLiveStream && isStreamActive && camera.online) {
                ZagrosLiveVideoSurface(
                    camera = camera,
                    quality = effectiveQuality,
                    unmuteAudio = isSolo && slot.fx.audioUnmuted,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                StaticOrPosterFeed(camera = camera, modifier = Modifier.fillMaxSize())
                if (!camera.online) {
                    StreamPlaybackStatus(LiveTransportProtocol.OFFLINE, hasFirstFrame = false)
                } else if (camera.isLiveStream) {
                    StreamPlaybackStatus(LiveTransportProtocol.SNAPSHOT, hasFirstFrame = false)
                } else {
                    StreamPlaybackStatus(LiveTransportProtocol.RTSP, hasFirstFrame = true)
                }
            }

            // Optional 3x3 calibration grid overlay
            if (slot.fx.grid) {
                RuleOfThirdsGridOverlay()
            }

            // Top-left protocol / live status badge + PTZ chip
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProtocolStatusPill(
                    camera = camera,
                    status = streamStatus,
                    quality = effectiveQuality
                )
                if (camera.ptz) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.56f),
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

            // Top-right Bandwidth Sparkline pill
            if (slot.fx.bandwidth && bandwidthHistory.isNotEmpty()) {
                BandwidthSparklinePill(
                    samples = bandwidthHistory,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                )
            }

            // Optional Real-Time Motion Curve overlay (t=0 forward)
            if (slot.fx.motion) {
                LiveMotionGraphOverlay(
                    seed = camera.id.hashCode(),
                    clockSec = motionClockSec,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(if (isSolo) 86.dp else 56.dp)
                        .padding(bottom = if (showLabels) 34.dp else 6.dp, start = 6.dp, end = 6.dp)
                )
            }

            // Bottom subtle legibility scrim & camera label
            if (showLabels) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                        .padding(horizontal = 9.dp, vertical = 7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = camera.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = if (isSolo) 14.sp else 11.5.sp),
                                color = VmsColors.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isSolo) {
                                Text(
                                    text = "${camera.zone} · ${camera.resolution} @ ${camera.fps}fps",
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
 * Mounts Media3 ExoPlayer targeting Zagros RTSP -> fMP4 HLS -> HTTP fMP4 -> JPEG Snapshot poster.
 */
@Composable
private fun ZagrosLiveVideoSurface(
    camera: Camera,
    quality: StreamQuality,
    unmuteAudio: Boolean,
    modifier: Modifier = Modifier
): StreamPlaybackStatus {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val controller = remember(camera.id) {
        ZagrosStreamController(context = context, scope = scope)
    }

    val status by controller.status.collectAsState()

    LaunchedEffect(camera.id, quality, unmuteAudio) {
        controller.start(camera = camera, quality = quality, unmuteAudio = unmuteAudio)
    }

    DisposableEffect(controller) {
        onDispose {
            controller.release()
        }
    }

    Box(modifier = modifier) {
        // Underlying live JPEG snapshot / local fallback poster so tile is never blank while connecting or off-LAN
        StaticOrPosterFeed(camera = camera, modifier = Modifier.fillMaxSize())

        // Live Media3 TextureView (clips cleanly inside rounded corners)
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

        // Tap-to-retry chip when all 3 streaming tiers timed out (off corporate LAN)
        if (status.protocol == LiveTransportProtocol.OFFLINE) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.62f),
                border = BorderStroke(0.5.dp, VmsColors.BorderRim),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
                    .clickable { controller.retryNow() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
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
    }

    return status
}

@Composable
private fun StaticOrPosterFeed(
    camera: Camera,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(modifier = modifier.background(Color(0xFF0E0E13))) {
        if (camera.fallbackDrawableRes != null) {
            Image(
                painter = painterResource(camera.fallbackDrawableRes),
                contentDescription = camera.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        val snapUuid = camera.subStreamId ?: camera.mainStreamId
        if (camera.isLiveStream && snapUuid != null && camera.online) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(ZagrosGateway.snapshotUrl(snapUuid))
                    .crossfade(true)
                    .build(),
                contentDescription = camera.name,
                contentScale = ContentScale.Crop,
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
    status: StreamPlaybackStatus,
    quality: StreamQuality
) {
    val (dotColor, textColor, label) = when {
        !camera.online -> Triple(VmsColors.BrandCrimson, VmsColors.AccentInk, "OFFLINE")
        !camera.isLiveStream -> Triple(VmsColors.LiveEmerald, VmsColors.LiveEmeraldInk, "LIVE · ${quality.code}")
        status.protocol == LiveTransportProtocol.RTSP -> Triple(VmsColors.LiveEmerald, VmsColors.LiveEmeraldInk, "RTSP · ${quality.code}")
        status.protocol == LiveTransportProtocol.HLS -> Triple(VmsColors.InfoSky, VmsColors.InfoSkyInk, "HLS · ${quality.code}")
        status.protocol == LiveTransportProtocol.MP4 -> Triple(VmsColors.InfoSky, VmsColors.InfoSkyInk, "MP4 · ${quality.code}")
        status.protocol == LiveTransportProtocol.CONNECTING -> Triple(VmsColors.WarnAmber, VmsColors.WarnAmber, "SYNC · ${quality.code}")
        else -> Triple(VmsColors.BrandCrimson, VmsColors.AccentInk, "OFF · ${quality.code}")
    }

    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.62f),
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
                active = camera.online && status.protocol != LiveTransportProtocol.OFFLINE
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
        color = Color.Black.copy(alpha = 0.68f),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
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
            .background(Color.Black.copy(alpha = 0.45f))
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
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
