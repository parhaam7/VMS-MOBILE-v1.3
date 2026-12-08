package com.example.ui.live

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ControlCamera
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.StreamQuality
import com.example.data.ZagrosCameraRegistry
import com.example.network.DecoderBudgetScheduler
import com.example.network.StreamBackend
import com.example.network.ZagrosNetworkMonitor
import com.example.ui.components.GlassCircleButton
import com.example.ui.components.GlassPill
import com.example.ui.components.PulsingLiveDot
import com.example.ui.theme.VmsColors
import com.example.ui.theme.VmsMonoStyle
import com.example.viewmodel.LiveUiState
import kotlinx.coroutines.delay

enum class LiveSheetType { DIMENSIONS, CAMERAS, SCHEDULES, ALERTS }

@Composable
fun LiveScreen(
    state: LiveUiState,
    loggedInUser: String,
    isLandscape: Boolean,
    onSelectLayout: (String) -> Unit,
    onChangeFormation: (String) -> Unit,
    onToggleLabels: () -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onSelectSlot: (Int) -> Unit,
    onToggleSolo: (Int) -> Unit,
    onExitSolo: () -> Unit,
    onAddCamera: (String) -> Unit,
    onRemoveCamera: (Int) -> Unit,
    onCloseAllCameras: () -> Unit,
    onSaveLayout: () -> Unit,
    onRevertLayout: () -> Unit,
    onToggleSlotGrid: (Int) -> Unit,
    onToggleSlotBandwidth: (Int) -> Unit,
    onToggleSlotMotion: (Int) -> Unit,
    onToggleSlotAudio: (Int) -> Unit,
    onCycleSlotStream: (Int) -> Unit,
    onSnapshot: (String?) -> Unit,
    onToggleSchedule: (String) -> Unit,
    onMarkAlertRead: (String) -> Unit,
    onMarkAllAlertsRead: () -> Unit,
    onOpenPtz: () -> Unit,
    onNavigateToPlayback: () -> Unit,
    onSignOut: () -> Unit,
    onGlobalNavVisibleChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val hostView = LocalView.current

    // Keep display awake during Live monitoring and restore prior state on exit (Handoff Section 4 & 6)
    DisposableEffect(hostView) {
        val prevKeepScreenOn = hostView.keepScreenOn
        hostView.keepScreenOn = true
        onDispose {
            hostView.keepScreenOn = prevKeepScreenOn
        }
    }

    // Monitor Wi-Fi / LAN changes for staggered recovery
    val networkMonitor = remember(context) { ZagrosNetworkMonitor(context) }
    val networkGeneration by networkMonitor.networkGeneration.collectAsState()
    DisposableEffect(networkMonitor) {
        networkMonitor.start()
        onDispose { networkMonitor.stop() }
    }

    val budgetVersion by DecoderBudgetScheduler.budgetVersion.collectAsState()

    var drawerOpen by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf<LiveSheetType?>(null) }
    var layoutMenuOpen by remember { mutableStateOf(false) }
    var overflowMenuOpen by remember { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableStateOf(0) }

    val anyPopupOpen = drawerOpen || activeSheet != null || layoutMenuOpen || overflowMenuOpen
    val isSoloMode = state.soloSlotIndex != null

    // Bugs 1 & 5: Hide bottom Live|Playback|AI footer nav whenever any popup/sheet/drawer OR Solo fullscreen is active!
    LaunchedEffect(chromeVisible, anyPopupOpen, isSoloMode) {
        val allowFooter = !anyPopupOpen && !isSoloMode && chromeVisible
        onGlobalNavVisibleChanged(allowFooter)
    }

    // Cinema Auto-Hide timer when idle on Live wall
    LaunchedEffect(interactionNonce, anyPopupOpen, state.soloSlotIndex) {
        if (!anyPopupOpen && chromeVisible) {
            delay(5_500L)
            chromeVisible = false
        }
    }

    fun bumpChrome() {
        chromeVisible = true
        interactionNonce++
    }

    BackHandler(enabled = drawerOpen || activeSheet != null || state.soloSlotIndex != null) {
        when {
            drawerOpen -> drawerOpen = false
            activeSheet != null -> activeSheet = null
            state.soloSlotIndex != null -> onExitSolo()
        }
    }

    val canvasScale by animateFloatAsState(
        targetValue = if (drawerOpen) 0.94f else 1f,
        animationSpec = tween(260),
        label = "drawerScale"
    )

    val activeLayout = state.layouts.find { it.id == state.activeLayoutId } ?: state.layouts.first()
    val formation = ZagrosCameraRegistry.formationById(state.formationId)
    val unreadAlerts = state.alerts.count { !it.read }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Main full-screen video canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(canvasScale)
        ) {
            val soloIdx = state.soloSlotIndex
            if (soloIdx != null) {
                val slot = state.slots.getOrNull(soloIdx)
                val cam = state.cameras.find { it.id == slot?.cameraId }
                if (slot != null) {
                    val soloChromeShowing = chromeVisible || anyPopupOpen
                    LiveCameraTile(
                        slot = slot,
                        camera = cam,
                        isSelected = true,
                        isSolo = true,
                        isStreamActive = true,
                        backend = StreamBackend.MEDIA3_HW,
                        staggerDelayMs = 0L,
                        networkGeneration = networkGeneration,
                        activeGridLiveCount = 1,
                        showLabels = state.showLabels,
                        // Bug 3: Place bandwidth indicator & protocol badge cleanly below top header row
                        topOverlayInset = if (soloChromeShowing) 62.dp else 14.dp,
                        // Bugs 5 & 7: Reserve bottom space for Solo control panel so label & Motion sit cleanly ABOVE buttons
                        bottomOverlayInset = if (soloChromeShowing) 76.dp else 12.dp,
                        motionClockSec = state.motionClockSec,
                        bandwidthHistory = state.bandwidthSeries[slot.index].orEmpty(),
                        onTap = {
                            chromeVisible = !chromeVisible
                            if (chromeVisible) interactionNonce++
                        },
                        onDoubleTap = {
                            onExitSolo()
                            bumpChrome()
                        },
                        onEmptyClick = { activeSheet = LiveSheetType.CAMERAS },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                // Compute hardware vs LibVLC software assignments & 300ms startup stagger for visible live tiles
                val visibleLivePairs = remember(state.slots, state.cameras) {
                    state.slots.mapNotNull { slot ->
                        val cam = state.cameras.find { it.id == slot.cameraId }
                        if (cam != null && cam.isLiveStream) slot.index to cam else null
                    }
                }
                val backendAssignments = remember(visibleLivePairs, state.selectedSlotIndex, budgetVersion) {
                    DecoderBudgetScheduler.assignGridBackends(visibleLivePairs, state.selectedSlotIndex)
                }
                val staggerByCameraId = remember(visibleLivePairs) {
                    visibleLivePairs.mapIndexed { orderIdx, (_, cam) ->
                        cam.id to DecoderBudgetScheduler.staggerDelayMs(orderIdx)
                    }.toMap()
                }

                AdaptiveVideoWallGrid(
                    formation = formation,
                    isLandscape = isLandscape,
                    slots = state.slots,
                    cameras = state.cameras,
                    selectedSlotIndex = state.selectedSlotIndex,
                    backendAssignments = backendAssignments,
                    staggerByCameraId = staggerByCameraId,
                    networkGeneration = networkGeneration,
                    activeGridLiveCount = visibleLivePairs.size,
                    showLabels = state.showLabels,
                    motionClockSec = state.motionClockSec,
                    bandwidthSeries = state.bandwidthSeries,
                    onSlotTap = { idx ->
                        onSelectSlot(idx)
                        bumpChrome()
                    },
                    onSlotDoubleTap = { idx ->
                        onToggleSolo(idx)
                        bumpChrome()
                    },
                    onEmptySlotClick = { idx ->
                        onSelectSlot(idx)
                        activeSheet = LiveSheetType.CAMERAS
                        bumpChrome()
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = if (isLandscape) 2.dp else 56.dp,
                            bottom = if (isLandscape) 2.dp else 72.dp,
                            start = 2.dp,
                            end = 2.dp
                        )
                )
            }
        }

        // Floating Split Top Header (Immersive full-screen: clean 8dp top margin, no system status bar collision)
        AnimatedVisibility(
            visible = chromeVisible || anyPopupOpen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (state.soloSlotIndex != null) {
                            GlassCircleButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Exit solo fullscreen",
                                onClick = {
                                    onExitSolo()
                                    bumpChrome()
                                },
                                testTag = "live_exit_solo_button"
                            )
                        } else {
                            GlassCircleButton(
                                icon = Icons.Filled.Menu,
                                contentDescription = stringResource(R.string.cd_open_menu),
                                onClick = {
                                    drawerOpen = true
                                    bumpChrome()
                                },
                                testTag = "live_menu_button"
                            )
                        }

                        if (state.soloSlotIndex == null) {
                            GlassPill(
                                onClick = {
                                    activeSheet = LiveSheetType.DIMENSIONS
                                    bumpChrome()
                                },
                                contentPaddingHorizontal = 10.dp,
                                modifier = Modifier.testTag("live_dimensions_pill")
                            ) {
                                Icon(
                                    Icons.Filled.GridView,
                                    contentDescription = stringResource(R.string.cd_layout_dimensions),
                                    tint = VmsColors.InkPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = formation.label,
                                    style = VmsMonoStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                    color = VmsColors.InkPrimary
                                )
                            }

                            Box {
                                GlassPill(
                                    onClick = {
                                        layoutMenuOpen = true
                                        bumpChrome()
                                    },
                                    contentPaddingHorizontal = 11.dp,
                                    modifier = Modifier.testTag("live_layout_selector_pill")
                                ) {
                                    if (activeLayout.isRealLive) {
                                        PulsingLiveDot(color = VmsColors.LiveEmerald, size = 6.dp)
                                    }
                                    Text(
                                        text = activeLayout.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VmsColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Icon(
                                        Icons.Filled.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.cd_select_layout),
                                        tint = VmsColors.InkSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = layoutMenuOpen,
                                    onDismissRequest = { layoutMenuOpen = false },
                                    containerColor = VmsColors.BgGlassStrong,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(0.75.dp, VmsColors.BorderRim)
                                ) {
                                    state.layouts.forEach { lay ->
                                        val selected = lay.id == state.activeLayoutId
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    if (lay.isRealLive) {
                                                        PulsingLiveDot(VmsColors.LiveEmerald, 6.dp)
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = lay.name,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = if (selected) VmsColors.InkPrimary else VmsColors.InkSecondary
                                                        )
                                                        Text(
                                                            text = "${ZagrosCameraRegistry.formationById(lay.formationId).label} · ${lay.cameraIds.count { it != null }} cams",
                                                            style = VmsMonoStyle.copy(fontSize = 10.sp),
                                                            color = VmsColors.InkTertiary
                                                        )
                                                    }
                                                    if (selected) {
                                                        Icon(Icons.Filled.Check, null, tint = VmsColors.BrandCrimson, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            },
                                            onClick = {
                                                layoutMenuOpen = false
                                                onSelectLayout(lay.id)
                                            }
                                        )
                                    }
                                }
                            }
                        } else {
                            val soloCam = state.cameras.find { it.id == state.slots.getOrNull(state.soloSlotIndex)?.cameraId }
                            GlassPill(contentPaddingHorizontal = 12.dp) {
                                PulsingLiveDot(VmsColors.LiveEmerald, 6.dp)
                                Text(
                                    text = soloCam?.name ?: "Solo Camera",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VmsColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        GlassCircleButton(
                            icon = Icons.Filled.Notifications,
                            contentDescription = stringResource(R.string.cd_ai_alerts),
                            badgeCount = unreadAlerts,
                            onClick = {
                                activeSheet = LiveSheetType.ALERTS
                                bumpChrome()
                            },
                            testTag = "live_alerts_button"
                        )

                        Box {
                            GlassCircleButton(
                                icon = Icons.Filled.MoreHoriz,
                                contentDescription = stringResource(R.string.cd_more_options),
                                onClick = {
                                    overflowMenuOpen = true
                                    bumpChrome()
                                },
                                testTag = "live_overflow_button"
                            )

                            DropdownMenu(
                                expanded = overflowMenuOpen,
                                onDismissRequest = { overflowMenuOpen = false },
                                containerColor = VmsColors.BgGlassStrong,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(0.75.dp, VmsColors.BorderRim)
                            ) {
                                OverflowItem(Icons.Filled.ControlCamera, "PTZ Control Studio") {
                                    overflowMenuOpen = false
                                    onOpenPtz()
                                }
                                OverflowItem(Icons.Filled.AddCircleOutline, "Add Camera (21)") {
                                    overflowMenuOpen = false
                                    activeSheet = LiveSheetType.CAMERAS
                                }
                                OverflowItem(Icons.Filled.Fullscreen, if (state.soloSlotIndex != null) "Exit Solo View" else "Solo Selected Camera") {
                                    overflowMenuOpen = false
                                    if (state.soloSlotIndex != null) onExitSolo() else onToggleSolo(state.selectedSlotIndex)
                                }
                                OverflowItem(Icons.Filled.Schedule, "Patrol Schedules") {
                                    overflowMenuOpen = false
                                    activeSheet = LiveSheetType.SCHEDULES
                                }
                                OverflowItem(Icons.Filled.CameraAlt, "Wall Snapshot") {
                                    overflowMenuOpen = false
                                    onSnapshot(null)
                                }
                                OverflowItem(Icons.Filled.VisibilityOff, "Cinema Mode (Hide UI)") {
                                    overflowMenuOpen = false
                                    chromeVisible = false
                                }
                                HorizontalDivider(color = VmsColors.Hairline, modifier = Modifier.padding(vertical = 4.dp))
                                OverflowItem(Icons.Filled.DeleteOutline, "Close All Cameras", tint = VmsColors.AccentInk) {
                                    overflowMenuOpen = false
                                    onCloseAllCameras()
                                }
                            }
                        }
                    }
                }

                // Active Patrol Schedule Banner
                val activeSchedule = state.schedules.find { it.id == state.activeScheduleId }
                if (activeSchedule != null) {
                    Surface(
                        shape = CircleShape,
                        color = VmsColors.BgGlassStrong,
                        border = BorderStroke(0.75.dp, VmsColors.BrandCrimson.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PulsingLiveDot(VmsColors.BrandCrimson, 6.dp)
                            Text(
                                text = "${activeSchedule.name} · Next in ${state.scheduleRemainingSec}s",
                                style = VmsMonoStyle.copy(fontSize = 11.sp),
                                color = VmsColors.InkPrimary
                            )
                            Spacer(Modifier.weight(1f))
                            Surface(
                                shape = CircleShape,
                                color = VmsColors.AccentSoft,
                                modifier = Modifier.clickable { onToggleSchedule(activeSchedule.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.Stop, null, tint = VmsColors.AccentInk, modifier = Modifier.size(12.dp))
                                    Text("Stop", style = MaterialTheme.typography.labelMedium, color = VmsColors.AccentInk)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bug 5: Solo Fullscreen Floating Control Panel REPLACES the bottom Live|Playback|AI footer!
        AnimatedVisibility(
            visible = state.soloSlotIndex != null && (chromeVisible || anyPopupOpen) && activeSheet == null && !drawerOpen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp, start = 12.dp, end = 12.dp)
        ) {
            val soloIdx = state.soloSlotIndex
            val soloSlot = soloIdx?.let { state.slots.getOrNull(it) }
            val soloCam = soloSlot?.cameraId?.let { id -> state.cameras.find { it.id == id } }
            if (soloIdx != null && soloSlot != null && soloCam != null) {
                Surface(
                    shape = CircleShape,
                    color = VmsColors.BgGlassStrong,
                    border = BorderStroke(0.75.dp, VmsColors.BorderRim),
                    shadowElevation = 14.dp
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SoloChip(
                            label = soloSlot.fx.stream.code,
                            active = soloSlot.fx.stream == StreamQuality.MAIN,
                            onClick = { onCycleSlotStream(soloIdx); bumpChrome() }
                        )
                        if (soloCam.hasAacAudioOnMain) {
                            SoloIconChip(
                                icon = if (soloSlot.fx.audioUnmuted) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                                label = if (soloSlot.fx.audioUnmuted) "Audio" else "Muted",
                                active = soloSlot.fx.audioUnmuted,
                                onClick = { onToggleSlotAudio(soloIdx); bumpChrome() }
                            )
                        }
                        SoloIconChip(
                            icon = Icons.Filled.GridOn,
                            label = "Grid",
                            active = soloSlot.fx.grid,
                            onClick = { onToggleSlotGrid(soloIdx); bumpChrome() }
                        )
                        SoloIconChip(
                            icon = Icons.Filled.Speed,
                            label = "Mbps",
                            active = soloSlot.fx.bandwidth,
                            onClick = { onToggleSlotBandwidth(soloIdx); bumpChrome() }
                        )
                        SoloIconChip(
                            icon = Icons.Filled.ShowChart,
                            label = "Motion",
                            active = soloSlot.fx.motion,
                            onClick = { onToggleSlotMotion(soloIdx); bumpChrome() }
                        )
                        SoloIconChip(
                            icon = Icons.Filled.CameraAlt,
                            label = "Snap",
                            active = false,
                            onClick = { onSnapshot(soloCam.name); bumpChrome() }
                        )
                        if (soloCam.ptz) {
                            SoloIconChip(
                                icon = Icons.Filled.ControlCamera,
                                label = "PTZ",
                                active = false,
                                onClick = { onOpenPtz() }
                            )
                        }
                        SoloIconChip(
                            icon = Icons.Filled.Close,
                            label = "Close",
                            active = false,
                            tint = VmsColors.AccentInk,
                            onClick = { onRemoveCamera(soloIdx) }
                        )
                    }
                }
            }
        }

        // Left Slide-Over Navigation Drawer
        LiveNavigationDrawer(
            visible = drawerOpen,
            loggedInUser = loggedInUser,
            state = state,
            onDismiss = { drawerOpen = false },
            onToggleSchedule = { onToggleSchedule(it); drawerOpen = false },
            onOpenCameras = { drawerOpen = false; activeSheet = LiveSheetType.CAMERAS },
            onOpenPtz = { drawerOpen = false; onOpenPtz() },
            onOpenPlayback = { drawerOpen = false; onNavigateToPlayback() },
            onToggleDataSaver = onToggleDataSaver,
            onSignOut = { drawerOpen = false; onSignOut() }
        )

        // Adaptive Bottom Sheet (Portrait) / Right Side Card (Landscape)
        LiveSheetHost(
            activeSheet = activeSheet,
            isLandscape = isLandscape,
            state = state,
            onDismiss = { activeSheet = null },
            onChangeFormation = onChangeFormation,
            onToggleLabels = onToggleLabels,
            onToggleDataSaver = onToggleDataSaver,
            onSaveLayout = onSaveLayout,
            onRevertLayout = onRevertLayout,
            onAddCamera = onAddCamera,
            onToggleSchedule = onToggleSchedule,
            onMarkAlertRead = onMarkAlertRead,
            onMarkAllAlertsRead = onMarkAllAlertsRead,
            onJumpToCamera = { camId ->
                activeSheet = null
                onAddCamera(camId)
            }
        )
    }
}

@Composable
private fun AdaptiveVideoWallGrid(
    formation: com.example.data.Formation,
    isLandscape: Boolean,
    slots: List<com.example.data.LiveSlot>,
    cameras: List<com.example.data.Camera>,
    selectedSlotIndex: Int,
    backendAssignments: Map<String, StreamBackend>,
    staggerByCameraId: Map<String, Long>,
    networkGeneration: Int,
    activeGridLiveCount: Int,
    showLabels: Boolean,
    motionClockSec: Float,
    bandwidthSeries: Map<Int, List<Float>>,
    onSlotTap: (Int) -> Unit,
    onSlotDoubleTap: (Int) -> Unit,
    onEmptySlotClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val cols = if (isLandscape) formation.landscapeCols else formation.portraitCols
    val rows = if (isLandscape) formation.landscapeRows else formation.portraitRows
    val cells = if (isLandscape) formation.landscapeCells else formation.portraitCells
    val gap = 2.dp

    BoxWithConstraints(modifier = modifier) {
        val cellW = (maxWidth - gap * (cols - 1)) / cols
        val cellH = (maxHeight - gap * (rows - 1)) / rows

        cells.forEachIndexed { idx, cell ->
            val slot = slots.getOrNull(idx) ?: return@forEachIndexed
            val cam = cameras.find { it.id == slot.cameraId }
            val w = cellW * cell.colSpan + gap * (cell.colSpan - 1)
            val h = cellH * cell.rowSpan + gap * (cell.rowSpan - 1)
            val x = (cellW + gap) * cell.col
            val y = (cellH + gap) * cell.row

            LiveCameraTile(
                slot = slot,
                camera = cam,
                isSelected = idx == selectedSlotIndex,
                isSolo = false,
                isStreamActive = true,
                backend = cam?.let { backendAssignments[it.id] } ?: StreamBackend.MEDIA3_HW,
                staggerDelayMs = cam?.let { staggerByCameraId[it.id] } ?: 0L,
                networkGeneration = networkGeneration,
                activeGridLiveCount = activeGridLiveCount,
                showLabels = showLabels,
                topOverlayInset = 6.dp,
                bottomOverlayInset = 0.dp,
                motionClockSec = motionClockSec,
                bandwidthHistory = bandwidthSeries[slot.index].orEmpty(),
                onTap = { onSlotTap(idx) },
                onDoubleTap = { onSlotDoubleTap(idx) },
                onEmptyClick = { onEmptySlotClick(idx) },
                modifier = Modifier
                    .offset(x = x, y = y)
                    .size(width = w, height = h)
            )
        }
    }
}

@Composable
private fun OverflowItem(
    icon: ImageVector,
    title: String,
    tint: Color = VmsColors.InkPrimary,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.bodyMedium, color = tint)
            }
        },
        onClick = onClick
    )
}

@Composable
private fun SoloChip(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (active) VmsColors.InkPrimary else VmsColors.BgSubtle,
        border = BorderStroke(0.5.dp, if (active) Color.Transparent else VmsColors.BorderRim),
        modifier = Modifier
            .height(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = label,
                style = VmsMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = if (active) VmsColors.BgCanvas else VmsColors.InkPrimary
            )
        }
    }
}

@Composable
private fun SoloIconChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    tint: Color = VmsColors.InkPrimary,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (active) VmsColors.AccentSoft else VmsColors.BgSubtle,
        border = BorderStroke(0.5.dp, if (active) VmsColors.BrandCrimson.copy(alpha = 0.55f) else VmsColors.BorderRim),
        modifier = Modifier
            .height(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (active) VmsColors.AccentInk else tint, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) VmsColors.AccentInk else tint)
        }
    }
}
