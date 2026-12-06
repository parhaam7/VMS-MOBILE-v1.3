package com.example.data

import com.example.R

object ZagrosGateway {
    const val HOST = "zagros.prod.didenegar.local"
    const val HTTPS_BASE = "https://zagros.prod.didenegar.local"
    const val RTSP_BASE = "rtsp://zagros.prod.didenegar.local:8554"

    /**
     * Tier 1 (Primary): Native RTSP over TCP with H.264 video-only query parameter.
     * Strips incompatible L16/8000 PCM and PCMA/16000 audio tracks that crash ExoPlayer.
     * Only requests AAC audio when explicitly unmuted on an AAC-capable camera.
     */
    fun rtspUrl(streamUuid: String, includeAacAudio: Boolean = false): String {
        val query = if (includeAacAudio) "video=h264&audio=aac" else "video=h264"
        return "$RTSP_BASE/$streamUuid?$query"
    }

    /**
     * Tier 2 (Fallback 1): fMP4 HLS over HTTPS.
     * &mp4=h264 is mandatory — bare MPEG-TS HLS times out on Zagros go2rtc.
     */
    fun hlsFmp4Url(streamUuid: String): String =
        "$HTTPS_BASE/api/stream.m3u8?src=$streamUuid&mp4=h264"

    /**
     * Tier 3 (Fallback 2): Progressive HTTP fMP4.
     */
    fun httpFmp4Url(streamUuid: String): String =
        "$HTTPS_BASE/api/stream.mp4?src=$streamUuid"

    /**
     * Tier 4 (Poster / Fallback): Live JPEG snapshot frame.
     */
    fun snapshotUrl(streamUuid: String): String =
        "$HTTPS_BASE/api/frame.jpeg?src=$streamUuid"

    const val STREAMS_STATUS_URL = "$HTTPS_BASE/api/streams"
}

object ZagrosCameraRegistry {

    private fun uniformCells(rows: Int, cols: Int): List<FormationCell> = buildList {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                add(FormationCell(row = r, col = c))
            }
        }
    }

    val FORMATIONS: List<Formation> = listOf(
        Formation(
            id = "1x1", label = "1×1",
            portraitCols = 1, portraitRows = 1,
            landscapeCols = 1, landscapeRows = 1,
            portraitCells = uniformCells(1, 1),
            landscapeCells = uniformCells(1, 1)
        ),
        Formation(
            id = "1x2", label = "1×2",
            portraitCols = 1, portraitRows = 2,
            landscapeCols = 2, landscapeRows = 1,
            portraitCells = uniformCells(2, 1),
            landscapeCells = uniformCells(1, 2)
        ),
        Formation(
            id = "2x2", label = "2×2",
            portraitCols = 2, portraitRows = 2,
            landscapeCols = 2, landscapeRows = 2,
            portraitCells = uniformCells(2, 2),
            landscapeCells = uniformCells(2, 2)
        ),
        Formation(
            id = "p12", label = "1+2",
            portraitCols = 2, portraitRows = 2,
            landscapeCols = 3, landscapeRows = 2,
            portraitCells = listOf(
                FormationCell(0, 0, rowSpan = 1, colSpan = 2),
                FormationCell(1, 0),
                FormationCell(1, 1)
            ),
            landscapeCells = listOf(
                FormationCell(0, 0, rowSpan = 2, colSpan = 2),
                FormationCell(0, 2),
                FormationCell(1, 2)
            )
        ),
        Formation(
            id = "p13", label = "1+3",
            portraitCols = 3, portraitRows = 3,
            landscapeCols = 3, landscapeRows = 3,
            portraitCells = listOf(
                FormationCell(0, 0, rowSpan = 2, colSpan = 3),
                FormationCell(2, 0),
                FormationCell(2, 1),
                FormationCell(2, 2)
            ),
            landscapeCells = listOf(
                FormationCell(0, 0, rowSpan = 3, colSpan = 2),
                FormationCell(0, 2),
                FormationCell(1, 2),
                FormationCell(2, 2)
            )
        ),
        Formation(
            id = "2x3", label = "2×3",
            portraitCols = 2, portraitRows = 3,
            landscapeCols = 3, landscapeRows = 2,
            portraitCells = uniformCells(3, 2),
            landscapeCells = uniformCells(2, 3)
        ),
        Formation(
            id = "p15", label = "1+5",
            portraitCols = 3, portraitRows = 3,
            landscapeCols = 3, landscapeRows = 3,
            portraitCells = listOf(
                FormationCell(0, 0, rowSpan = 2, colSpan = 2),
                FormationCell(0, 2),
                FormationCell(1, 2),
                FormationCell(2, 0),
                FormationCell(2, 1),
                FormationCell(2, 2)
            ),
            landscapeCells = listOf(
                FormationCell(0, 0, rowSpan = 2, colSpan = 2),
                FormationCell(0, 2),
                FormationCell(1, 2),
                FormationCell(2, 0),
                FormationCell(2, 1),
                FormationCell(2, 2)
            )
        ),
        Formation(
            id = "3x3", label = "3×3",
            portraitCols = 3, portraitRows = 3,
            landscapeCols = 3, landscapeRows = 3,
            portraitCells = uniformCells(3, 3),
            landscapeCells = uniformCells(3, 3)
        ),
        Formation(
            id = "4x4", label = "4×4",
            portraitCols = 4, portraitRows = 4,
            landscapeCols = 4, landscapeRows = 4,
            portraitCells = uniformCells(4, 4),
            landscapeCells = uniformCells(4, 4)
        )
    )

    fun formationById(id: String): Formation =
        FORMATIONS.find { it.id == id } ?: FORMATIONS.first { it.id == "2x3" }

    /**
     * All 21 cameras:
     * - 6 Online Zagros Live Cameras (pinned in "Dide Negar Main")
     * - 6 Additional Zagros Directory Cameras (full 25 UUIDs per M-DIS)
     * - 9 Enterprise Facility Cameras (c1..c9 with bundled JPEG posters)
     */
    val CAMERAS: List<Camera> = listOf(
        // === 6 Active Zagros Live Cameras ("Dide Negar Main") ===
        Camera(
            id = "dn-94",
            name = "Open Space North",
            zone = "Dide Negar Main · 192.168.2.94",
            directory = "Dide Negar Main",
            ip = "192.168.2.94",
            isLiveStream = true,
            mainStreamId = "066b2652-b4a7-11ef-bf0b-50ebf6ba5f1d",
            subStreamId = "098a02ce-c2ab-11ef-b3ba-50ebf6ba5f1d",
            fallbackDrawableRes = R.drawable.cam_c2,
            online = true,
            ptz = false,
            favourite = true,
            recent = true,
            baseMbps = 3.4f,
            resolution = "1920×1080",
            fps = 25
        ),
        Camera(
            id = "dn-95",
            name = "Dev-Hall 2",
            zone = "Dide Negar Main · 192.168.2.95",
            directory = "Dide Negar Main",
            ip = "192.168.2.95",
            isLiveStream = true,
            mainStreamId = "24f2ba38-b49b-11ef-a3e2-50ebf6ba5f1d",
            subStreamId = "45d7c03a-e2f5-11ef-88af-50ebf6ba5f1d",
            hasAacAudioOnMain = true,
            fallbackDrawableRes = R.drawable.cam_c4,
            online = true,
            ptz = false,
            favourite = true,
            recent = true,
            baseMbps = 3.7f,
            resolution = "1920×1080",
            fps = 25
        ),
        Camera(
            id = "dn-98",
            name = "Main Workspace",
            zone = "Dide Negar Main · 192.168.2.98",
            directory = "Dide Negar Main",
            ip = "192.168.2.98",
            isLiveStream = true,
            mainStreamId = "c45e0f06-b481-11ef-9c10-50ebf6ba5f1d",
            subStreamId = "40cc75c4-b49a-11ef-b6e7-50ebf6ba5f1d",
            fallbackDrawableRes = R.drawable.cam_c2,
            online = true,
            ptz = false,
            favourite = true,
            recent = true,
            baseMbps = 4.5f,
            resolution = "2688×1520",
            fps = 20
        ),
        Camera(
            id = "dn-96",
            name = "Modiriat Corridor",
            zone = "Dide Negar Main · 192.168.2.96",
            directory = "Dide Negar Main",
            ip = "192.168.2.96",
            isLiveStream = true,
            mainStreamId = "d55982be-b499-11ef-a3a3-50ebf6ba5f1d",
            subStreamId = "549ecb18-b604-11ef-8f83-50ebf6ba5f1d",
            fallbackDrawableRes = R.drawable.cam_c3,
            online = true,
            ptz = false,
            favourite = true,
            recent = true,
            baseMbps = 2.9f,
            resolution = "1920×1080",
            fps = 25
        ),
        Camera(
            id = "dn-88",
            name = "Building Stairwell",
            zone = "Dide Negar Main · 192.168.2.88",
            directory = "Dide Negar Main",
            ip = "192.168.2.88",
            isLiveStream = true,
            mainStreamId = "0e75e4b0-58e1-11f1-abf4-02420a000376",
            subStreamId = null,
            fallbackDrawableRes = R.drawable.cam_c3,
            online = true,
            ptz = false,
            favourite = true,
            recent = true,
            baseMbps = 3.2f,
            resolution = "1920×1080",
            fps = 30
        ),
        Camera(
            id = "dn-60",
            name = "Exterior · Camera 01",
            zone = "Dide Negar Main · 192.168.2.60",
            directory = "Dide Negar Main",
            ip = "192.168.2.60",
            isLiveStream = true,
            mainStreamId = "087816c6-9597-11f1-9231-02420a000210",
            subStreamId = "5270bd20-98a1-11f1-8c5a-02420a000216",
            fallbackDrawableRes = R.drawable.cam_c5,
            online = true,
            ptz = false,
            favourite = true,
            recent = true,
            baseMbps = 5.4f,
            resolution = "3840×2160",
            fps = 25
        ),

        // === 6 Additional Zagros Directory Cameras ===
        Camera(
            id = "dn-93",
            name = "Zagros Cam 93",
            zone = "Dide Negar Main · 192.168.2.93",
            directory = "Dide Negar Main",
            ip = "192.168.2.93",
            isLiveStream = true,
            mainStreamId = "004144f6-d2c2-11f1-956e-02420a00020b",
            subStreamId = "00416be8-d2c2-11f1-956e-02420a00020b",
            fallbackDrawableRes = R.drawable.cam_c2,
            online = true,
            ptz = false,
            favourite = false,
            recent = false,
            baseMbps = 3.1f,
            resolution = "1920×1080",
            fps = 25
        ),
        Camera(
            id = "dn-97",
            name = "Zagros Cam 97",
            zone = "Dide Negar Main · 192.168.2.97",
            directory = "Dide Negar Main",
            ip = "192.168.2.97",
            isLiveStream = true,
            mainStreamId = "2d698394-b483-11ef-9d21-50ebf6ba5f1d",
            subStreamId = "4d0ec4b2-e2d6-11ef-b009-50ebf6ba5f1d",
            mobStreamId = "4d0edd44-e2d6-11ef-b009-50ebf6ba5f1d",
            fallbackDrawableRes = R.drawable.cam_c4,
            online = false,
            ptz = false,
            favourite = false,
            recent = false,
            baseMbps = 0f,
            resolution = "1920×1080",
            fps = 0
        ),
        Camera(
            id = "dn-71",
            name = "Zagros Cam 71",
            zone = "Dide Negar Main · 192.168.2.71",
            directory = "Dide Negar Main",
            ip = "192.168.2.71",
            isLiveStream = true,
            mainStreamId = "04b75020-931b-11f1-976b-02420a000208",
            subStreamId = "04b76268-931b-11f1-976b-02420a000208",
            mobStreamId = "04b7701e-931b-11f1-976b-02420a000208",
            fallbackDrawableRes = R.drawable.cam_c1,
            online = false,
            ptz = false,
            favourite = false,
            recent = false,
            baseMbps = 0f,
            resolution = "1920×1080",
            fps = 0
        ),
        Camera(
            id = "dn-87",
            name = "Zagros Cam 87",
            zone = "Dide Negar Main · 192.168.2.87",
            directory = "Dide Negar Main",
            ip = "192.168.2.87",
            isLiveStream = true,
            mainStreamId = "b85da30c-5f42-11f1-9ac4-02420a000304",
            subStreamId = "b85db4be-5f42-11f1-9ac4-02420a000304",
            fallbackDrawableRes = R.drawable.cam_c3,
            online = false,
            ptz = false,
            favourite = false,
            recent = false,
            baseMbps = 0f,
            resolution = "1920×1080",
            fps = 0
        ),
        Camera(
            id = "dn-84",
            name = "Zagros Cam 84",
            zone = "Dide Negar Main · 192.168.2.84",
            directory = "Dide Negar Main",
            ip = "192.168.2.84",
            isLiveStream = true,
            mainStreamId = "f900aa50-5f40-11f1-85e2-02420a000304",
            subStreamId = "f90121c4-5f40-11f1-85e2-02420a000304",
            fallbackDrawableRes = R.drawable.cam_c4,
            online = false,
            ptz = false,
            favourite = false,
            recent = false,
            baseMbps = 0f,
            resolution = "1920×1080",
            fps = 0
        ),
        Camera(
            id = "dn-82",
            name = "Zagros Cam 82",
            zone = "Dide Negar Main · 192.168.2.82",
            directory = "Dide Negar Main",
            ip = "192.168.2.82",
            isLiveStream = true,
            mainStreamId = "f9011260-5f40-11f1-962e-02420a000304",
            subStreamId = "f9012138-5f40-11f1-962e-02420a000304",
            fallbackDrawableRes = R.drawable.cam_c5,
            online = false,
            ptz = false,
            favourite = false,
            recent = false,
            baseMbps = 0f,
            resolution = "1920×1080",
            fps = 0
        ),

        // === 9 Enterprise Facility Cameras ===
        Camera(
            id = "c1",
            name = "Parking entrance",
            zone = "Perimeter · Gate A",
            directory = "Dide Negar Main",
            fallbackDrawableRes = R.drawable.cam_c1,
            online = true,
            ptz = true,
            favourite = true,
            recent = true,
            baseMbps = 4.8f,
            resolution = "2560×1440",
            fps = 25
        ),
        Camera(
            id = "c2",
            name = "Open space north",
            zone = "Headquarters · Floor 2",
            directory = "Dide Negar Main",
            fallbackDrawableRes = R.drawable.cam_c2,
            online = true,
            ptz = false,
            favourite = true,
            recent = true,
            baseMbps = 3.4f,
            resolution = "1920×1080",
            fps = 25
        ),
        Camera(
            id = "c3",
            name = "Corridor",
            zone = "Headquarters · East Wing",
            directory = "Dide Negar Main",
            fallbackDrawableRes = R.drawable.cam_c3,
            online = true,
            ptz = false,
            favourite = true,
            recent = true,
            baseMbps = 2.9f,
            resolution = "1920×1080",
            fps = 20
        ),
        Camera(
            id = "c4",
            name = "Open space south",
            zone = "Headquarters · Floor 2",
            directory = "Dide Negar Main",
            fallbackDrawableRes = R.drawable.cam_c4,
            online = true,
            ptz = true,
            favourite = true,
            recent = true,
            baseMbps = 3.7f,
            resolution = "2560×1440",
            fps = 25
        ),
        Camera(
            id = "c5",
            name = "Street camera",
            zone = "Perimeter · Boulevard",
            directory = "Campus Perimeter",
            fallbackDrawableRes = R.drawable.cam_c5,
            online = true,
            ptz = true,
            favourite = true,
            recent = true,
            baseMbps = 5.2f,
            resolution = "3840×2160",
            fps = 30
        ),
        Camera(
            id = "c6",
            name = "Reception Desk",
            zone = "Headquarters · Lobby",
            directory = "Headquarters",
            fallbackDrawableRes = R.drawable.cam_c2,
            online = true,
            ptz = false,
            favourite = false,
            recent = true,
            baseMbps = 3.1f,
            resolution = "1920×1080",
            fps = 25
        ),
        Camera(
            id = "c7",
            name = "Loading Bay 1",
            zone = "Warehouse North · Docks",
            directory = "Warehouse North",
            fallbackDrawableRes = R.drawable.cam_c1,
            online = true,
            ptz = true,
            favourite = false,
            recent = false,
            baseMbps = 4.1f,
            resolution = "2560×1440",
            fps = 25
        ),
        Camera(
            id = "c8",
            name = "Server Room Aisle A",
            zone = "Headquarters · Data Core",
            directory = "Headquarters",
            fallbackDrawableRes = R.drawable.cam_c3,
            online = true,
            ptz = false,
            favourite = false,
            recent = false,
            baseMbps = 2.4f,
            resolution = "1920×1080",
            fps = 15
        ),
        Camera(
            id = "c9",
            name = "East Guardhouse",
            zone = "Campus Perimeter · Gate B",
            directory = "Campus Perimeter",
            fallbackDrawableRes = R.drawable.cam_c5,
            online = false,
            ptz = true,
            favourite = false,
            recent = false,
            baseMbps = 0f,
            resolution = "1920×1080",
            fps = 0
        )
    )

    val INITIAL_LIVE_LAYOUTS: List<LiveLayout> = listOf(
        LiveLayout(
            id = "l-didenegar-main",
            name = "Dide Negar Main",
            formationId = "2x3",
            cameraIds = listOf("dn-94", "dn-95", "dn-98", "dn-96", "dn-88", "dn-60"),
            pinned = true,
            showDetails = true,
            isRealLive = true
        ),
        LiveLayout(
            id = "l1",
            name = "Layout main didenegar",
            formationId = "2x2",
            cameraIds = listOf("c1", "c2", "c3", "c4"),
            pinned = true,
            showDetails = true
        ),
        LiveLayout(
            id = "l2",
            name = "Perimeter & Gate",
            formationId = "1x2",
            cameraIds = listOf("c1", "c5"),
            pinned = true,
            showDetails = true
        ),
        LiveLayout(
            id = "l3",
            name = "Lobby Focus 1+2",
            formationId = "p12",
            cameraIds = listOf("c1", "c2", "c3"),
            pinned = false,
            showDetails = true
        ),
        LiveLayout(
            id = "l4",
            name = "Operations Floor 2×3",
            formationId = "2x3",
            cameraIds = listOf("c1", "c2", "c3", "c4", "c5", "c6"),
            pinned = false,
            showDetails = true
        ),
        LiveLayout(
            id = "l5",
            name = "Command Wall 1+5",
            formationId = "p15",
            cameraIds = listOf("c1", "c2", "c3", "c4", "c5", "c7"),
            pinned = false,
            showDetails = true
        )
    )

    val INITIAL_SCHEDULES: List<Schedule> = listOf(
        Schedule(
            id = "sch-1",
            name = "Lobby & Perimeter Patrol",
            steps = listOf(
                ScheduleStep("l1", 12),
                ScheduleStep("l2", 10),
                ScheduleStep("l3", 10)
            )
        ),
        Schedule(
            id = "sch-2",
            name = "Night Operations Sweep",
            steps = listOf(
                ScheduleStep("l5", 15),
                ScheduleStep("l4", 12)
            )
        )
    )

    val INITIAL_LIVE_ALERTS: List<LiveAiAlert> = listOf(
        LiveAiAlert("ai-1", "c1", "Parking entrance", "vehicle", "License Plate Match", "Plate 44-B-819 entered Gate A lane 1", 97, "09:04:18", false),
        LiveAiAlert("ai-2", "c2", "Open space north", "face", "Authorized Staff Detected", "Face profile matched · Engineering zone", 94, "09:03:52", false),
        LiveAiAlert("ai-3", "c7", "Loading Bay 1", "ppe", "High-Vis Vest Missing", "Unvested operator near dock bay apron", 89, "09:02:41", false),
        LiveAiAlert("ai-4", "c5", "Street camera", "vehicle", "Stopped Vehicle Alert", "Curbside vehicle stationary > 90s", 93, "09:01:15", true),
        LiveAiAlert("ai-5", "c3", "Corridor", "other", "Line Crossing · East Wing", "Motion trajectory crossed restricted door line", 91, "08:59:08", true),
        LiveAiAlert("ai-6", "c8", "Server Room Aisle A", "fire", "Thermal Rise Check", "Rack intake +3.2°C spike cleared automatically", 84, "08:54:20", true)
    )

    val INITIAL_PTZ_PRESETS: List<PtzPreset> = listOf(
        PtzPreset("pr-1", "Gate Barrier Center", 0, -5, 1.4f),
        PtzPreset("pr-2", "License Plate Close-up", -18, -14, 3.6f),
        PtzPreset("pr-3", "Pedestrian Walkway", 32, -8, 2.0f),
        PtzPreset("pr-4", "Wide Perimeter Sweep", 0, 4, 1.0f)
    )

    val INITIAL_PTZ_TOURS: List<PtzTour> = listOf(
        PtzTour("tr-1", "Entrance Gate Patrol", listOf("pr-1", "pr-2", "pr-3"), 5),
        PtzTour("tr-2", "Full Perimeter Scan", listOf("pr-4", "pr-1", "pr-3"), 6)
    )
}
