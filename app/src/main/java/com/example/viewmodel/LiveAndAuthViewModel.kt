package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Camera
import com.example.data.LiveAiAlert
import com.example.data.LiveLayout
import com.example.data.LiveSlot
import com.example.data.PtzPreset
import com.example.data.PtzState
import com.example.data.PtzTour
import com.example.data.Schedule
import com.example.data.StreamQuality
import com.example.data.TileFx
import com.example.data.ZagrosCameraRegistry
import com.example.network.ZagrosNetworkClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

data class AuthUiState(
    val isAuthenticated: Boolean = false,
    val username: String = "demo",
    val password: String = "m1234567",
    val loggedInUser: String = "demo",
    val failCount: Int = 0,
    val captchaRequired: Boolean = false,
    val captchaCode: String = "",
    val captchaInput: String = "",
    val errorMessage: String? = null,
    val shakeNonce: Int = 0
)

data class LiveUiState(
    val cameras: List<Camera> = ZagrosCameraRegistry.CAMERAS,
    val layouts: List<LiveLayout> = ZagrosCameraRegistry.INITIAL_LIVE_LAYOUTS,
    val activeLayoutId: String = "l-didenegar-main",
    val formationId: String = "2x3",
    val slots: List<LiveSlot> = emptyList(),
    val selectedSlotIndex: Int = 0,
    val soloSlotIndex: Int? = null,
    val showLabels: Boolean = true,
    val gridStreamQuality: StreamQuality = StreamQuality.SUB,
    val dataSaver: Boolean = true,
    val isLayoutModified: Boolean = false,
    val schedules: List<Schedule> = ZagrosCameraRegistry.INITIAL_SCHEDULES,
    val activeScheduleId: String? = null,
    val scheduleStepIndex: Int = 0,
    val scheduleRemainingSec: Int = 0,
    val alerts: List<LiveAiAlert> = ZagrosCameraRegistry.INITIAL_LIVE_ALERTS,
    val ptzOpen: Boolean = false,
    val ptzCameraId: String = "c1",
    val ptzState: PtzState = PtzState(),
    val ptzPresets: List<PtzPreset> = ZagrosCameraRegistry.INITIAL_PTZ_PRESETS,
    val ptzTours: List<PtzTour> = ZagrosCameraRegistry.INITIAL_PTZ_TOURS,
    val activeTourId: String? = null,
    val motionClockSec: Float = 0f,
    val bandwidthSeries: Map<Int, List<Float>> = emptyMap(),
    val shutterFlashNonce: Int = 0,
    val toastMessage: String? = null,
    val gatewaySynced: Boolean = false
)

class LiveAndAuthViewModel : ViewModel() {

    private val captchaAlphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private val _auth = MutableStateFlow(AuthUiState(captchaCode = generateCaptcha()))
    val auth: StateFlow<AuthUiState> = _auth.asStateFlow()

    private val _live = MutableStateFlow(buildInitialLiveState())
    val live: StateFlow<LiveUiState> = _live.asStateFlow()

    init {
        startTelemetryLoops()
    }

    private fun buildInitialLiveState(): LiveUiState {
        val defaultLayout = ZagrosCameraRegistry.INITIAL_LIVE_LAYOUTS.first()
        val slots = buildSlotsForLayout(defaultLayout, StreamQuality.SUB)
        val initialBw = slots.associate { slot ->
            val base = ZagrosCameraRegistry.CAMERAS.find { it.id == slot.cameraId }?.baseMbps ?: 2.8f
            val target = (base * StreamQuality.SUB.bitrateFactor).coerceAtLeast(0.4f)
            slot.index to List(16) { (target + (Random.nextFloat() - 0.5f) * 0.35f).coerceAtLeast(0.15f) }
        }
        return LiveUiState(
            activeLayoutId = defaultLayout.id,
            formationId = defaultLayout.formationId,
            slots = slots,
            showLabels = defaultLayout.showDetails,
            bandwidthSeries = initialBw
        )
    }

    private fun buildSlotsForLayout(layout: LiveLayout, defaultQuality: StreamQuality): List<LiveSlot> {
        val count = ZagrosCameraRegistry.formationById(layout.formationId).slotCount
        return List(count) { idx ->
            LiveSlot(
                index = idx,
                cameraId = layout.cameraIds.getOrNull(idx),
                fx = TileFx(stream = defaultQuality)
            )
        }
    }

    private fun generateCaptcha(length: Int = 8): String =
        (1..length).map { captchaAlphabet[Random.nextInt(captchaAlphabet.length)] }.joinToString("")

    // === Auth Actions ===
    fun updateUsername(value: String) {
        _auth.update { it.copy(username = value, errorMessage = null) }
    }

    fun updatePassword(value: String) {
        _auth.update { it.copy(password = value, errorMessage = null) }
    }

    fun updateCaptchaInput(value: String) {
        _auth.update { it.copy(captchaInput = value.uppercase().take(8), errorMessage = null) }
    }

    fun refreshCaptcha() {
        _auth.update { it.copy(captchaCode = generateCaptcha(), captchaInput = "", errorMessage = null) }
    }

    fun attemptLogin() {
        val current = _auth.value
        val user = current.username.trim()
        val pass = current.password

        if (current.captchaRequired) {
            if (current.captchaInput.trim().uppercase() != current.captchaCode) {
                _auth.update {
                    it.copy(
                        errorMessage = "Verification code does not match. Please try again.",
                        captchaCode = generateCaptcha(),
                        captchaInput = "",
                        shakeNonce = it.shakeNonce + 1
                    )
                }
                return
            }
        }

        val valid = user.equals("demo", ignoreCase = true) && pass == "m1234567"
        if (valid) {
            _auth.update {
                it.copy(
                    isAuthenticated = true,
                    loggedInUser = user,
                    failCount = 0,
                    captchaRequired = false,
                    captchaInput = "",
                    errorMessage = null
                )
            }
            syncZagrosGatewayStatus()
        } else {
            val nextFail = current.failCount + 1
            val needCaptcha = current.captchaRequired || nextFail >= 3
            val msg = when {
                user.isEmpty() || pass.isEmpty() -> "Enter both username and password."
                needCaptcha && !current.captchaRequired -> "Invalid credentials. Security verification required."
                else -> "Invalid username or password. Use demo / m1234567."
            }
            _auth.update {
                it.copy(
                    failCount = nextFail,
                    captchaRequired = needCaptcha,
                    captchaCode = if (needCaptcha) generateCaptcha() else it.captchaCode,
                    captchaInput = "",
                    errorMessage = msg,
                    shakeNonce = it.shakeNonce + 1
                )
            }
        }
    }

    fun signOut() {
        _live.update { it.copy(activeScheduleId = null, activeTourId = null, ptzOpen = false, soloSlotIndex = null) }
        _auth.value = AuthUiState(
            isAuthenticated = false,
            username = "demo",
            password = "m1234567",
            captchaCode = generateCaptcha()
        )
    }

    private fun syncZagrosGatewayStatus() {
        viewModelScope.launch {
            while (_auth.value.isAuthenticated) {
                val onlineUuids = ZagrosNetworkClient.fetchOnlineStreamIds()
                if (onlineUuids != null) {
                    _live.update { state ->
                        val updated = state.cameras.map { cam ->
                            if (!cam.isLiveStream) cam
                            else {
                                val isOnline = listOfNotNull(cam.mainStreamId, cam.subStreamId, cam.mobStreamId)
                                    .any { it in onlineUuids }
                                cam.copy(online = isOnline)
                            }
                        }
                        state.copy(cameras = updated, gatewaySynced = true)
                    }
                }
                delay(15_000L)
            }
        }
    }

    // === Live Wall Actions ===
    fun selectLayout(layoutId: String, stopSchedule: Boolean = true) {
        val state = _live.value
        val layout = state.layouts.find { it.id == layoutId } ?: return
        val quality = if (state.dataSaver) StreamQuality.SUB else state.gridStreamQuality
        val slots = buildSlotsForLayout(layout, quality)
        _live.update {
            it.copy(
                activeLayoutId = layout.id,
                formationId = layout.formationId,
                slots = slots,
                selectedSlotIndex = 0,
                soloSlotIndex = null,
                showLabels = layout.showDetails,
                isLayoutModified = false,
                activeScheduleId = if (stopSchedule) null else it.activeScheduleId
            )
        }
    }

    fun changeFormation(formationId: String) {
        val formation = ZagrosCameraRegistry.formationById(formationId)
        _live.update { state ->
            val newSlots = List(formation.slotCount) { idx ->
                val prev = state.slots.getOrNull(idx)
                prev?.copy(index = idx) ?: LiveSlot(idx, null, TileFx(stream = state.gridStreamQuality))
            }
            state.copy(
                formationId = formation.id,
                slots = newSlots,
                selectedSlotIndex = state.selectedSlotIndex.coerceIn(0, (formation.slotCount - 1).coerceAtLeast(0)),
                soloSlotIndex = state.soloSlotIndex?.takeIf { it < formation.slotCount },
                isLayoutModified = true
            )
        }
    }

    fun toggleLabels() {
        _live.update { it.copy(showLabels = !it.showLabels) }
    }

    fun toggleDataSaver(enabled: Boolean) {
        val targetQuality = if (enabled) StreamQuality.SUB else StreamQuality.MAIN
        _live.update { state ->
            state.copy(
                dataSaver = enabled,
                gridStreamQuality = targetQuality,
                slots = state.slots.map { it.copy(fx = it.fx.copy(stream = targetQuality)) }
            )
        }
        showToast(if (enabled) "Data Saver on · Grid switched to Sub stream" else "High Quality on · Grid switched to Main stream")
    }

    fun selectSlot(index: Int) {
        _live.update { it.copy(selectedSlotIndex = index) }
    }

    fun toggleSoloSlot(index: Int) {
        _live.update { state ->
            val slot = state.slots.getOrNull(index)
            if (slot?.cameraId == null) return@update state
            if (state.soloSlotIndex == index) {
                // Exit Solo: drop back to grid stream quality to protect MediaCodec pool
                val restored = state.slots.mapIndexed { i, s ->
                    if (i == index) s.copy(fx = s.fx.copy(stream = state.gridStreamQuality, audioUnmuted = false)) else s
                }
                state.copy(soloSlotIndex = null, slots = restored)
            } else {
                // Enter Solo: automatically upgrade active camera to MAIN stream (1080p/2K/4K)
                val upgraded = state.slots.mapIndexed { i, s ->
                    if (i == index) s.copy(fx = s.fx.copy(stream = StreamQuality.MAIN)) else s
                }
                state.copy(soloSlotIndex = index, selectedSlotIndex = index, slots = upgraded)
            }
        }
    }

    fun exitSolo() {
        val idx = _live.value.soloSlotIndex ?: return
        toggleSoloSlot(idx)
    }

    fun addOrFocusCamera(cameraId: String) {
        val state = _live.value
        val existingIdx = state.slots.indexOfFirst { it.cameraId == cameraId }
        if (existingIdx >= 0) {
            _live.update { s ->
                val updated = s.slots.mapIndexed { i, slot ->
                    if (i == existingIdx) slot.copy(pingNonce = slot.pingNonce + 1) else slot
                }
                s.copy(slots = updated, selectedSlotIndex = existingIdx)
            }
            val camName = state.cameras.find { it.id == cameraId }?.name ?: "Camera"
            showToast("$camName already on wall · Highlighted slot ${existingIdx + 1}")
            return
        }

        val targetIdx = state.slots.indexOfFirst { it.cameraId == null }
            .takeIf { it >= 0 }
            ?: state.selectedSlotIndex.coerceIn(0, (state.slots.size - 1).coerceAtLeast(0))

        _live.update { s ->
            val updated = s.slots.mapIndexed { i, slot ->
                if (i == targetIdx) slot.copy(cameraId = cameraId, fx = TileFx(stream = s.gridStreamQuality))
                else slot
            }
            s.copy(slots = updated, selectedSlotIndex = targetIdx, isLayoutModified = true)
        }
        val camName = state.cameras.find { it.id == cameraId }?.name ?: "Camera"
        showToast("Added $camName to slot ${targetIdx + 1}")
    }

    fun jumpToCameraOnLive(cameraId: String) {
        val state = _live.value
        // Check if camera ID exists in our live registry; map AI site cameras to corresponding facility cams
        val resolvedId = when (cameraId) {
            "site-gate3" -> "c1"
            "site-dock1" -> "c7"
            else -> cameraId
        }
        val existingIdx = state.slots.indexOfFirst { it.cameraId == resolvedId }
        if (existingIdx >= 0) {
            _live.update { it.copy(selectedSlotIndex = existingIdx) }
            if (state.soloSlotIndex != existingIdx) toggleSoloSlot(existingIdx)
        } else {
            addOrFocusCamera(resolvedId)
            val newIdx = _live.value.slots.indexOfFirst { it.cameraId == resolvedId }
            if (newIdx >= 0) toggleSoloSlot(newIdx)
        }
    }

    fun removeCameraAtSlot(index: Int) {
        _live.update { s ->
            val updated = s.slots.mapIndexed { i, slot ->
                if (i == index) slot.copy(cameraId = null, fx = TileFx(stream = s.gridStreamQuality)) else slot
            }
            s.copy(
                slots = updated,
                soloSlotIndex = if (s.soloSlotIndex == index) null else s.soloSlotIndex,
                isLayoutModified = true
            )
        }
    }

    fun closeAllCameras() {
        _live.update { s ->
            s.copy(
                slots = s.slots.map { it.copy(cameraId = null, fx = TileFx(stream = s.gridStreamQuality)) },
                soloSlotIndex = null,
                isLayoutModified = true
            )
        }
        showToast("Cleared all cameras from stage")
    }

    fun saveLayoutChanges() {
        _live.update { state ->
            val updatedLayouts = state.layouts.map { l ->
                if (l.id == state.activeLayoutId) {
                    l.copy(
                        formationId = state.formationId,
                        cameraIds = state.slots.map { it.cameraId },
                        showDetails = state.showLabels
                    )
                } else l
            }
            state.copy(layouts = updatedLayouts, isLayoutModified = false)
        }
        showToast("Layout changes saved")
    }

    fun revertLayoutChanges() {
        selectLayout(_live.value.activeLayoutId)
        showToast("Layout reverted to saved state")
    }

    fun updateSlotFx(index: Int, transform: (TileFx) -> TileFx) {
        _live.update { state ->
            val updated = state.slots.mapIndexed { i, slot ->
                if (i == index) slot.copy(fx = transform(slot.fx)) else slot
            }
            state.copy(slots = updated)
        }
    }

    fun cycleSlotStream(index: Int) {
        val current = _live.value.slots.getOrNull(index)?.fx?.stream ?: StreamQuality.MAIN
        val next = when (current) {
            StreamQuality.MAIN -> StreamQuality.SUB
            StreamQuality.SUB -> StreamQuality.MOB
            StreamQuality.MOB -> StreamQuality.MAIN
        }
        updateSlotFx(index) { it.copy(stream = next, audioUnmuted = if (next != StreamQuality.MAIN) false else it.audioUnmuted) }
        showToast("Stream profile switched to ${next.label}")
    }

    fun triggerWallSnapshot(label: String? = null) {
        _live.update { it.copy(shutterFlashNonce = it.shutterFlashNonce + 1) }
        showToast(if (label != null) "Snapshot saved · $label" else "Wall snapshot captured")
    }

    // === Schedules ===
    fun toggleSchedule(scheduleId: String) {
        val state = _live.value
        if (state.activeScheduleId == scheduleId) {
            _live.update { it.copy(activeScheduleId = null, scheduleRemainingSec = 0) }
            showToast("Patrol schedule stopped")
        } else {
            val sch = state.schedules.find { it.id == scheduleId } ?: return
            val firstStep = sch.steps.firstOrNull() ?: return
            selectLayout(firstStep.layoutId, stopSchedule = false)
            _live.update {
                it.copy(
                    activeScheduleId = sch.id,
                    scheduleStepIndex = 0,
                    scheduleRemainingSec = firstStep.durationSec
                )
            }
            showToast("Started schedule · ${sch.name}")
        }
    }

    // === Alerts ===
    fun markAlertRead(alertId: String) {
        _live.update { s ->
            s.copy(alerts = s.alerts.map { if (it.id == alertId) it.copy(read = true) else it })
        }
    }

    fun markAllAlertsRead() {
        _live.update { s -> s.copy(alerts = s.alerts.map { it.copy(read = true) }) }
        showToast("All alerts marked as read")
    }

    // === PTZ Studio ===
    fun openPtzStudio(cameraId: String? = null) {
        val state = _live.value
        val selectedCamId = state.slots.getOrNull(state.selectedSlotIndex)?.cameraId
        val ptzCameras = state.cameras.filter { it.ptz }
        val chosen = cameraId
            ?: selectedCamId?.takeIf { id -> state.cameras.any { it.id == id && it.ptz } }
            ?: ptzCameras.firstOrNull()?.id
            ?: "c1"
        _live.update { it.copy(ptzOpen = true, ptzCameraId = chosen) }
    }

    fun closePtzStudio() {
        _live.update { it.copy(ptzOpen = false, activeTourId = null) }
    }

    fun selectPtzCamera(cameraId: String) {
        _live.update { it.copy(ptzCameraId = cameraId, ptzState = PtzState(), activeTourId = null) }
    }

    fun nudgePtz(dx: Float, dy: Float) {
        _live.update { s ->
            val scale = s.ptzState.step * 2.2f
            val newPan = (s.ptzState.pan + (dx * scale).roundToInt()).coerceIn(-180, 180)
            val newTilt = (s.ptzState.tilt + (dy * scale).roundToInt()).coerceIn(-90, 90)
            s.copy(ptzState = s.ptzState.copy(pan = newPan, tilt = newTilt), activeTourId = null)
        }
    }

    fun updatePtzState(transform: (PtzState) -> PtzState) {
        _live.update { it.copy(ptzState = transform(it.ptzState)) }
    }

    fun resetPtzHome() {
        _live.update { it.copy(ptzState = PtzState(), activeTourId = null) }
        showToast("PTZ returned to Home position")
    }

    fun applyPtzPreset(preset: PtzPreset) {
        _live.update { s ->
            s.copy(
                ptzState = s.ptzState.copy(pan = preset.pan, tilt = preset.tilt, zoom = preset.zoom),
                activeTourId = null
            )
        }
        showToast("Moved to preset · ${preset.name}")
    }

    fun saveNewPtzPreset(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val cur = _live.value.ptzState
        val newPreset = PtzPreset(
            id = "pr-${System.currentTimeMillis()}",
            name = clean,
            pan = cur.pan,
            tilt = cur.tilt,
            zoom = cur.zoom
        )
        _live.update { it.copy(ptzPresets = it.ptzPresets + newPreset) }
        showToast("Saved preset · $clean")
    }

    fun deletePtzPreset(presetId: String) {
        _live.update { it.copy(ptzPresets = it.ptzPresets.filterNot { p -> p.id == presetId }) }
    }

    fun togglePtzTour(tourId: String) {
        val cur = _live.value.activeTourId
        if (cur == tourId) {
            _live.update { it.copy(activeTourId = null) }
            showToast("PTZ Auto-Tour stopped")
        } else {
            val tour = _live.value.ptzTours.find { it.id == tourId } ?: return
            _live.update { it.copy(activeTourId = tourId) }
            showToast("Running Auto-Tour · ${tour.name}")
        }
    }

    fun showToast(message: String) {
        _live.update { it.copy(toastMessage = message) }
        viewModelScope.launch {
            delay(2_600L)
            _live.update { if (it.toastMessage == message) it.copy(toastMessage = null) else it }
        }
    }

    // === Background Coroutine Tickers ===
    private fun startTelemetryLoops() {
        // 1-second ticker for schedules, bandwidth sparklines, and motion timeline
        viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val state = _live.value

                // Advance motion graph time
                val nextMotion = state.motionClockSec + 1f

                // Update live Mbps sparklines
                val nextBw = state.slots.associate { slot ->
                    val cam = state.cameras.find { it.id == slot.cameraId }
                    val base = if (cam != null && cam.online) cam.baseMbps else 0f
                    val target = base * slot.fx.stream.bitrateFactor
                    val jitter = (Random.nextFloat() - 0.5f) * maxOf(0.25f, target * 0.22f)
                    val value = if (base <= 0f) 0f else (target + jitter).coerceAtLeast(0.12f)
                    val prev = state.bandwidthSeries[slot.index].orEmpty()
                    slot.index to (prev + value).takeLast(18)
                }

                // Advance active patrol schedule
                var nextStep = state.scheduleStepIndex
                var nextRem = state.scheduleRemainingSec
                var switchLayoutId: String? = null
                if (state.activeScheduleId != null) {
                    val sch = state.schedules.find { it.id == state.activeScheduleId }
                    if (sch != null && sch.steps.isNotEmpty()) {
                        if (nextRem <= 1) {
                            nextStep = (nextStep + 1) % sch.steps.size
                            val step = sch.steps[nextStep]
                            nextRem = step.durationSec
                            switchLayoutId = step.layoutId
                        } else {
                            nextRem -= 1
                        }
                    }
                }

                _live.update {
                    it.copy(
                        motionClockSec = nextMotion,
                        bandwidthSeries = nextBw,
                        scheduleStepIndex = nextStep,
                        scheduleRemainingSec = nextRem
                    )
                }

                if (switchLayoutId != null) {
                    selectLayout(switchLayoutId, stopSchedule = false)
                }
            }
        }

        // PTZ Auto-Tour stepper loop
        viewModelScope.launch {
            var tourPresetCursor = 0
            while (true) {
                val activeId = _live.value.activeTourId
                if (activeId == null) {
                    delay(600L)
                    tourPresetCursor = 0
                    continue
                }
                val tour = _live.value.ptzTours.find { it.id == activeId }
                if (tour == null || tour.presetIds.isEmpty()) {
                    delay(600L)
                    continue
                }
                val presetId = tour.presetIds[tourPresetCursor % tour.presetIds.size]
                val preset = _live.value.ptzPresets.find { it.id == presetId }
                if (preset != null) {
                    _live.update { s ->
                        if (s.activeTourId == activeId) {
                            s.copy(ptzState = s.ptzState.copy(pan = preset.pan, tilt = preset.tilt, zoom = preset.zoom))
                        } else s
                    }
                }
                tourPresetCursor++
                delay((tour.dwellSec * 1000L).coerceAtLeast(2_000L))
            }
        }
    }
}
