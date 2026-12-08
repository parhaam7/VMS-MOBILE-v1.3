package com.example.network

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.util.Log
import com.example.data.Camera
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class StreamBackend {
    MEDIA3_HW,
    LIBVLC_SW
}

data class DecoderBudgetConfig(
    val minHardwareSlots: Int = 1,
    val maxSoftwareSlots: Int = 4,
    val staggerStepMs: Long = 300L,
    val maxStaggerMs: Long = 1_500L,
    val enableSoftwareFallback: Boolean = true
)

/**
 * Runtime-adaptive decoder budget scheduler for mobile & TV hardware.
 * - Queries MediaCodecList for video/avc hardware decoder maxSupportedInstances as an estimate.
 * - Keeps m7332 TV cap (1 HW) only for that exact hardware identifier; phones use probed capacity
 *   plus live runtime feedback when codec exhaustion (ERROR_CODE_DECODER_INIT_FAILED / reclaim) occurs.
 * - Prioritizes hardware decoding for: Solo > Main-only streams (e.g. dn-88) > Selected tile > Remaining visible tiles.
 * - Routes overflow or decoder-reclaimed lightweight Sub/Mobile tiles to bounded LibVLC avcodec fallback.
 */
object DecoderBudgetScheduler {
    private const val TAG = "ZagrosBudget"

    var config: DecoderBudgetConfig = DecoderBudgetConfig()

    private val probedHardwareMax: Int by lazy { probeAvcHardwareInstances() }

    private val _effectiveHardwareBudget = MutableStateFlow(computeInitialHardwareBudget())
    val effectiveHardwareBudget: StateFlow<Int> = _effectiveHardwareBudget.asStateFlow()

    private val _budgetVersion = MutableStateFlow(0)
    val budgetVersion: StateFlow<Int> = _budgetVersion.asStateFlow()

    private val demotedToSoftwareIds = mutableSetOf<String>()

    private fun computeInitialHardwareBudget(): Int {
        // Known reference TV board from debug handoff has 1 stable HW slot
        if (Build.HARDWARE.equals("m7332", ignoreCase = true)) {
            return 1
        }
        // Use probed AVC hardware ceiling bounded to a safe 1..6 mobile grid budget;
        // runtime DECODER_RESOURCE feedback lowers this dynamically if device reclaims codecs.
        return probedHardwareMax.coerceIn(config.minHardwareSlots, 6)
    }

    private fun probeAvcHardwareInstances(): Int {
        return runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            var best = 2
            for (info in list.codecInfos) {
                if (info.isEncoder) continue
                if (!info.supportedTypes.any { it.equals("video/avc", ignoreCase = true) }) continue
                val isSw = isSoftwareCodec(info)
                if (!isSw) {
                    val caps = info.getCapabilitiesForType("video/avc")
                    val maxInst = caps.maxSupportedInstances
                    if (maxInst > best) best = maxInst
                }
            }
            Log.i(TAG, "Probed AVC HW maxSupportedInstances=$best hw=${Build.HARDWARE} model=${Build.MODEL}")
            best.coerceIn(1, 16)
        }.getOrElse {
            2
        }
    }

    private fun isSoftwareCodec(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return info.isSoftwareOnly
        }
        val name = info.name.lowercase()
        return name.startsWith("omx.google.") ||
            name.startsWith("c2.android.") ||
            name.contains(".sw.")
    }

    /**
     * Computes backend assignments for visible live grid slots.
     * Solo always uses MEDIA3_HW directly and is not passed through grid budgeting.
     * IMPORTANT: Probes LibVLC native availability LAZILY only when a tile actually needs SW fallback,
     * preventing eager libvlcjni loading (which redirects stderr to E/VLC-std) on capable phones.
     */
    @Synchronized
    fun assignGridBackends(
        visibleCameras: List<Pair<Int, Camera>>,
        selectedSlotIndex: Int
    ): Map<String, StreamBackend> {
        val hwBudget = _effectiveHardwareBudget.value.coerceAtLeast(config.minHardwareSlots)

        // Priority: Main-only live streams (no Sub) first, then selected tile, then remaining visible order
        val ordered = visibleCameras.sortedWith(
            compareByDescending<Pair<Int, Camera>> { (_, cam) -> !cam.hasLightweightProfile }
                .thenByDescending { (slotIdx, _) -> slotIdx == selectedSlotIndex }
                .thenBy { (slotIdx, _) -> slotIdx }
        )

        var hwUsed = 0
        var swUsed = 0
        var lazySwChecked = false
        var lazySwAvailable = false
        fun isSwFallbackReady(): Boolean {
            if (!config.enableSoftwareFallback) return false
            if (!lazySwChecked) {
                lazySwChecked = true
                lazySwAvailable = ZagrosSoftwareEngine.isAvailable()
            }
            return lazySwAvailable
        }

        val result = LinkedHashMap<String, StreamBackend>()

        for ((_, cam) in ordered) {
            val forcedSw = cam.id in demotedToSoftwareIds && cam.hasLightweightProfile

            val backend = when {
                forcedSw && swUsed < config.maxSoftwareSlots && isSwFallbackReady() -> {
                    swUsed++
                    StreamBackend.LIBVLC_SW
                }
                hwUsed < hwBudget -> {
                    hwUsed++
                    StreamBackend.MEDIA3_HW
                }
                cam.hasLightweightProfile && swUsed < config.maxSoftwareSlots && isSwFallbackReady() -> {
                    swUsed++
                    StreamBackend.LIBVLC_SW
                }
                else -> {
                    // Fallback to Media3 if LibVLC unavailable or SW budget full
                    StreamBackend.MEDIA3_HW
                }
            }
            result[cam.id] = backend
        }
        return result
    }

    /**
     * Called when Media3 reports ERROR_CODE_DECODER_INIT_FAILED..ERROR_CODE_DECODING_FAILED
     * or MediaCodec resource reclaim on a live grid camera.
     * Dynamically lowers effective HW budget and demotes lightweight cameras to LibVLC SW.
     */
    @Synchronized
    fun reportHardwareDecoderExhaustion(camera: Camera, activeGridLiveCount: Int) {
        val prev = _effectiveHardwareBudget.value
        val lowered = minOf(prev, (activeGridLiveCount - 1).coerceAtLeast(config.minHardwareSlots))
        var changed = false
        if (lowered < prev) {
            _effectiveHardwareBudget.value = lowered
            changed = true
        }
        if (camera.hasLightweightProfile && config.enableSoftwareFallback && ZagrosSoftwareEngine.isAvailable()) {
            if (demotedToSoftwareIds.add(camera.id)) {
                changed = true
            }
        }
        if (changed) {
            Log.w(TAG, "Hardware decoder pressure on ${camera.id}: effectiveHwBudget=$lowered swDemoted=${demotedToSoftwareIds.size}")
            _budgetVersion.value += 1
        }
    }

    fun staggerDelayMs(visibleOrderIndex: Int): Long =
        (visibleOrderIndex.coerceAtLeast(0) * config.staggerStepMs).coerceAtMost(config.maxStaggerMs)

    @Synchronized
    internal fun resetForTesting(hwBudget: Int? = null, customConfig: DecoderBudgetConfig = DecoderBudgetConfig()) {
        config = customConfig
        demotedToSoftwareIds.clear()
        _effectiveHardwareBudget.value = hwBudget ?: computeInitialHardwareBudget()
        _budgetVersion.value = 0
    }
}
