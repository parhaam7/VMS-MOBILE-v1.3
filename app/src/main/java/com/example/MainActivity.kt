package com.example

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppTab
import com.example.ui.components.FloatingBottomCapsuleDock
import com.example.ui.components.FloatingLandscapeNavRail
import com.example.ui.components.ShutterFlashOverlay
import com.example.ui.components.VmsToastOverlay
import com.example.ui.live.LiveScreen
import com.example.ui.live.PtzStudioScreen
import com.example.ui.login.LoginScreen
import com.example.ui.playback.PlaybackScreen
import com.example.ui.reports.AiReportsScreen
import com.example.ui.theme.VmsColors
import com.example.ui.theme.VmsMobileTheme
import com.example.viewmodel.AiReportsViewModel
import com.example.viewmodel.LiveAndAuthViewModel
import com.example.viewmodel.PlaybackViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        applyImmersiveFullscreen()

        setContent {
            VmsMobileTheme {
                VmsMobileApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveFullscreen()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveFullscreen()
        }
    }

    private fun applyImmersiveFullscreen() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
fun VmsMobileApp(
    liveAuthVm: LiveAndAuthViewModel = viewModel(),
    playbackVm: PlaybackViewModel = viewModel(),
    aiVm: AiReportsViewModel = viewModel()
) {
    val authState by liveAuthVm.auth.collectAsState()
    val liveState by liveAuthVm.live.collectAsState()
    val playbackState by playbackVm.state.collectAsState()
    val aiState by aiVm.state.collectAsState()

    // Mandatory Boot Login Screen (never bypasses on cold launch)
    if (!authState.isAuthenticated) {
        LoginScreen(
            state = authState,
            onUsernameChange = liveAuthVm::updateUsername,
            onPasswordChange = liveAuthVm::updatePassword,
            onCaptchaInputChange = liveAuthVm::updateCaptchaInput,
            onRefreshCaptcha = liveAuthVm::refreshCaptcha,
            onLoginClick = liveAuthVm::attemptLogin
        )
        return
    }

    var activeTab by remember { mutableStateOf(AppTab.LIVE) }
    var globalNavAllowed by remember { mutableStateOf(true) }

    // Return to Live tab on system back from Playback or AI root
    BackHandler(enabled = activeTab != AppTab.LIVE && !liveState.ptzOpen) {
        activeTab = AppTab.LIVE
        globalNavAllowed = true
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VmsColors.BgCanvas)
    ) {
        val isLandscape = maxWidth > maxHeight && maxWidth >= 560.dp

        if (liveState.ptzOpen) {
            PtzStudioScreen(
                state = liveState,
                isLandscape = isLandscape,
                onBack = liveAuthVm::closePtzStudio,
                onSelectCamera = liveAuthVm::selectPtzCamera,
                onNudge = liveAuthVm::nudgePtz,
                onUpdatePtz = liveAuthVm::updatePtzState,
                onResetHome = liveAuthVm::resetPtzHome,
                onApplyPreset = liveAuthVm::applyPtzPreset,
                onSavePreset = liveAuthVm::saveNewPtzPreset,
                onDeletePreset = liveAuthVm::deletePtzPreset,
                onToggleTour = liveAuthVm::togglePtzTour
            )
        } else {
            when (activeTab) {
                AppTab.LIVE -> LiveScreen(
                    state = liveState,
                    loggedInUser = authState.loggedInUser,
                    isLandscape = isLandscape,
                    onSelectLayout = { liveAuthVm.selectLayout(it) },
                    onChangeFormation = liveAuthVm::changeFormation,
                    onToggleLabels = liveAuthVm::toggleLabels,
                    onToggleDataSaver = liveAuthVm::toggleDataSaver,
                    onSelectSlot = liveAuthVm::selectSlot,
                    onToggleSolo = liveAuthVm::toggleSoloSlot,
                    onExitSolo = liveAuthVm::exitSolo,
                    onAddCamera = liveAuthVm::addOrFocusCamera,
                    onRemoveCamera = liveAuthVm::removeCameraAtSlot,
                    onCloseAllCameras = liveAuthVm::closeAllCameras,
                    onSaveLayout = liveAuthVm::saveLayoutChanges,
                    onRevertLayout = liveAuthVm::revertLayoutChanges,
                    onToggleSlotGrid = { idx -> liveAuthVm.updateSlotFx(idx) { it.copy(grid = !it.grid) } },
                    onToggleSlotBandwidth = { idx -> liveAuthVm.updateSlotFx(idx) { it.copy(bandwidth = !it.bandwidth) } },
                    onToggleSlotMotion = { idx -> liveAuthVm.updateSlotFx(idx) { it.copy(motion = !it.motion) } },
                    onToggleSlotAudio = { idx -> liveAuthVm.updateSlotFx(idx) { it.copy(audioUnmuted = !it.audioUnmuted) } },
                    onCycleSlotStream = liveAuthVm::cycleSlotStream,
                    onSnapshot = liveAuthVm::triggerWallSnapshot,
                    onToggleSchedule = liveAuthVm::toggleSchedule,
                    onMarkAlertRead = liveAuthVm::markAlertRead,
                    onMarkAllAlertsRead = liveAuthVm::markAllAlertsRead,
                    onOpenPtz = { liveAuthVm.openPtzStudio() },
                    onNavigateToPlayback = {
                        activeTab = AppTab.PLAYBACK
                        globalNavAllowed = true
                    },
                    onSignOut = liveAuthVm::signOut,
                    onGlobalNavVisibleChanged = { globalNavAllowed = it }
                )

                AppTab.PLAYBACK -> PlaybackScreen(
                    state = playbackState,
                    isLandscape = isLandscape,
                    onSelectLayoutPreset = playbackVm::selectLayoutPreset,
                    onToggleTreeCamera = playbackVm::toggleTreeCamera,
                    onToggleDir = playbackVm::toggleDirExpanded,
                    onSearchChange = playbackVm::updateSearchQuery,
                    onRemoveTile = playbackVm::removeTile,
                    onClearStage = playbackVm::clearStage,
                    onToggleSolo = playbackVm::toggleSoloTile,
                    onExitSolo = playbackVm::exitSolo,
                    onCommitRange = playbackVm::commitRange,
                    onTogglePlayPause = playbackVm::togglePlayPause,
                    onToggleReverse = playbackVm::toggleReverse,
                    onSeekBy = playbackVm::seekBy,
                    onSeekTo = playbackVm::seekTo,
                    onSetSpeed = playbackVm::setSpeed,
                    onToggleMotionOverlay = playbackVm::toggleMotionOverlay,
                    onExportClip = playbackVm::exportClip,
                    onGlobalNavVisibleChanged = { globalNavAllowed = it }
                )

                AppTab.AI -> {
                    val windowEvents = remember(aiState.events, aiState.timeWindow, aiState.nowMs) {
                        aiVm.filteredWindowEvents(aiState)
                    }
                    AiReportsScreen(
                        state = aiState,
                        windowEvents = windowEvents,
                        isLandscape = isLandscape,
                        onToggleLiveStream = aiVm::toggleLiveStreaming,
                        onSelectWindow = aiVm::selectTimeWindow,
                        onSelectPivot = aiVm::selectPivotMode,
                        onOpenEngineDetail = aiVm::openEngineDetail,
                        onOpenCameraDetail = aiVm::openCameraDetail,
                        onCloseDetail = aiVm::closeDetail,
                        onSetAlertsOnly = aiVm::setAlertsOnly,
                        onJumpToLiveCamera = { camId ->
                            liveAuthVm.jumpToCameraOnLive(camId)
                            activeTab = AppTab.LIVE
                            globalNavAllowed = false
                        }
                    )
                }
            }

            // Adaptive Floating Navigation Chrome:
            // Hidden automatically whenever a pop-up/sheet/drawer/Solo Fullscreen is active!
            val showNav = (activeTab == AppTab.AI && aiState.detailSelection == null) ||
                (activeTab != AppTab.AI && globalNavAllowed)
            AnimatedVisibility(
                visible = showNav,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160)),
                modifier = Modifier.align(if (isLandscape) Alignment.CenterEnd else Alignment.BottomCenter)
            ) {
                if (isLandscape) {
                    FloatingLandscapeNavRail(
                        activeTab = activeTab,
                        onSelectTab = {
                            activeTab = it
                            globalNavAllowed = true
                        }
                    )
                } else {
                    FloatingBottomCapsuleDock(
                        activeTab = activeTab,
                        onSelectTab = {
                            activeTab = it
                            globalNavAllowed = true
                        }
                    )
                }
            }
        }

        // Global Shutter Flash & Floating Toast Overlay
        ShutterFlashOverlay(flashNonce = liveState.shutterFlashNonce)
        val activeToast = liveState.toastMessage ?: playbackState.toastMessage
        VmsToastOverlay(
            message = activeToast,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp, start = 16.dp, end = 16.dp)
        )
    }
}
