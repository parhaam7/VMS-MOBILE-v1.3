package com.example

import com.example.data.Camera
import com.example.data.LiveTransportProtocol
import com.example.data.StreamQuality
import com.example.data.StreamTelemetry
import com.example.data.ZagrosCameraRegistry
import com.example.data.ZagrosGateway
import com.example.network.DecoderBudgetConfig
import com.example.network.DecoderBudgetScheduler
import com.example.network.StreamBackend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression test suite verifying every Zagros live-streaming contract from
 * VMS-Android-Live-Streaming-Debug-and-Mobile-Handoff.md.
 */
class ZagrosLiveStreamingTest {

    @Test
    fun rtspUrlUsesBareUuidWithoutQueryParams() {
        val uuid = "098a02ce-c2ab-11ef-b3ba-50ebf6ba5f1d"
        val rtsp = ZagrosGateway.rtspUrl(uuid)
        assertEquals("rtsp://zagros.prod.didenegar.local:8554/$uuid", rtsp)
        assertFalse("RTSP URL must not carry ?video=h264 query", rtsp.contains("?"))
        assertFalse("RTSP URL must not carry audio query", rtsp.contains("audio="))
    }

    @Test
    fun fallbackUrlsFollowZagrosGatewayContract() {
        val uuid = "066b2652-b4a7-11ef-bf0b-50ebf6ba5f1d"
        assertEquals(
            "https://zagros.prod.didenegar.local/api/stream.m3u8?src=$uuid&mp4=h264",
            ZagrosGateway.hlsFmp4Url(uuid)
        )
        assertEquals(
            "https://zagros.prod.didenegar.local/api/stream.mp4?src=$uuid",
            ZagrosGateway.httpFmp4Url(uuid)
        )
        assertEquals(
            "https://zagros.prod.didenegar.local/api/frame.jpeg?src=$uuid",
            ZagrosGateway.snapshotUrl(uuid)
        )
    }

    @Test
    fun dideNegarMainLayoutPinsAllSixVerifiedCamerasInExactOrder() {
        val layout = ZagrosCameraRegistry.INITIAL_LIVE_LAYOUTS.first { it.id == "l-didenegar-main" }
        assertEquals("2x3", layout.formationId)
        assertEquals(
            listOf("dn-94", "dn-95", "dn-98", "dn-96", "dn-88", "dn-60"),
            layout.cameraIds
        )

        val stairwell = ZagrosCameraRegistry.CAMERAS.first { it.id == "dn-88" }
        assertEquals("0e75e4b0-58e1-11f1-abf4-02420a000376", stairwell.mainStreamId)
        assertEquals(null, stairwell.subStreamId)
        assertFalse(stairwell.hasLightweightProfile)

        val devHall = ZagrosCameraRegistry.CAMERAS.first { it.id == "dn-95" }
        assertTrue(devHall.hasAacAudioOnMain)
    }

    @Test
    fun streamProfileResolutionPrefersLightweightInGridAndMainInSolo() {
        val camWithMob = Camera(
            id = "test-mob",
            name = "Test Mob",
            zone = "Test",
            directory = "Test",
            isLiveStream = true,
            mainStreamId = "uuid-main",
            subStreamId = "uuid-sub",
            mobStreamId = "uuid-mob"
        )
        assertEquals("uuid-mob" to StreamQuality.MOB, camWithMob.resolveStreamProfile(StreamQuality.SUB, isSolo = false))
        assertEquals("uuid-main" to StreamQuality.MAIN, camWithMob.resolveStreamProfile(StreamQuality.SUB, isSolo = true))

        val stairwell = ZagrosCameraRegistry.CAMERAS.first { it.id == "dn-88" }
        assertEquals(
            "0e75e4b0-58e1-11f1-abf4-02420a000376" to StreamQuality.MAIN,
            stairwell.resolveStreamProfile(StreamQuality.SUB, isSolo = false)
        )
    }

    @Test
    fun telemetryIsLiveStrictlyRequiresFirstRenderedFrame() {
        val connecting = StreamTelemetry(protocol = LiveTransportProtocol.RTSP, hasFirstFrame = false)
        assertFalse(connecting.isLive)

        val liveRtsp = StreamTelemetry(protocol = LiveTransportProtocol.RTSP, hasFirstFrame = true)
        assertTrue(liveRtsp.isLive)

        val liveSw = StreamTelemetry(protocol = LiveTransportProtocol.RTSP_SW, hasFirstFrame = true)
        assertTrue(liveSw.isLive)

        val offline = StreamTelemetry(protocol = LiveTransportProtocol.OFFLINE, hasFirstFrame = true)
        assertFalse(offline.isLive)
    }

    @Test
    fun decoderBudgetSchedulerPrioritizesMainOnlyAndStaggersStartup() {
        DecoderBudgetScheduler.resetForTesting(
            hwBudget = 6,
            customConfig = DecoderBudgetConfig(enableSoftwareFallback = false)
        )
        val mainSix = listOf("dn-94", "dn-95", "dn-98", "dn-96", "dn-88", "dn-60").mapIndexed { idx, id ->
            idx to ZagrosCameraRegistry.CAMERAS.first { it.id == id }
        }
        val assigned = DecoderBudgetScheduler.assignGridBackends(mainSix, selectedSlotIndex = 0)
        assertEquals(6, assigned.size)
        assertEquals(StreamBackend.MEDIA3_HW, assigned["dn-88"])
        assertEquals(0L, DecoderBudgetScheduler.staggerDelayMs(0))
        assertEquals(300L, DecoderBudgetScheduler.staggerDelayMs(1))
        assertEquals(1500L, DecoderBudgetScheduler.staggerDelayMs(5))
        assertEquals(1500L, DecoderBudgetScheduler.staggerDelayMs(8))
    }
}
