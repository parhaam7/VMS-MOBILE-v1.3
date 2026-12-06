package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CameraTreeNode
import com.example.data.PlaybackCatalog
import com.example.data.PlaybackClock
import com.example.data.PlaybackRange
import com.example.data.PlaybackTile
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val tiles: List<PlaybackTile> = emptyList(),
    val soloTileUid: String? = null,
    val range: PlaybackRange? = null,
    val clock: PlaybackClock = PlaybackClock(),
    val motionOverlayOn: Boolean = false,
    val expandedDirIds: Set<String> = PlaybackCatalog.defaultExpandedDirIds(),
    val searchQuery: String = "",
    val toastMessage: String? = null
)

class PlaybackViewModel : ViewModel() {

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var tileCounter = 0

    init {
        viewModelScope.launch {
            while (true) {
                delay(50L) // ~20fps smooth playback canvas & timeline advancement
                val cur = _state.value
                if (cur.range != null && cur.clock.playing && cur.clock.durationSec > 0f) {
                    val delta = 0.05f * cur.clock.rate * cur.clock.direction
                    val nextPos = (cur.clock.positionSec + delta)
                    when {
                        nextPos >= cur.clock.durationSec -> {
                            _state.update {
                                it.copy(clock = it.clock.copy(positionSec = it.clock.durationSec, playing = false))
                            }
                        }
                        nextPos <= 0f -> {
                            _state.update {
                                it.copy(clock = it.clock.copy(positionSec = 0f, playing = false, direction = 1))
                            }
                        }
                        else -> {
                            _state.update { it.copy(clock = it.clock.copy(positionSec = nextPos)) }
                        }
                    }
                }
            }
        }
    }

    fun selectLayoutPreset(layoutIndex: Int) {
        val preset = PlaybackCatalog.LAYOUT_PRESETS.getOrNull(layoutIndex) ?: return
        _state.update { s ->
            val alreadySelected = s.tiles.isNotEmpty() && s.tiles.all { it.layoutIdx == layoutIndex }
            if (alreadySelected) {
                s.copy(tiles = emptyList(), soloTileUid = null, range = null, clock = PlaybackClock())
            } else {
                val generated = List(preset.cameraCount) { idx ->
                    val id = ++tileCounter
                    PlaybackTile(
                        uid = "pb-lay-$layoutIndex-$idx-$id",
                        label = "${preset.name} · Cam ${idx + 1}",
                        path = "Layout / ${preset.name}",
                        seed = (layoutIndex + 1) * 31 + (idx + 1) * 19,
                        layoutIdx = layoutIndex
                    )
                }
                s.copy(tiles = generated, soloTileUid = null)
            }
        }
    }

    fun toggleTreeCamera(cam: CameraTreeNode.CameraLeaf) {
        _state.update { s ->
            val exists = s.tiles.any { it.cameraId == cam.id }
            if (exists) {
                val filtered = s.tiles.filterNot { it.cameraId == cam.id }
                s.copy(
                    tiles = filtered,
                    soloTileUid = s.soloTileUid?.takeIf { uid -> filtered.any { it.uid == uid } },
                    range = if (filtered.isEmpty()) null else s.range
                )
            } else {
                val cleaned = s.tiles.filter { it.layoutIdx == null }
                val newTile = PlaybackTile(
                    uid = "pb-cam-${++tileCounter}",
                    label = cam.name,
                    path = cam.path,
                    seed = cam.seed,
                    cameraId = cam.id
                )
                s.copy(tiles = cleaned + newTile)
            }
        }
    }

    fun toggleDirExpanded(dirId: String) {
        _state.update { s ->
            val next = if (dirId in s.expandedDirIds) s.expandedDirIds - dirId else s.expandedDirIds + dirId
            s.copy(expandedDirIds = next)
        }
    }

    fun updateSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun removeTile(uid: String) {
        _state.update { s ->
            val filtered = s.tiles.filterNot { it.uid == uid }
            s.copy(
                tiles = filtered,
                soloTileUid = if (s.soloTileUid == uid) null else s.soloTileUid,
                range = if (filtered.isEmpty()) null else s.range,
                clock = if (filtered.isEmpty()) PlaybackClock() else s.clock
            )
        }
    }

    fun clearStage() {
        _state.update {
            it.copy(
                tiles = emptyList(),
                soloTileUid = null,
                range = null,
                clock = PlaybackClock(),
                motionOverlayOn = false
            )
        }
        showToast("Playback stage cleared")
    }

    fun toggleSoloTile(uid: String) {
        _state.update { s ->
            s.copy(soloTileUid = if (s.soloTileUid == uid) null else uid)
        }
    }

    fun exitSolo() {
        _state.update { it.copy(soloTileUid = null) }
    }

    fun commitRange(range: PlaybackRange) {
        val durationSec = ((range.to.toTotalMinutes() - range.from.toTotalMinutes()) * 60f).coerceAtLeast(60f)
        _state.update {
            it.copy(
                range = range,
                clock = PlaybackClock(
                    playing = true,
                    rate = 1f,
                    direction = 1,
                    positionSec = 0f,
                    durationSec = durationSec
                )
            )
        }
        showToast("Playback started · ${PlaybackCatalog.formatTime(range.from)}–${PlaybackCatalog.formatTime(range.to)}")
    }

    fun togglePlayPause() {
        _state.update { s ->
            val c = s.clock
            if (c.durationSec <= 0f) return@update s
            if (c.playing) {
                s.copy(clock = c.copy(playing = false))
            } else {
                val restartPos = when {
                    c.direction > 0 && c.positionSec >= c.durationSec -> 0f
                    c.direction < 0 && c.positionSec <= 0f -> c.durationSec
                    else -> c.positionSec
                }
                s.copy(clock = c.copy(playing = true, positionSec = restartPos))
            }
        }
    }

    fun toggleReverse() {
        _state.update { s ->
            val c = s.clock
            val nextDir = if (c.direction < 0) 1 else -1
            val nextPos = if (nextDir < 0 && c.positionSec <= 0f) c.durationSec else c.positionSec
            s.copy(clock = c.copy(direction = nextDir, positionSec = nextPos, playing = true))
        }
    }

    fun seekBy(deltaSec: Float) {
        _state.update { s ->
            val c = s.clock
            val clamped = (c.positionSec + deltaSec).coerceIn(0f, c.durationSec)
            s.copy(clock = c.copy(positionSec = clamped))
        }
    }

    fun seekTo(positionSec: Float) {
        _state.update { s ->
            val clamped = positionSec.coerceIn(0f, s.clock.durationSec)
            s.copy(clock = s.clock.copy(positionSec = clamped))
        }
    }

    fun setSpeed(rate: Float) {
        _state.update { s -> s.copy(clock = s.clock.copy(rate = rate)) }
    }

    fun toggleMotionOverlay() {
        _state.update { it.copy(motionOverlayOn = !it.motionOverlayOn) }
    }

    fun exportClip() {
        val r = _state.value.range
        val label = if (r != null) {
            "${PlaybackCatalog.formatDateShort(r.date)} · ${PlaybackCatalog.formatTime(r.from)}–${PlaybackCatalog.formatTime(r.to)}"
        } else "Active clip"
        showToast("Clip export queued ($label)")
    }

    fun showToast(message: String) {
        _state.update { it.copy(toastMessage = message) }
        viewModelScope.launch {
            delay(2_600L)
            _state.update { if (it.toastMessage == message) it.copy(toastMessage = null) else it }
        }
    }
}
