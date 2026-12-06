package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object AiTelemetryRepository {

    val ENGINES: List<AiEngineId> = AiEngineId.entries

    val CAMERAS: List<AiReportCamera> = listOf(
        AiReportCamera("dn-94", "Open Space North", "Dide Negar Main", true, listOf(AiEngineId.FACE, AiEngineId.OBJECT, AiEngineId.COUNT)),
        AiReportCamera("dn-95", "Dev-Hall 2", "Dide Negar Main", true, listOf(AiEngineId.FACE, AiEngineId.OBJECT, AiEngineId.FIRE)),
        AiReportCamera("dn-98", "Main Workspace", "Dide Negar Main", true, listOf(AiEngineId.FACE, AiEngineId.OBJECT, AiEngineId.PPE, AiEngineId.COUNT)),
        AiReportCamera("dn-96", "Modiriat Corridor", "Dide Negar Main", true, listOf(AiEngineId.FACE, AiEngineId.AREA, AiEngineId.COUNT)),
        AiReportCamera("dn-88", "Building Stairwell", "Dide Negar Main", true, listOf(AiEngineId.FACE, AiEngineId.AREA, AiEngineId.FIRE)),
        AiReportCamera("dn-60", "Exterior · Camera 01", "Dide Negar Main", true, listOf(AiEngineId.VEHICLE, AiEngineId.OBJECT, AiEngineId.AREA, AiEngineId.COUNT)),
        AiReportCamera("site-gate3", "Gate 3 · Entry", "Perimeter", true, listOf(AiEngineId.VEHICLE, AiEngineId.FACE, AiEngineId.AREA, AiEngineId.COUNT)),
        AiReportCamera("site-dock1", "Loading Bay 1", "Warehouse", true, listOf(AiEngineId.VEHICLE, AiEngineId.PPE, AiEngineId.OBJECT, AiEngineId.FIRE, AiEngineId.COUNT))
    )

    private val STAFF_NAMES = listOf(
        "Amir Rezaei" to "Engineering",
        "Sara Karimi" to "Operations",
        "Mehdi Hosseini" to "Security",
        "Neda Ahmadi" to "Architecture",
        "Kaveh Moradi" to "DevOps",
        "Parisa Shirazi" to "Product",
        "Ali Tavakoli" to "Facilities"
    )
    private val PLATE_LETTERS = listOf("ب", "د", "س", "ص", "ط", "ق", "ل", "م", "ن", "و", "هـ", "ی")
    private val PLATE_REGIONS = listOf("11", "22", "33", "44", "55", "66", "77", "88", "99")
    private val VEHICLE_TYPES = listOf("Sedan", "SUV", "Delivery Van", "Pickup", "Hatchback", "Truck")
    private val VEHICLE_COLORS = listOf("White", "Silver", "Charcoal", "Black", "Navy")
    private val OBJECT_LABELS = listOf("Person", "Backpack", "Laptop Bag", "Forklift", "Carton Box", "Bicycle", "Cart")
    private val ZONE_NAMES = listOf("Server Cage", "East Emergency Door", "Loading Apron", "North Fence Buffer", "Roof Access")
    private val COUNT_LINES = listOf("Lobby Turnstile", "Main Hall Line A", "Corridor East", "Dock Ramp", "Gate 3 Lane 1")

    private class Mulberry32(seed: Int) {
        private var a: Int = seed
        fun nextFloat(): Float {
            a = a + 0x6D2B79F5
            var t = (a xor (a ushr 15)) * (1 or a)
            t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
            val u = (t xor (t ushr 14)).toLong() and 0xFFFFFFFFL
            return u.toFloat() / 4294967296f
        }
        fun <T> pick(items: List<T>): T = items[(nextFloat() * items.size).toInt().coerceIn(0, items.lastIndex)]
        fun intIn(min: Int, max: Int): Int = min + (nextFloat() * (max - min + 1)).toInt().coerceAtMost(max - min)
    }

    private fun pickWeightedEngine(rng: Mulberry32, allowed: List<AiEngineId>): AiEngineId {
        val total = allowed.sumOf { it.weight }
        var target = rng.nextFloat() * total
        for (e in allowed) {
            target -= e.weight
            if (target <= 0f) return e
        }
        return allowed.first()
    }

    private fun buildEvent(
        id: String,
        rng: Mulberry32,
        timestampMs: Long,
        isLiveArrival: Boolean = false
    ): AiReportEvent {
        val cam = rng.pick(CAMERAS)
        val engine = pickWeightedEngine(rng, cam.engines)
        val confidence = rng.intIn(82, 99)

        return when (engine) {
            AiEngineId.FACE -> {
                val r = rng.nextFloat()
                val isWatch = r < 0.08f
                val isUnknown = !isWatch && r < 0.24f
                val (personName, role) = when {
                    isWatch -> "Watchlist #WL-${rng.intIn(10, 48)}" to "Flagged Visitor"
                    isUnknown -> "Unrecognized Visitor" to "Guest"
                    else -> rng.pick(STAFF_NAMES)
                }
                val initials = personName.split(" ")
                    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                    .take(2)
                    .joinToString("")
                    .ifEmpty { "VN" }
                AiReportEvent(
                    id = id, engineId = engine, cameraId = cam.id, cameraName = cam.name, zone = cam.zone,
                    timestampMs = timestampMs, isAlert = isWatch, confidence = confidence,
                    isLiveArrival = isLiveArrival,
                    payload = AiEventPayload.Face(
                        personName = personName,
                        initials = initials,
                        matchStatus = if (isWatch) "Watchlist" else if (isUnknown) "Unknown" else "Matched",
                        isWatchlist = isWatch,
                        role = role
                    )
                )
            }
            AiEngineId.VEHICLE -> {
                val isAlert = rng.nextFloat() < 0.14f
                AiReportEvent(
                    id = id, engineId = engine, cameraId = cam.id, cameraName = cam.name, zone = cam.zone,
                    timestampMs = timestampMs, isAlert = isAlert, confidence = confidence,
                    isLiveArrival = isLiveArrival,
                    payload = AiEventPayload.Vehicle(
                        plateLeft = rng.intIn(12, 98).toString(),
                        plateLetter = rng.pick(PLATE_LETTERS),
                        plateMid = rng.intIn(111, 989).toString(),
                        plateRegion = rng.pick(PLATE_REGIONS),
                        vehicleType = rng.pick(VEHICLE_TYPES),
                        color = rng.pick(VEHICLE_COLORS),
                        direction = if (rng.nextFloat() < 0.55f) "Inbound" else "Outbound"
                    )
                )
            }
            AiEngineId.OBJECT -> {
                val label = rng.pick(OBJECT_LABELS)
                val dwell = rng.intIn(4, 96)
                val isAlert = dwell > 75 && (label == "Backpack" || label == "Carton Box")
                AiReportEvent(
                    id = id, engineId = engine, cameraId = cam.id, cameraName = cam.name, zone = cam.zone,
                    timestampMs = timestampMs, isAlert = isAlert, confidence = confidence,
                    isLiveArrival = isLiveArrival,
                    payload = AiEventPayload.DetectedObject(
                        label = label,
                        trackId = "TRK-${rng.intIn(104, 988)}",
                        dwellSec = dwell,
                        zone = cam.zone
                    )
                )
            }
            AiEngineId.PPE -> {
                val helmet = rng.nextFloat() > 0.24f
                val vest = rng.nextFloat() > 0.28f
                val gloves = rng.nextFloat() > 0.35f
                val mask = rng.nextFloat() > 0.42f
                val missing = buildList {
                    if (!helmet) add("Helmet")
                    if (!vest) add("Vest")
                    if (!gloves) add("Gloves")
                    if (!mask) add("Mask")
                }
                val isAlert = !helmet || !vest
                AiReportEvent(
                    id = id, engineId = engine, cameraId = cam.id, cameraName = cam.name, zone = cam.zone,
                    timestampMs = timestampMs, isAlert = isAlert, confidence = confidence,
                    isLiveArrival = isLiveArrival,
                    payload = AiEventPayload.Ppe(
                        helmet = helmet,
                        vest = vest,
                        gloves = gloves,
                        mask = mask,
                        missingSummary = if (missing.isEmpty()) "Full PPE compliant" else "Missing: ${missing.joinToString(", ")}"
                    )
                )
            }
            AiEngineId.AREA -> {
                val dwell = rng.intIn(6, 78)
                val isAlert = dwell >= 12
                AiReportEvent(
                    id = id, engineId = engine, cameraId = cam.id, cameraName = cam.name, zone = cam.zone,
                    timestampMs = timestampMs, isAlert = isAlert, confidence = confidence,
                    isLiveArrival = isLiveArrival,
                    payload = AiEventPayload.RestrictedArea(
                        zoneName = rng.pick(ZONE_NAMES),
                        rule = if (dwell > 30) "Loitering breach" else "Perimeter intrusion",
                        dwellSec = dwell
                    )
                )
            }
            AiEngineId.COUNT -> {
                val isIn = rng.nextFloat() < 0.56f
                val delta = rng.intIn(1, 4)
                AiReportEvent(
                    id = id, engineId = engine, cameraId = cam.id, cameraName = cam.name, zone = cam.zone,
                    timestampMs = timestampMs, isAlert = false, confidence = confidence,
                    isLiveArrival = isLiveArrival,
                    payload = AiEventPayload.ObjectCount(
                        lineName = rng.pick(COUNT_LINES),
                        direction = if (isIn) "IN" else "OUT",
                        delta = delta,
                        runningTotal = rng.intIn(42, 418),
                        category = if (rng.nextFloat() < 0.72f) "Person" else "Vehicle"
                    )
                )
            }
            AiEngineId.FIRE -> {
                val isSmoke = rng.nextFloat() < 0.62f
                val area = ((rng.nextFloat() * 4.6f + 0.4f) * 10f).roundToInt() / 10f
                AiReportEvent(
                    id = id, engineId = engine, cameraId = cam.id, cameraName = cam.name, zone = cam.zone,
                    timestampMs = timestampMs, isAlert = true, confidence = rng.intIn(86, 98),
                    isLiveArrival = isLiveArrival,
                    payload = AiEventPayload.FireSmoke(
                        hazardType = if (isSmoke) "Smoke Plume" else "Flame Signature",
                        areaPct = area,
                        spreadRate = if (area > 2.5f) "Rapid" else "Stable"
                    )
                )
            }
        }
    }

    /**
     * Seeds 450 deterministic historical events spanning 1H, 24H, and 7D windows.
     */
    fun seedInitialEvents(nowMs: Long = System.currentTimeMillis()): List<AiReportEvent> {
        val rng = Mulberry32(20260819)
        val events = ArrayList<AiReportEvent>(450)
        for (i in 0 until 450) {
            val ageMs = when {
                i < 110 -> (rng.nextFloat() * 60f * 60_000f).toLong() // within 1H
                i < 290 -> (60f * 60_000f + rng.nextFloat() * 23f * 3600_000f).toLong() // 1H..24H
                else -> (24f * 3600_000f + rng.nextFloat() * 6f * 86_400_000f).toLong() // 1D..7D
            }
            events.add(buildEvent("ev-seed-$i", rng, nowMs - ageMs))
        }
        return events.sortedByDescending { it.timestampMs }
    }

    fun createLiveEvent(seq: Int, nowMs: Long = System.currentTimeMillis()): AiReportEvent {
        val rng = Mulberry32((nowMs and 0x7FFFFFFF).toInt() xor (seq * 7919))
        return buildEvent("ev-live-$seq-$nowMs", rng, nowMs, isLiveArrival = true)
    }

    fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diffSec = ((nowMs - timestampMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 8 -> "Just now"
            diffSec < 60 -> "${diffSec}s ago"
            diffSec < 3600 -> "${diffSec / 60}m ago"
            diffSec < 86_400 -> "${diffSec / 3600}h ago"
            else -> "${diffSec / 86_400}d ago"
        }
    }

    fun formatClockHms(timestampMs: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestampMs))
}
