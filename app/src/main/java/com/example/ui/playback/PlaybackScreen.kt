package com.example.ui.playback

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CameraTreeNode
import com.example.data.PlaybackCatalog
import com.example.data.PlaybackCatalog.drawSurveillanceFrame
import com.example.data.PlaybackRange
import com.example.data.PlaybackTile
import com.example.ui.components.GlassCircleButton
import com.example.ui.components.GlassPill
import com.example.ui.live.LiveMotionGraphOverlay
import com.example.ui.theme.VmsColors
import com.example.ui.theme.VmsMonoStyle
import com.example.viewmodel.PlaybackUiState
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.sqrt

@Composable
fun PlaybackScreen(
    state: PlaybackUiState,
    isLandscape: Boolean,
    onSelectLayoutPreset: (Int) -> Unit,
    onToggleTreeCamera: (CameraTreeNode.CameraLeaf) -> Unit,
    onToggleDir: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onRemoveTile: (String) -> Unit,
    onClearStage: () -> Unit,
    onToggleSolo: (String) -> Unit,
    onExitSolo: () -> Unit,
    onCommitRange: (PlaybackRange) -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleReverse: () -> Unit,
    onSeekBy: (Float) -> Unit,
    onSeekTo: (Float) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleMotionOverlay: () -> Unit,
    onExportClip: () -> Unit,
    onChromeVisibilityChanged: (Boolean) -> Unit
) {
    var sourcesSheetOpen by remember { mutableStateOf(false) }
    var setTimeDialogOpen by remember { mutableStateOf(false) }
    var overflowOpen by remember { mutableStateOf(false) }
    var speedMenuOpen by remember { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableStateOf(0) }

    val anyModal = sourcesSheetOpen || setTimeDialogOpen || overflowOpen || speedMenuOpen
    val isActivePlayback = state.tiles.isNotEmpty() && state.range != null

    LaunchedEffect(chromeVisible, anyModal, isActivePlayback) {
        onChromeVisibilityChanged(!isActivePlayback || chromeVisible || anyModal)
    }

    LaunchedEffect(interactionNonce, anyModal, isActivePlayback, state.clock.playing) {
        if (isActivePlayback && state.clock.playing && !anyModal && chromeVisible) {
            delay(5_500L)
            chromeVisible = false
        }
    }

    fun bump() {
        chromeVisible = true
        interactionNonce++
    }

    BackHandler(enabled = sourcesSheetOpen || setTimeDialogOpen || state.soloTileUid != null) {
        when {
            setTimeDialogOpen -> setTimeDialogOpen = false
            sourcesSheetOpen -> sourcesSheetOpen = false
            state.soloTileUid != null -> onExitSolo()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VmsColors.BgCanvas)
    ) {
        if (state.tiles.isEmpty()) {
            // Empty stage prompting user to select sources
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = VmsColors.BgGlass,
                    border = BorderStroke(0.75.dp, VmsColors.BorderRim)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = VmsColors.AccentSoft,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.History, contentDescription = null, tint = VmsColors.AccentInk, modifier = Modifier.size(28.dp))
                            }
                        }
                        Text("Archive Playback", style = MaterialTheme.typography.headlineSmall, color = VmsColors.InkPrimary)
                        Text(
                            text = "Select a layout preset or pick cameras from the directory tree, then choose a date and time window.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VmsColors.InkSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { sourcesSheetOpen = true },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = VmsColors.InkPrimary, contentColor = VmsColors.BgCanvas),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("pb_choose_sources_button")
                        ) {
                            Icon(Icons.Filled.Layers, null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Choose Sources", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            // Surveillance Playback Stage
            val visibleTiles = if (state.soloTileUid != null) {
                state.tiles.filter { it.uid == state.soloTileUid }
            } else state.tiles

            val cols = remember(visibleTiles.size, isLandscape) {
                if (visibleTiles.size <= 1) 1
                else if (isLandscape) ceil(sqrt(visibleTiles.size.toDouble())).toInt().coerceAtLeast(2)
                else if (visibleTiles.size == 2) 1
                else ceil(sqrt(visibleTiles.size.toDouble())).toInt()
            }
            val rows = ceil(visibleTiles.size.toDouble() / cols).toInt().coerceAtLeast(1)
            val gap = if (isLandscape) 4.dp else 6.dp
            val corner = if (isLandscape) 10.dp else 18.dp

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (isLandscape) 4.dp else 8.dp,
                        end = if (isLandscape) 4.dp else 8.dp,
                        top = if (isLandscape) 4.dp else 6.dp,
                        bottom = if (isLandscape) 4.dp else 6.dp
                    )
                    .let { m ->
                        if (isLandscape) m
                        else m.statusBarsPadding().padding(top = 56.dp, bottom = if (isActivePlayback) 146.dp else 132.dp)
                    }
            ) {
                val cellW = (maxWidth - gap * (cols - 1)) / cols
                val cellH = (maxHeight - gap * (rows - 1)) / rows

                visibleTiles.forEachIndexed { idx, tile ->
                    val r = idx / cols
                    val c = idx % cols
                    PlaybackSurveillanceTile(
                        tile = tile,
                        range = state.range,
                        positionSec = state.clock.positionSec,
                        motionOverlayOn = state.motionOverlayOn && isActivePlayback,
                        isPreview = !isActivePlayback,
                        cornerDp = corner,
                        onTap = {
                            if (isActivePlayback) {
                                chromeVisible = !chromeVisible
                                if (chromeVisible) interactionNonce++
                            }
                        },
                        onDoubleTap = { onToggleSolo(tile.uid); bump() },
                        onRemove = { onRemoveTile(tile.uid) },
                        modifier = Modifier
                            .offset(x = (cellW + gap) * c, y = (cellH + gap) * r)
                            .size(width = cellW, height = cellH)
                    )
                }
            }
        }

        // Top Floating Header
        AnimatedVisibility(
            visible = !isActivePlayback || chromeVisible || anyModal,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (state.soloTileUid != null) {
                        GlassCircleButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Exit playback solo",
                            onClick = { onExitSolo(); bump() }
                        )
                    }
                    GlassPill(
                        onClick = { sourcesSheetOpen = true; bump() },
                        modifier = Modifier.testTag("pb_sources_pill")
                    ) {
                        Icon(Icons.Filled.Layers, null, tint = VmsColors.InkPrimary, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (state.tiles.isEmpty()) "Sources" else "${state.tiles.size} Sources",
                            style = MaterialTheme.typography.labelLarge,
                            color = VmsColors.InkPrimary
                        )
                    }

                    if (state.tiles.isNotEmpty()) {
                        GlassPill(
                            onClick = { setTimeDialogOpen = true; bump() },
                            borderColor = if (state.range == null) VmsColors.BrandCrimson else VmsColors.BorderRim,
                            modifier = Modifier.testTag("pb_set_time_pill")
                        ) {
                            Icon(Icons.Filled.Schedule, null, tint = VmsColors.AccentInk, modifier = Modifier.size(15.dp))
                            Text(
                                text = state.range?.let {
                                    "${PlaybackCatalog.formatDateShort(it.date)} · ${PlaybackCatalog.formatTime(it.from)}–${PlaybackCatalog.formatTime(it.to)}"
                                } ?: "Set Time",
                                style = VmsMonoStyle.copy(fontSize = 11.sp),
                                color = VmsColors.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (state.tiles.isNotEmpty()) {
                    Box {
                        GlassCircleButton(
                            icon = Icons.Filled.MoreHoriz,
                            contentDescription = "Playback options",
                            onClick = { overflowOpen = true; bump() },
                            testTag = "pb_overflow_button"
                        )
                        DropdownMenu(
                            expanded = overflowOpen,
                            onDismissRequest = { overflowOpen = false },
                            containerColor = VmsColors.BgGlassStrong,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.75.dp, VmsColors.BorderRim)
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.ShowChart, null, tint = if (state.motionOverlayOn) VmsColors.AccentInk else VmsColors.InkPrimary, modifier = Modifier.size(18.dp))
                                        Text(if (state.motionOverlayOn) "Hide Motion Overlay" else "Show Motion Overlay", color = VmsColors.InkPrimary)
                                    }
                                },
                                onClick = { overflowOpen = false; onToggleMotionOverlay() }
                            )
                            DropdownMenuItem(
                                text = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Download, null, tint = VmsColors.InkPrimary, modifier = Modifier.size(18.dp))
                                        Text("Export Clip", color = VmsColors.InkPrimary)
                                    }
                                },
                                onClick = { overflowOpen = false; onExportClip() }
                            )
                            if (isActivePlayback) {
                                DropdownMenuItem(
                                    text = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.VisibilityOff, null, tint = VmsColors.InkPrimary, modifier = Modifier.size(18.dp))
                                            Text("Cinema Mode", color = VmsColors.InkPrimary)
                                        }
                                    },
                                    onClick = { overflowOpen = false; chromeVisible = false }
                                )
                            }
                            HorizontalDivider(color = VmsColors.Hairline, modifier = Modifier.padding(vertical = 4.dp))
                            DropdownMenuItem(
                                text = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.DeleteOutline, null, tint = VmsColors.AccentInk, modifier = Modifier.size(18.dp))
                                        Text("Clear Stage", color = VmsColors.AccentInk)
                                    }
                                },
                                onClick = { overflowOpen = false; onClearStage() }
                            )
                        }
                    }
                }
            }
        }

        // Ready Bar (Sources selected, Time not set yet)
        if (state.tiles.isNotEmpty() && state.range == null) {
            Surface(
                shape = CircleShape,
                color = VmsColors.BgGlassStrong,
                border = BorderStroke(0.75.dp, VmsColors.BorderStrong),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (isLandscape) 14.dp else 78.dp)
            ) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "${state.tiles.size} camera${if (state.tiles.size == 1) "" else "s"} staged",
                        style = MaterialTheme.typography.titleSmall,
                        color = VmsColors.InkPrimary
                    )
                    Button(
                        onClick = { setTimeDialogOpen = true },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = VmsColors.InkPrimary, contentColor = VmsColors.BgCanvas),
                        modifier = Modifier.height(38.dp).testTag("pb_ready_set_time_button")
                    ) {
                        Icon(Icons.Filled.Schedule, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Set Time", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Active Playback Transport & Scrubber HUD
        AnimatedVisibility(
            visible = isActivePlayback && (chromeVisible || anyModal),
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    bottom = if (isLandscape) 10.dp else 74.dp,
                    start = 10.dp,
                    end = if (isLandscape) 68.dp else 10.dp
                )
        ) {
            val activeRange = state.range
            if (activeRange != null) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = VmsColors.BgGlassStrong,
                    border = BorderStroke(0.75.dp, VmsColors.BorderRim),
                    shadowElevation = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Timeline scrubber + HMS counters
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = PlaybackCatalog.formatHms(activeRange.from, state.clock.positionSec),
                                style = VmsMonoStyle.copy(fontSize = 10.5.sp),
                                color = VmsColors.InkPrimary
                            )
                            Slider(
                                value = state.clock.positionSec.coerceIn(0f, state.clock.durationSec.coerceAtLeast(1f)),
                                onValueChange = { onSeekTo(it); bump() },
                                valueRange = 0f..state.clock.durationSec.coerceAtLeast(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = VmsColors.InkPrimary,
                                    activeTrackColor = VmsColors.BrandCrimson,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.weight(1f).height(28.dp)
                            )
                            Text(
                                text = PlaybackCatalog.formatHms(activeRange.from, state.clock.durationSec),
                                style = VmsMonoStyle.copy(fontSize = 10.5.sp),
                                color = VmsColors.InkSecondary
                            )
                        }

                        // Transport buttons row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Speed pill popover
                            Box {
                                Surface(
                                    shape = CircleShape,
                                    color = VmsColors.BgSubtle,
                                    border = BorderStroke(0.5.dp, VmsColors.BorderRim),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { speedMenuOpen = true; bump() }
                                        .testTag("pb_speed_pill")
                                ) {
                                    Text(
                                        text = "${if (state.clock.rate == state.clock.rate.toInt().toFloat()) state.clock.rate.toInt() else state.clock.rate}×",
                                        style = VmsMonoStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                        color = VmsColors.InkPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = speedMenuOpen,
                                    onDismissRequest = { speedMenuOpen = false },
                                    containerColor = VmsColors.BgGlassStrong,
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    PlaybackCatalog.SPEED_STEPS.forEach { spd ->
                                        val label = "${if (spd == spd.toInt().toFloat()) spd.toInt() else spd}×"
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = label,
                                                    style = VmsMonoStyle.copy(fontWeight = if (spd == state.clock.rate) FontWeight.Bold else FontWeight.Normal),
                                                    color = if (spd == state.clock.rate) VmsColors.AccentInk else VmsColors.InkPrimary
                                                )
                                            },
                                            onClick = { speedMenuOpen = false; onSetSpeed(spd); bump() }
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(onClick = { onSeekBy(-10f); bump() }) {
                                    Icon(Icons.Filled.Replay10, contentDescription = "Rewind 10s", tint = VmsColors.InkPrimary)
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = VmsColors.InkPrimary,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .clickable { onTogglePlayPause(); bump() }
                                        .testTag("pb_play_pause_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            if (state.clock.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (state.clock.playing) "Pause" else "Play",
                                            tint = VmsColors.BgCanvas,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                IconButton(onClick = { onSeekBy(30f); bump() }) {
                                    Icon(Icons.Filled.Forward30, contentDescription = "Forward 30s", tint = VmsColors.InkPrimary)
                                }
                            }

                            // Reverse toggle pill
                            val isRev = state.clock.direction < 0
                            Surface(
                                shape = CircleShape,
                                color = if (isRev) VmsColors.AccentSoft else VmsColors.BgSubtle,
                                border = BorderStroke(0.5.dp, if (isRev) VmsColors.BrandCrimson else VmsColors.BorderRim),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onToggleReverse(); bump() }
                                    .testTag("pb_reverse_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.FastRewind, null, tint = if (isRev) VmsColors.AccentInk else VmsColors.InkSecondary, modifier = Modifier.size(14.dp))
                                    Text("REV", style = VmsMonoStyle.copy(fontSize = 10.5.sp), color = if (isRev) VmsColors.AccentInk else VmsColors.InkSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sources Sheet
        PlaybackSourcesSheet(
            visible = sourcesSheetOpen,
            isLandscape = isLandscape,
            state = state,
            onDismiss = { sourcesSheetOpen = false },
            onSelectLayoutPreset = onSelectLayoutPreset,
            onToggleTreeCamera = onToggleTreeCamera,
            onToggleDir = onToggleDir,
            onSearchChange = onSearchChange,
            onOpenSetTime = { setTimeDialogOpen = true }
        )

        // Set Time Dialog
        if (setTimeDialogOpen) {
            SetTimeDialog(
                initialRange = state.range,
                isLandscape = isLandscape,
                onDismiss = { setTimeDialogOpen = false },
                onConfirm = { range ->
                    setTimeDialogOpen = false
                    onCommitRange(range)
                    bump()
                }
            )
        }
    }
}

@Composable
private fun PlaybackSurveillanceTile(
    tile: PlaybackTile,
    range: PlaybackRange?,
    positionSec: Float,
    motionOverlayOn: Boolean,
    isPreview: Boolean,
    cornerDp: androidx.compose.ui.unit.Dp,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerDp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0E0E14))
            .border(0.75.dp, Color.White.copy(alpha = 0.10f), shape)
            .pointerInput(tile.uid) {
                detectTapGestures(onTap = { onTap() }, onDoubleTap = { onDoubleTap() })
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawSurveillanceFrame(seed = tile.seed, tSec = if (isPreview) 12.5f else positionSec)
        }

        // Timestamp pill top-left
        if (range != null) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.62f),
                modifier = Modifier.align(Alignment.TopStart).padding(7.dp)
            ) {
                Text(
                    text = PlaybackCatalog.formatClockTimestamp(range, positionSec),
                    style = VmsMonoStyle.copy(fontSize = 9.5.sp),
                    color = VmsColors.InkPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        } else {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).clickable(onClick = onRemove)
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Remove tile", tint = VmsColors.InkSecondary, modifier = Modifier.padding(4.dp).size(14.dp))
            }
        }

        if (motionOverlayOn) {
            LiveMotionGraphOverlay(
                seed = tile.seed,
                clockSec = positionSec,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(bottom = 30.dp, start = 6.dp, end = 6.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))))
                .padding(horizontal = 9.dp, vertical = 6.dp)
        ) {
            Text(
                text = tile.label,
                style = MaterialTheme.typography.labelMedium,
                color = VmsColors.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
