package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
        setContent {
            VmsMobileTheme {
                VmsMobileApp()
            }
        }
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
    var chromeVisible by remember { mutableStateOf(true) }

    // Return to Live tab on system back from Playback or AI root
    BackHandler(enabled = activeTab != AppTab.LIVE && !liveState.ptzOpen) {
        activeTab = AppTab.LIVE
        chromeVisible = true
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
                        chromeVisible = true
                    },
                    onSignOut = liveAuthVm::signOut,
                    onChromeVisibilityChanged = { chromeVisible = it }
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
                    onChromeVisibilityChanged = { chromeVisible = it }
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
                            chromeVisible = true
                        }
                    )
                }
            }

            // Adaptive Floating Navigation Chrome (Portrait Bottom Capsule / Landscape Right Vertical Rail)
            val showNav = activeTab == AppTab.AI || chromeVisible
            AnimatedVisibility(
                visible = showNav,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(220)),
                modifier = Modifier.align(if (isLandscape) Alignment.CenterEnd else Alignment.BottomCenter)
            ) {
                if (isLandscape) {
                    FloatingLandscapeNavRail(
                        activeTab = activeTab,
                        onSelectTab = {
                            activeTab = it
                            chromeVisible = true
                        }
                    )
                } else {
                    FloatingBottomCapsuleDock(
                        activeTab = activeTab,
                        onSelectTab = {
                            activeTab = it
                            chromeVisible = true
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
                .statusBarsPadding()
                .padding(top = 64.dp, start = 16.dp, end = 16.dp)
        )
    }
}
