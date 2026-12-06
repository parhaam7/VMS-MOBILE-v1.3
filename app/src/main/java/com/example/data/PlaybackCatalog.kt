package com.example.data

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object PlaybackCatalog {

    private val RAW_LAYOUT_NAMES = listOf(
        "Layoutmain-didenegar",
        "moderator dide negar",
        "negin pardazesh yas",
        "Layout number one",
        "layout duplicate",
        "layout duplicate",
        "layout duplicate",
        "layout duplicate",
        "layout duplicate",
        "layout one and main",
        "layout one and main",
        "layout one and main",
        "layout one and main",
        "layout one and main"
    )

    private val LAYOUT_COUNTS = listOf(4, 3, 2, 4, 4, 4, 4, 4, 4, 5, 5, 5, 5, 5)

    val LAYOUT_PRESETS: List<PlaybackLayoutPreset> = RAW_LAYOUT_NAMES.mapIndexed { idx, name ->
        PlaybackLayoutPreset(
            index = idx,
            name = name,
            cameraCount = LAYOUT_COUNTS.getOrElse(idx) { 4 }
        )
    }

    val SPEED_STEPS: List<Float> = listOf(0.25f, 0.5f, 1f, 2f, 4f, 8f)

    val DEFAULT_PLAYBACK_DATE = PlaybackDate(year = 2026, month = 7, day = 19) // Aug 19, 2026
    val REFERENCE_TODAY = PlaybackDate(year = 2026, month = 9, day = 11)       // Oct 11, 2026
    val DEFAULT_FROM = PlaybackTime(8, 12)
    val DEFAULT_TO = PlaybackTime(8, 45)

    val QUICK_RANGE_PRESETS: List<QuickRangePreset> = listOf(
        QuickRangePreset("morning", "Morning", PlaybackTime(6, 0), PlaybackTime(12, 0)),
        QuickRangePreset("afternoon", "Afternoon", PlaybackTime(12, 0), PlaybackTime(18, 0)),
        QuickRangePreset("evening", "Evening", PlaybackTime(18, 0), PlaybackTime(23, 59)),
        QuickRangePreset("full", "Full day", PlaybackTime(0, 0), PlaybackTime(23, 59)),
        QuickRangePreset("last30", "Last 30 min", PlaybackTime(8, 15), PlaybackTime(8, 45))
    )

    private var nextDirId = 0
    private var nextCamId = 0

    private fun cam(name: String, path: String): CameraTreeNode.CameraLeaf {
        val id = ++nextCamId
        return CameraTreeNode.CameraLeaf(
            id = "cam-$id",
            name = name,
            path = path,
            seed = id * 17 + name.length * 7
        )
    }

    private fun dir(
        name: String,
        children: List<CameraTreeNode> = emptyList(),
        defaultOpen: Boolean = false,
        customId: String? = null
    ): CameraTreeNode.Directory {
        val id = customId ?: "dir-${++nextDirId}"
        return CameraTreeNode.Directory(id = id, name = name, defaultOpen = defaultOpen, children = children)
    }

    private val ENTERPRISE_DIRS: List<CameraTreeNode> = listOf(
        dir("Headquarters", listOf(
            dir("Reception", listOf(
                cam("Reception Desk", "Headquarters / Reception"),
                cam("Main Entrance Door", "Headquarters / Reception"),
                cam("Visitor Waiting Area", "Headquarters / Reception")
            )),
            dir("Executive Floor", listOf(
                cam("CEO Corridor", "Headquarters / Executive Floor"),
                cam("Boardroom North", "Headquarters / Executive Floor"),
                cam("Boardroom South", "Headquarters / Executive Floor")
            )),
            dir("Server Room", listOf(
                cam("Rack Aisle A", "Headquarters / Server Room"),
                cam("Rack Aisle B", "Headquarters / Server Room"),
                cam("UPS Cabinet", "Headquarters / Server Room")
            ))
        )),
        dir("Warehouse North", listOf(
            dir("Loading Docks", listOf(
                cam("Dock Bay 1", "Warehouse North / Loading Docks"),
                cam("Dock Bay 2", "Warehouse North / Loading Docks"),
                cam("Dock Bay 3", "Warehouse North / Loading Docks")
            )),
            dir("Cold Storage", listOf(
                cam("Freezer Entrance", "Warehouse North / Cold Storage"),
                cam("Chiller Corridor", "Warehouse North / Cold Storage")
            )),
            dir("Packing Hall", listOf(
                cam("Packing Line East", "Warehouse North / Packing Hall"),
                cam("Packing Line West", "Warehouse North / Packing Hall"),
                cam("Pallet Wrapping Station", "Warehouse North / Packing Hall")
            ))
        )),
        dir("Parking Complex", listOf(
            dir("Level B1", listOf(
                cam("B1 Ramp Entry", "Parking Complex / Level B1"),
                cam("B1 Pay Station", "Parking Complex / Level B1"),
                cam("B1 Stair Core", "Parking Complex / Level B1")
            )),
            dir("Level B2", listOf(
                cam("B2 Ramp Exit", "Parking Complex / Level B2"),
                cam("B2 EV Charging Bay", "Parking Complex / Level B2")
            )),
            dir("Barrier Gates", listOf(
                cam("Gate In", "Parking Complex / Barrier Gates"),
                cam("Gate Out", "Parking Complex / Barrier Gates")
            ))
        )),
        dir("Retail Branch Valiasr", listOf(
            dir("Sales Floor", listOf(
                cam("Aisle 1 Electronics", "Retail Branch Valiasr / Sales Floor"),
                cam("Aisle 2 Home Goods", "Retail Branch Valiasr / Sales Floor"),
                cam("Checkout Lane 1", "Retail Branch Valiasr / Sales Floor"),
                cam("Checkout Lane 2", "Retail Branch Valiasr / Sales Floor")
            )),
            dir("Back Office", listOf(
                cam("Stockroom Door", "Retail Branch Valiasr / Back Office"),
                cam("Cash Office", "Retail Branch Valiasr / Back Office")
            )),
            dir("Storefront", listOf(
                cam("Window Display", "Retail Branch Valiasr / Storefront"),
                cam("Street Frontage", "Retail Branch Valiasr / Storefront")
            ))
        )),
        dir("Production Plant", listOf(
            dir("Assembly Hall A", listOf(
                cam("Robot Cell 1", "Production Plant / Assembly Hall A"),
                cam("Robot Cell 2", "Production Plant / Assembly Hall A"),
                cam("Quality Gate", "Production Plant / Assembly Hall A")
            )),
            dir("Assembly Hall B", listOf(
                cam("Welding Bay", "Production Plant / Assembly Hall B"),
                cam("Paint Booth Entrance", "Production Plant / Assembly Hall B")
            )),
            dir("Utility Yard", listOf(
                cam("Boiler House", "Production Plant / Utility Yard"),
                cam("Chemical Storage", "Production Plant / Utility Yard")
            ))
        )),
        dir("Campus Perimeter", listOf(
            dir("North Fence", listOf(
                cam("Fence Segment N1", "Campus Perimeter / North Fence"),
                cam("Fence Segment N2", "Campus Perimeter / North Fence")
            )),
            dir("East Gate", listOf(
                cam("East Guardhouse", "Campus Perimeter / East Gate"),
                cam("East Barrier", "Campus Perimeter / East Gate")
            )),
            dir("Rooftop", listOf(
                cam("Rooftop PTZ West", "Campus Perimeter / Rooftop"),
                cam("Rooftop PTZ East", "Campus Perimeter / Rooftop")
            ))
        )),
        dir("Research Lab", listOf(
            dir("Clean Room", listOf(
                cam("Clean Room Airlock", "Research Lab / Clean Room"),
                cam("Clean Room Bench", "Research Lab / Clean Room")
            )),
            dir("Cafeteria", listOf(
                cam("Cafeteria Hall", "Research Lab / Cafeteria"),
                cam("Kitchen Pass", "Research Lab / Cafeteria")
            ))
        ))
    )

    val CAMERA_TREE: List<CameraTreeNode> = listOf(
        dir(
            name = "Directory",
            defaultOpen = true,
            customId = "root",
            children = listOf(
                dir("Dide Negar 1", listOf(
                    cam("Camera nusdjfj", "Directory / Dide Negar 1"),
                    cam("Camera nusdjfj", "Directory / Dide Negar 1")
                )),
                dir("Dide negar main", listOf(
                    cam("Camera nusdjfj", "Directory / Dide negar main")
                )),
                dir("Main directory", emptyList(), defaultOpen = true),
                dir("Main directory", emptyList(), defaultOpen = true),
                dir("Main directory", listOf(
                    dir("Meeting room", listOf(
                        cam("Camera nusdjfj", "Main directory / Meeting room"),
                        cam("Camera nusdjfj", "Main directory / Meeting room")
                    )),
                    dir("Metting room 2", listOf(
                        cam("Camera nusdjfj", "Main directory / Metting room 2"),
                        cam("Camera nusdjfj", "Main directory / Metting room 2"),
                        dir("Meeting room", listOf(
                            cam("Camera nusdjfj", "Metting room 2 / Meeting room"),
                            cam("Camera nusdjfj", "Metting room 2 / Meeting room")
                        ), defaultOpen = true),
                        dir("Metting room 2", listOf(
                            dir("Meeting room", listOf(
                                cam("Camera nusdjfj", "Metting room 2 / Meeting room"),
                                cam("Camera nusdjfj", "Metting room 2 / Meeting room")
                            )),
                            cam("Camera nusdjfj", "Main directory / Metting room 2"),
                            cam("Camera nusdjfj", "Main directory / Metting room 2")
                        ), defaultOpen = true)
                    ), defaultOpen = true)
                ), defaultOpen = true)
            ) + ENTERPRISE_DIRS
        )
    )

    fun countCameras(node: CameraTreeNode): Int = when (node) {
        is CameraTreeNode.CameraLeaf -> 1
        is CameraTreeNode.Directory -> node.children.sumOf { countCameras(it) }
    }

    val TOTAL_TREE_CAMERAS: Int = CAMERA_TREE.sumOf { countCameras(it) }

    fun defaultExpandedDirIds(): Set<String> = buildSet {
        fun walk(nodes: List<CameraTreeNode>) {
            for (n in nodes) {
                if (n is CameraTreeNode.Directory) {
                    if (n.defaultOpen) add(n.id)
                    walk(n.children)
                }
            }
        }
        walk(CAMERA_TREE)
    }

    fun formatDateShort(date: PlaybackDate): String {
        val months = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val m = months.getOrElse(date.month) { "Aug" }
        return String.format(Locale.US, "%s %02d, %d", m, date.day, date.year)
    }

    fun formatTime(time: PlaybackTime): String =
        String.format(Locale.US, "%02d:%02d", time.hour, time.minute)

    fun formatClockTimestamp(range: PlaybackRange, offsetSec: Float): String {
        val totalSec = range.from.hour * 3600 + range.from.minute * 60 + max(0, floor(offsetSec).toInt())
        val h = (totalSec / 3600) % 24
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return String.format(
            Locale.US,
            "%04d-%02d-%02d %02d:%02d:%02d",
            range.date.year,
            range.date.month + 1,
            range.date.day,
            h, m, s
        )
    }

    fun formatHms(from: PlaybackTime, offsetSec: Float): String {
        val totalSec = from.hour * 3600 + from.minute * 60 + max(0, floor(offsetSec).toInt())
        val h = (totalSec / 3600) % 24
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    fun formatDurationLabel(from: PlaybackTime, to: PlaybackTime): String {
        val mins = max(0, to.toTotalMinutes() - from.toTotalMinutes())
        val h = mins / 60
        val m = mins % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun calendarCells(year: Int, month: Int): List<PlaybackDate?> {
        val cal = Calendar.getInstance()
        cal.set(year, month, 1)
        val firstWeekday = cal.get(Calendar.DAY_OF_WEEK) - 1 // Sunday = 0
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return buildList {
            repeat(firstWeekday) { add(null) }
            for (d in 1..daysInMonth) add(PlaybackDate(year, month, d))
        }
    }

    // Deterministic seeded noise and smooth motion curve (exact parity with vms-mobile.html)
    private fun seededNoise(seed: Int, i: Int): Float {
        val x = sin(seed * 12.9898 + i * 78.233) * 43758.5453
        return (x - floor(x)).toFloat()
    }

    fun motionValueAt(seed: Int, tSec: Float): Float {
        val safeT = max(0f, tSec)
        val p1 = seededNoise(seed, 1) * 6.283185f
        val p2 = seededNoise(seed, 2) * 6.283185f
        val p3 = seededNoise(seed, 3) * 6.283185f
        val i = floor(safeT).toInt()
        val f = safeT - i
        val smooth = f * f * (3f - 2f * f)
        val noise = (seededNoise(seed, 100 + i) * (1f - smooth) + seededNoise(seed, 101 + i) * smooth - 0.5f) * 16f
        val v = 46f +
            20f * sin(6.283185f * safeT / (38f + seededNoise(seed, 4) * 20f) + p1) +
            9f * sin(6.283185f * safeT / (14f + seededNoise(seed, 5) * 8f) + p2) +
            3f * sin(6.283185f * safeT / 6f + p3) +
            noise
        return v.coerceIn(6f, 94f)
    }

    /**
     * Generates smooth motion points in normalized [0..1] X and [0..1] Y (0 = top, 1 = bottom)
     * across the trailing 60-second sliding window from t = 0.
     */
    fun buildMotionPoints(seed: Int, posSec: Float): Pair<List<Offset>, Float> {
        val pos = max(0f, posSec)
        val x0 = max(0f, pos - 60f)
        val toX = { t: Float -> ((t - x0) / 60f).coerceIn(0f, 1f) }
        val toY = { v: Float -> (1f - v / 100f).coerceIn(0.08f, 0.94f) }
        val pts = mutableListOf<Offset>()
        pts.add(Offset(toX(x0), toY(motionValueAt(seed, x0))))
        var t = ceil(x0 + 0.001f).toInt().toFloat()
        while (t < pos) {
            pts.add(Offset(toX(t), toY(motionValueAt(seed, t))))
            t += 1f
        }
        val currentVal = motionValueAt(seed, pos)
        pts.add(Offset(toX(pos), toY(currentVal)))
        return pts to currentVal
    }

    /**
     * Procedural hardware-accelerated Compose Canvas surveillance renderer matching
     * drawSurveillanceFrame from vms-mobile.html (perspective road grid, moving vehicles,
     * headlights, grain shimmer, and CRT scanlines).
     */
    fun DrawScope.drawSurveillanceFrame(seed: Int, tSec: Float) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return

        val hue = (205 + (seed * 37) % 52).toFloat()
        val topColor = Color.hsl(hue, 0.24f, 0.14f)
        val midColor = Color.hsl(hue, 0.22f, 0.09f)
        val botColor = Color.hsl(hue, 0.26f, 0.05f)

        drawRect(
            brush = Brush.verticalGradient(listOf(topColor, midColor, botColor)),
            size = size
        )

        // Perspective horizon & sweeping lane lines
        val horizonY = h * 0.36f
        val speedFactor = 1f + (seed % 3) * 0.28f
        for (i in -6..6) {
            val raw = ((i * 78f + tSec * 30f * speedFactor) % 640f + 640f) % 640f - 320f
            val xTop = w * 0.5f + raw * 0.22f
            val xBot = w * 0.5f + raw * (w / 340f)
            drawLine(
                color = Color.White.copy(alpha = 0.07f),
                start = Offset(xTop, horizonY),
                end = Offset(xBot, h),
                strokeWidth = 1.2f
            )
        }
        drawLine(
            color = Color.White.copy(alpha = 0.08f),
            start = Offset(0f, horizonY),
            end = Offset(w, horizonY),
            strokeWidth = 1f
        )

        // Moving silhouettes / vehicles with warm headlight cones
        for (k in 0..1) {
            val span = w + 170f
            val rawX = (tSec * (20f + ((seed + k) % 4) * 10f) + k * w * 0.54f + seed * 53f) % span
            val x = (if (rawX < 0f) rawX + span else rawX) - 85f
            val y = h * (0.28f + k * 0.30f)
            val boxW = max(34f, w * 0.16f)
            val boxH = max(16f, h * 0.17f)

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x55A7C2E8), Color(0x28344B6E)),
                    startY = y,
                    endY = y + boxH
                ),
                topLeft = Offset(x, y),
                size = Size(boxW, boxH)
            )
            // Headlight beam glow
            drawCircle(
                color = Color(0x66FFE4B5),
                radius = boxH * 0.22f,
                center = Offset(x + boxW - 3f, y + boxH * 0.55f)
            )
            // Tail light glow
            drawCircle(
                color = Color(0x77EF3A47),
                radius = boxH * 0.16f,
                center = Offset(x + 3f, y + boxH * 0.55f)
            )
        }

        // Subtle animated sensor grain
        val bucket = floor(tSec * 4f).toInt()
        for (i in 0 until 36) {
            val px = ((seed * 97 + i * 193 + bucket * 41) % w.toInt().coerceAtLeast(1)).toFloat()
            val py = ((seed * 53 + i * 131 + bucket * 29) % h.toInt().coerceAtLeast(1)).toFloat()
            drawRect(
                color = Color.White.copy(alpha = 0.045f),
                topLeft = Offset(px, py),
                size = Size(2f, 2f)
            )
        }

        // Subtle scanlines
        val scanStep = max(6f, h / 28f)
        var sy = 0f
        while (sy < h) {
            drawLine(
                color = Color.Black.copy(alpha = 0.12f),
                start = Offset(0f, sy),
                end = Offset(w, sy),
                strokeWidth = 1f
            )
            sy += scanStep
        }
    }

    fun buildMotionPath(points: List<Offset>, width: Float, height: Float): Pair<Path, Path> {
        val stroke = Path()
        val fill = Path()
        if (points.isEmpty()) return stroke to fill

        val scaled = points.map { Offset(it.x * width, it.y * height) }
        stroke.moveTo(scaled.first().x, scaled.first().y)
        fill.moveTo(scaled.first().x, scaled.first().y)

        for (k in 0 until scaled.size - 1) {
            val p0 = scaled.getOrElse(k - 1) { scaled[k] }
            val p1 = scaled[k]
            val p2 = scaled[k + 1]
            val p3 = scaled.getOrElse(k + 2) { scaled[k + 1] }
            val cp1x = p1.x + (p2.x - p0.x) / 6f
            val cp1y = p1.y + (p2.y - p0.y) / 6f
            val cp2x = p2.x - (p3.x - p1.x) / 6f
            val cp2y = p2.y - (p3.y - p1.y) / 6f
            stroke.cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
            fill.cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
        }
        fill.lineTo(scaled.last().x, height)
        fill.lineTo(scaled.first().x, height)
        fill.close()
        return stroke to fill
    }
}
