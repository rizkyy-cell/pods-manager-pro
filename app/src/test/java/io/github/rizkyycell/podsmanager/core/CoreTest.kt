package io.github.rizkyycell.podsmanager.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    private fun message(status: Int, pods: Int, flags: Int, lid: Int = 0x31, prefix: Int = 0x01): ByteArray {
        val head = intArrayOf(0x07, 0x19, prefix, 0x27, 0x20, status, pods, flags, lid)
        return ByteArray(27) { if (it < head.size) head[it].toByte() else 0 }
    }

    @Test
    fun readsLevelsWhenLeftIsPrimary() {
        val reading = ProximityParser.parse(message(0x20, 0x87, 0x43))!!
        assertEquals(0x2720, reading.model)
        assertEquals(70, reading.left.percent)
        assertEquals(80, reading.right.percent)
        assertEquals(30, reading.case.percent)
        assertTrue(reading.case.charging)
        assertFalse(reading.left.charging)
    }

    @Test
    fun swapsSidesWhenRightIsPrimary() {
        val reading = ProximityParser.parse(message(0x02, 0x87, 0x13))!!
        assertEquals(80, reading.left.percent)
        assertEquals(70, reading.right.percent)
        assertTrue(reading.right.charging)
        assertTrue(reading.right.inEar)
        assertFalse(reading.left.inEar)
    }

    @Test
    fun unknownLevelsAreNull() {
        val reading = ProximityParser.parse(message(0x20, 0xF7, 0x0F))!!
        assertNull(reading.right.percent)
        assertNull(reading.case.percent)
        assertNull(reading.lidOpen)
    }

    @Test
    fun readsLidOnlyInsideCase() {
        assertEquals(true, ProximityParser.parse(message(0x24, 0x77, 0x33, 0x31))!!.lidOpen)
        assertEquals(false, ProximityParser.parse(message(0x24, 0x77, 0x33, 0x39))!!.lidOpen)
    }

    @Test
    fun rejectsBrokenData() {
        assertNull(ProximityParser.parse(byteArrayOf()))
        assertNull(ProximityParser.parse(byteArrayOf(0x07)))
        assertNull(ProximityParser.parse(byteArrayOf(0x07, 0x19, 0x01, 0x27)))
        assertNull(ProximityParser.parse(byteArrayOf(0x10, 0x02, 0x01, 0x02)))
        assertNull(ProximityParser.parse(message(0x20, 0x77, 0x03, prefix = 0x00)))
    }

    @Test
    fun findsMessageAfterAnotherOne() {
        val data = byteArrayOf(0x10, 0x02, 0x01, 0x02) + message(0x20, 0x77, 0x03)
        assertEquals(70, ProximityParser.parse(data)!!.left.percent)
    }

    @Test
    fun ignoresNeighbourDevices() {
        val selector = BeaconSelector()
        assertTrue(selector.accept(0, "A", 1, -45))
        assertFalse(selector.accept(1_000, "B", 2, -50))
        assertFalse(selector.accept(2_000, "C", 1, -60))
        assertFalse(selector.accept(3_000, "D", 1, -90))
        assertTrue(selector.accept(4_000, "A", 1, -47))
    }

    @Test
    fun followsRotatedAddress() {
        val selector = BeaconSelector()
        assertTrue(selector.accept(0, "A", 1, -45))
        assertTrue(selector.accept(9_000, "B", 1, -46))
        assertFalse(selector.accept(9_500, "A", 1, -46))
    }

    @Test
    fun strongerDeviceWinsWhileSettling() {
        val selector = BeaconSelector()
        assertTrue(selector.accept(0, "far", 1, -75))
        assertTrue(selector.accept(1_000, "near", 2, -40))
        assertFalse(selector.accept(2_000, "far", 1, -75))
    }

    @Test
    fun popupShowsOncePerConnection() {
        val gate = PopupGate()
        gate.onConnected(0)
        assertTrue(gate.tryShow(100))
        repeat(50) { assertFalse(gate.tryShow(200L + it * 1_000)) }
    }

    @Test
    fun flickeringSignalsDoNotSpam() {
        val gate = PopupGate(cooldown = 0)
        gate.onConnected(0)
        assertTrue(gate.tryShow(0))
        for (t in 1_000L..60_000L step 1_000L) {
            gate.onLid(t, (t / 1_000) % 2 == 0L)
            assertFalse(gate.tryShow(t))
        }
        gate.onDisconnected(61_000)
        gate.onConnected(61_500)
        assertFalse(gate.tryShow(61_600))
    }

    @Test
    fun popupReturnsAfterRealReopen() {
        val gate = PopupGate()
        gate.onConnected(0)
        assertTrue(gate.tryShow(0))
        gate.onLid(40_000, false)
        gate.onLid(45_000, true)
        assertTrue(gate.tryShow(45_100))
        gate.onDisconnected(50_000)
        gate.onConnected(60_000)
        assertFalse(gate.tryShow(60_100))
        gate.onDisconnected(80_000)
        gate.onConnected(90_000)
        assertTrue(gate.tryShow(90_100))
    }

    @Test
    fun comparesVersions() {
        assertTrue(VersionCompare.isNewer("v1.0.1", "1.0.0"))
        assertTrue(VersionCompare.isNewer("v1.10.0", "1.9.9"))
        assertFalse(VersionCompare.isNewer("v1.0.0", "1.0.0"))
        assertFalse(VersionCompare.isNewer("v0.9.9", "1.0.0"))
        assertFalse(VersionCompare.isNewer("rusak", "1.0.0"))
    }
}
