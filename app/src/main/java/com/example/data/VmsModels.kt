package com.example.data

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color

enum class AppTab(val label: String) {
    LIVE("Live"),
    PLAYBACK("Playback"),
    AI("AI")
}

enum class StreamQuality(val code: String, val label: String, val bitrateFactor: Float) {
    MAIN("MAIN", "Main (HD/4K)", 1.0f),
    SUB("SUB", "Sub (SD)", 0.42f),
    MOB("MOB", "Mobile (Low)", 0.22f)
}

enum class LiveTransportProtocol(val badge: String, val detailLabel: String) {
    RTSP("RTSP", "LIVE · RTSP"),
    RTSP_SW("RTSP·SW", "LIVE · SW"),
    HLS("HLS", "LIVE · HLS"),
    MP4("MP4", "LIVE · MP4"),
    SNAPSHOT("SNAP", "SNAPSHOT"),
    CONNECTING("SYNC", "CONNECTING"),
    OFFLINE("OFF", "OFFLINE")
}

enum class StreamFailureClass {
    NONE,
    DNS_UNREACHABLE,
    DECODER_RESOURCE,
    NETWORK_TRANSPORT,
    SOURCE_UNAVAILABLE,
    STALL_TIMEOUT,
    TLS_ERROR
}

data class StreamTelemetry(
    val cameraId: String = "",
    val sessionId: Long = 0L,
    val profile: StreamQuality = StreamQuality.SUB,
    val protocol: LiveTransportProtocol = LiveTransportProtocol.CONNECTING,
    val hasFirstFrame: Boolean = false,
    val decoderName: String = "",
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val firstFrameMs: Long = 0L,
    val renderedFrames: Long = 0L,
    val droppedFrames: Long = 0L,
    val measuredFps: Float = 0f,
    val elapsedMs: Long = 0L,
    val failureClass: StreamFailureClass = StreamFailureClass.NONE,
    val retryCount: Int = 0,
    val retryDelayMs: Long = 0L,
    val errorDetail: String? = null
) {
    val isLive: Boolean
        get() = hasFirstFrame && (
            protocol == LiveTransportProtocol.RTSP ||
                protocol == LiveTransportProtocol.RTSP_SW ||
                protocol == LiveTransportProtocol.HLS ||
                protocol == LiveTransportProtocol.MP4
            )
}

data class Camera(
    val id: String,
    val name: String,
    val zone: String,
    val directory: String,
    val ip: String = "",
    val isLiveStream: Boolean = false,
    val mainStreamId: String? = null,
    val subStreamId: String? = null,
    val mobStreamId: String? = null,
    val hasAacAudioOnMain: Boolean = false,
    @DrawableRes val fallbackDrawableRes: Int? = null,
    val online: Boolean = true,
    val ptz: Boolean = false,
    val favourite: Boolean = false,
    val recent: Boolean = false,
    val baseMbps: Float = 3.2f,
    val resolution: String = "1920×1080",
    val fps: Int = 25
) {
    val hasLightweightProfile: Boolean
        get() = mobStreamId != null || subStreamId != null

    /**
     * Resolves UUID and effective profile:
     * - Solo / explicit MAIN: Main -> Sub -> Mobile
     * - Grid lightweight (SUB/MOB): Mobile -> Sub -> Main (when preferMobileFirst=true) or Sub -> Main
     */
    fun resolveStreamProfile(
        requested: StreamQuality,
        isSolo: Boolean = false
    ): Pair<String?, StreamQuality> {
        if (!isLiveStream) return null to requested
        if (isSolo || requested == StreamQuality.MAIN) {
            return when {
                mainStreamId != null -> mainStreamId to StreamQuality.MAIN
                subStreamId != null -> subStreamId to StreamQuality.SUB
                mobStreamId != null -> mobStreamId to StreamQuality.MOB
                else -> null to StreamQuality.MAIN
            }
        }
        return when (requested) {
            StreamQuality.MOB -> when {
                mobStreamId != null -> mobStreamId to StreamQuality.MOB
                subStreamId != null -> subStreamId to StreamQuality.SUB
                mainStreamId != null -> mainStreamId to StreamQuality.MAIN
                else -> null to StreamQuality.MOB
            }
            StreamQuality.SUB -> when {
                mobStreamId != null -> mobStreamId to StreamQuality.MOB
                subStreamId != null -> subStreamId to StreamQuality.SUB
                mainStreamId != null -> mainStreamId to StreamQuality.MAIN
                else -> null to StreamQuality.SUB
            }
            StreamQuality.MAIN -> mainStreamId to StreamQuality.MAIN
        }
    }

    fun resolveStreamUuid(quality: StreamQuality, isSolo: Boolean = false): String? =
        resolveStreamProfile(quality, isSolo).first
}

data class FormationCell(
    val row: Int,
    val col: Int,
    val rowSpan: Int = 1,
    val colSpan: Int = 1
)

data class Formation(
    val id: String,
    val label: String,
    val portraitCols: Int,
    val portraitRows: Int,
    val landscapeCols: Int,
    val landscapeRows: Int,
    val portraitCells: List<FormationCell>,
    val landscapeCells: List<FormationCell>
) {
    val slotCount: Int get() = portraitCells.size
}

data class LiveLayout(
    val id: String,
    val name: String,
    val formationId: String,
    val cameraIds: List<String?>,
    val pinned: Boolean = false,
    val showDetails: Boolean = true,
    val isRealLive: Boolean = false
)

data class TileFx(
    val grid: Boolean = false,
    val bandwidth: Boolean = false,
    val motion: Boolean = false,
    val stream: StreamQuality = StreamQuality.SUB,
    val audioUnmuted: Boolean = false,
    val quickPlayback: Boolean = false,
    val quickPlaybackOffsetSec: Int = -45,
    val quickPlaybackPlaying: Boolean = true
)

data class LiveSlot(
    val index: Int,
    val cameraId: String?,
    val fx: TileFx = TileFx(),
    val pingNonce: Int = 0
)

data class ScheduleStep(
    val layoutId: String,
    val durationSec: Int
)

data class Schedule(
    val id: String,
    val name: String,
    val steps: List<ScheduleStep>
)

data class LiveAiAlert(
    val id: String,
    val cameraId: String,
    val cameraName: String,
    val category: String,
    val title: String,
    val detail: String,
    val confidence: Int,
    val timestamp: String,
    val read: Boolean
)

data class PtzState(
    val pan: Int = 0,
    val tilt: Int = -6,
    val zoom: Float = 1.4f,
    val iris: Int = 62,
    val focus: Int = 54,
    val digitalZoom: Float = 1.0f,
    val velocity: Int = 5,
    val step: Int = 4
)

data class PtzPreset(
    val id: String,
    val name: String,
    val pan: Int,
    val tilt: Int,
    val zoom: Float
)

data class PtzTour(
    val id: String,
    val name: String,
    val presetIds: List<String>,
    val dwellSec: Int
)

// Playback models
data class PlaybackLayoutPreset(
    val index: Int,
    val name: String,
    val cameraCount: Int
)

sealed interface CameraTreeNode {
    val id: String
    val name: String

    data class Directory(
        override val id: String,
        override val name: String,
        val defaultOpen: Boolean = false,
        val children: List<CameraTreeNode> = emptyList()
    ) : CameraTreeNode

    data class CameraLeaf(
        override val id: String,
        override val name: String,
        val path: String,
        val seed: Int
    ) : CameraTreeNode
}

data class PlaybackTile(
    val uid: String,
    val label: String,
    val path: String,
    val seed: Int,
    val layoutIdx: Int? = null,
    val cameraId: String? = null
)

data class PlaybackDate(
    val year: Int,
    val month: Int, // 0..11
    val day: Int    // 1..31
)

data class PlaybackTime(
    val hour: Int,   // 0..23
    val minute: Int  // 0..59
) {
    fun toTotalMinutes(): Int = hour * 60 + minute
}

data class PlaybackRange(
    val date: PlaybackDate,
    val from: PlaybackTime,
    val to: PlaybackTime
)

data class QuickRangePreset(
    val id: String,
    val label: String,
    val from: PlaybackTime,
    val to: PlaybackTime
)

data class PlaybackClock(
    val playing: Boolean = false,
    val rate: Float = 1f,
    val direction: Int = 1, // +1 forward, -1 reverse
    val positionSec: Float = 0f,
    val durationSec: Float = 0f
)

// AI Reports models
enum class AiTimeWindow(val id: String, val label: String, val windowLabel: String, val minutes: Int) {
    ONE_HOUR("1h", "1H", "Last hour", 60),
    TWENTY_FOUR_HOURS("24h", "24H", "Last 24 hours", 1440),
    SEVEN_DAYS("7d", "7D", "Last 7 days", 10080)
}

enum class AiEngineId(
    val id: String,
    val fullName: String,
    val shortName: String,
    val model: String,
    val color: Color,
    val weight: Int
) {
    FACE("face", "Face Recognition", "Face", "FaceMatch 4.2", Color(0xFFFF6F71), 22),
    VEHICLE("vehicle", "Vehicle & Plate", "Vehicle", "ANPR Pro 3.1", Color(0xFFE8A54B), 19),
    OBJECT("object", "Object Detection", "Object", "ObjectSense 5.0", Color(0xFF9AA7FF), 21),
    PPE("ppe", "PPE Compliance", "PPE", "SafeGear 2.3", Color(0xFFC58BFF), 14),
    AREA("area", "Restricted Area", "Restricted Area", "ZoneGuard 3.4", Color(0xFFFF9FC2), 10),
    COUNT("count", "Object Counting", "Counting", "LineCount 2.1", Color(0xFFB8C4CE), 10),
    FIRE("fire", "Fire & Smoke", "Fire", "FlameWatch 2.7", Color(0xFFEE7A45), 4)
}

data class AiReportCamera(
    val id: String,
    val name: String,
    val zone: String,
    val online: Boolean,
    val engines: List<AiEngineId>
)

sealed interface AiEventPayload {
    data class Face(
        val personName: String,
        val initials: String,
        val matchStatus: String,
        val isWatchlist: Boolean,
        val role: String
    ) : AiEventPayload

    data class Vehicle(
        val plateLeft: String,
        val plateLetter: String,
        val plateMid: String,
        val plateRegion: String,
        val vehicleType: String,
        val color: String,
        val direction: String
    ) : AiEventPayload

    data class DetectedObject(
        val label: String,
        val trackId: String,
        val dwellSec: Int,
        val zone: String
    ) : AiEventPayload

    data class Ppe(
        val helmet: Boolean,
        val vest: Boolean,
        val gloves: Boolean,
        val mask: Boolean,
        val missingSummary: String
    ) : AiEventPayload

    data class RestrictedArea(
        val zoneName: String,
        val rule: String,
        val dwellSec: Int
    ) : AiEventPayload

    data class ObjectCount(
        val lineName: String,
        val direction: String,
        val delta: Int,
        val runningTotal: Int,
        val category: String
    ) : AiEventPayload

    data class FireSmoke(
        val hazardType: String,
        val areaPct: Float,
        val spreadRate: String
    ) : AiEventPayload
}

data class AiReportEvent(
    val id: String,
    val engineId: AiEngineId,
    val cameraId: String,
    val cameraName: String,
    val zone: String,
    val timestampMs: Long,
    val isAlert: Boolean,
    val confidence: Int,
    val payload: AiEventPayload,
    val isLiveArrival: Boolean = false
)
