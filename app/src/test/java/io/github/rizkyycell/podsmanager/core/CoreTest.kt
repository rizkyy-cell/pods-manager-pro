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

    private fun reading(status: Int, pods: Int, flags: Int) = ProximityParser.parse(message(status, pods, flags))!!

    @Test
    fun readsWhichPodIsInCase() {
        val one = reading(0x73, 0x76, 0x13)
        assertTrue(one.left.inCase)
        assertFalse(one.right.inCase)
        assertTrue(one.right.inEar)
        assertTrue(one.caseTrusted)
        val worn = reading(0x0B, 0x76, 0x03)
        assertTrue(worn.left.inEar && worn.right.inEar)
        assertFalse(worn.caseTrusted)
        val other = reading(0x13, 0x76, 0x03)
        assertTrue(other.left.inCase)
        assertTrue(other.right.inEar)
    }

    @Test
    fun alternatingLevelsStayStill() {
        val tracker = BatteryTracker()
        val shown = (0 until 300).map { tick ->
            tracker.accept(tick * 1_000L, reading(0x01, if (tick % 2 == 0) 0x66 else 0x65, 0x43)).right.percent
        }
        assertEquals(60, shown.first())
        assertEquals(setOf(50), shown.drop(1).toSet())
    }

    @Test
    fun realRiseIsAcceptedWhenItLasts() {
        val tracker = BatteryTracker()
        tracker.accept(0, reading(0x01, 0x55, 0x03))
        assertEquals(50, tracker.accept(1_000, reading(0x01, 0x58, 0x03)).right.percent)
        assertEquals(50, tracker.accept(30_000, reading(0x01, 0x58, 0x03)).right.percent)
        assertEquals(80, tracker.accept(62_000, reading(0x01, 0x58, 0x03)).right.percent)
    }

    @Test
    fun caseLevelOnlyFollowsPodsInCase() {
        val tracker = BatteryTracker()
        assertEquals(30, tracker.accept(0, reading(0x01, 0x66, 0x43)).case.percent)
        assertEquals(100, tracker.accept(1_000, reading(0x51, 0x66, 0x0A)).case.percent)
        for (t in 2_000L..120_000L step 1_000L) {
            assertEquals(100, tracker.accept(t, reading(0x01, 0x66, 0x43)).case.percent)
        }
    }

    @Test
    fun guessesChargingInsideCase() {
        val tracker = BatteryTracker()
        val guess = tracker.accept(0, reading(0x51, 0x66, 0x0A))
        assertTrue(guess.right.charging && guess.right.estimated)
        assertFalse(guess.left.charging)
        val real = tracker.accept(1_000, reading(0x51, 0x66, 0x1A))
        assertTrue(real.right.charging)
        assertFalse(real.right.estimated)
        assertFalse(BatteryTracker().accept(0, reading(0x51, 0x6A, 0x0A)).right.charging)
    }

    @Test
    fun shortUnknownKeepsLastLevel() {
        val tracker = BatteryTracker()
        tracker.accept(0, reading(0x01, 0x66, 0x03))
        assertEquals(60, tracker.accept(10_000, reading(0x01, 0xF6, 0x03)).left.percent)
        assertNull(tracker.accept(45_000, reading(0x01, 0xF6, 0x03)).left.percent)
    }

    private val ear = PodLevel(50, inEar = true)
    private val out = PodLevel(50)
    private val cased = PodLevel(50, inCase = true)

    @Test
    fun wearChangesNeedConfirmation() {
        val wear = WearTracker()
        assertEquals(WearChange.NONE, wear.update(ear, ear, true))
        assertEquals(WearChange.NONE, wear.update(out, ear, true))
        assertEquals(WearChange.NONE, wear.update(ear, ear, true))
        assertEquals(WearChange.NONE, wear.update(out, ear, true))
        assertEquals(WearChange.REMOVED, wear.update(out, ear, true))
        wear.update(ear, ear, true)
        assertEquals(WearChange.RETURNED, wear.update(ear, ear, true))
    }

    @Test
    fun wearIgnoresCaseWithoutEarSignal() {
        val wear = WearTracker()
        wear.update(out, out, false)
        repeat(5) {
            assertEquals(WearChange.NONE, wear.update(cased, out, false))
            assertEquals(WearChange.NONE, wear.update(out, out, false))
        }
        assertEquals(WearChange.NONE, wear.update(cased, cased, false))
        assertEquals(WearChange.NONE, wear.update(cased, cased, false))
    }

    @Test
    fun conflictingBudsDoNotFlicker() {
        val tracker = BatteryTracker()
        val first = tracker.accept(0, reading(0x31, 0x99, 0x6A))
        assertTrue(first.right.inCase && first.right.charging)
        for (t in 1_000L..60_000L step 4_000L) {
            val quiet = tracker.accept(t, reading(0x01, 0x99, 0x4A))
            assertTrue(quiet.right.charging && quiet.case.charging && quiet.caseTrusted)
            tracker.accept(t + 2_000, reading(0x31, 0x99, 0x6A))
        }
        val later = tracker.accept(120_000, reading(0x01, 0x99, 0x4A))
        assertFalse(later.right.charging)
        assertFalse(later.right.inCase)
    }

    @Test
    fun lowBatteryWarnsOnceUntilCharged() {
        val gate = LowBatteryGate()
        assertFalse(gate.check("L", PodLevel(30), 20))
        assertTrue(gate.check("L", PodLevel(20), 20))
        assertFalse(gate.check("L", PodLevel(10), 20))
        assertFalse(gate.check("L", PodLevel(30), 20))
        assertFalse(gate.check("L", PodLevel(20), 20))
        assertFalse(gate.check("L", PodLevel(20, charging = true), 20))
        assertTrue(gate.check("L", PodLevel(20), 20))
        assertFalse(gate.check("R", PodLevel(), 20))
    }

    @Test
    fun equalizerCurveFollowsBands() {
        val gains = listOf(6, 6, 0, 0, 0, 0, 0, 0, -6, -6)
        assertEquals(6.0, EqCurve.gainAt(20.0, gains), 0.001)
        assertEquals(0.0, EqCurve.gainAt(700.0, gains), 0.001)
        assertEquals(-6.0, EqCurve.gainAt(20_000.0, gains), 0.001)
        assertTrue(EqCurve.gainAt(90.0, gains) in 0.5..5.5)
        (EqCurve.music + EqCurve.headsets).forEach { assertEquals(EqCurve.frequencies.size, it.gains.size) }
    }

    private fun packet(hex: String) = hex.split(" ").map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun decodesDirectBattery() {
        val decoder = AapDecoder()
        val data = packet("04 00 04 00 04 00 03 02 01 64 02 01 04 01 63 01 01 08 01 11 02 01")
        val reading = decoder.accept(AapCodec.split(data).single())!!
        assertEquals(100, reading.right.percent)
        assertEquals(99, reading.left.percent)
        assertTrue(reading.left.charging)
        assertEquals(17, reading.case.percent)
        val worn = decoder.accept(AapCodec.split(packet("04 00 04 00 06 00 00 02")).single())!!
        assertTrue(worn.right.inEar)
        assertTrue(worn.left.inCase)
    }

    @Test
    fun decodesNoiseModeAndJoinedPackets() {
        val decoder = AapDecoder()
        val joined = AapCodec.noise(NoiseMode.CANCEL) + AapCodec.noise(NoiseMode.TRANSPARENT)
        val packets = AapCodec.split(joined)
        assertEquals(2, packets.size)
        decoder.accept(packets[0])
        assertEquals(NoiseMode.CANCEL, decoder.noiseMode)
        decoder.accept(packets[1])
        assertEquals(NoiseMode.TRANSPARENT, decoder.noiseMode)
    }

    @Test
    fun ignoresBrokenDirectPackets() {
        val decoder = AapDecoder()
        assertTrue(AapCodec.split(byteArrayOf(4, 0)).isEmpty())
        assertNull(decoder.accept(intArrayOf(4, 0, 4, 0, 4, 0, 3, 2, 1)))
        assertNull(decoder.accept(intArrayOf(4, 0, 4, 0, 6, 0, 0)))
    }

    @Test
    fun historyKeepsLowestAndEstimates() {
        val minute = 60_000L
        val samples = (0..6).map { Sample(it * 5 * minute, 90 - it * 5, 95 - it * 5, null) }
        val bars = HistoryMath.buckets(samples, 30 * minute, 30 * minute, 3)
        assertEquals(listOf(85, 75, 60), bars)
        assertEquals(60, HistoryMath.minutesLeft(samples, 60))
        assertNull(HistoryMath.minutesLeft(samples.take(2), 60))
    }

    @Test
    fun fullChargeAlertsOnce() {
        val gate = FullChargeGate()
        assertFalse(gate.check("L", PodLevel(100, charging = true)))
        assertFalse(gate.check("L", PodLevel(90, charging = true)))
        assertTrue(gate.check("L", PodLevel(100)))
        assertFalse(gate.check("L", PodLevel(100)))
    }

    @Test
    fun noiseStaysInRangeAndMakesSound() {
        NoiseKind.entries.forEach { kind ->
            val buffer = ShortArray(44_100)
            NoiseGenerator(kind, 44_100, kotlin.random.Random(1)).fill(buffer)
            assertTrue(buffer.any { it > 500 })
            assertTrue(buffer.count { it == Short.MAX_VALUE || it == (-Short.MAX_VALUE).toShort() } < 441)
        }
    }

    @Test
    fun sleepNeedsLongStillness() {
        val minute = 60_000L
        val still = Stillness()
        for (t in 0..20) still.sample(t * minute, 0f, 0f, 9.8f)
        assertTrue(still.asleep(20 * minute, 20 * minute))
        still.sample(21 * minute, 2f, 0f, 9.8f)
        assertFalse(still.asleep(21 * minute, 20 * minute))
        assertFalse(still.asleep(60 * minute, 20 * minute))
        assertTrue(isNight(23) && isNight(7))
        assertFalse(isNight(12))
    }

    @Test
    fun announcesOnlyChosenAppsWithoutSpam() {
        val policy = AnnouncePolicy()
        val chosen = setOf("chat")
        assertEquals("Notifikasi dari Chat", policy.text(0, "chat", "Chat", false, chosen, false, false))
        assertNull(policy.text(5_000, "chat", "Chat", false, chosen, false, false))
        assertNull(policy.text(20_000, "lain", "Lain", false, chosen, false, false))
        assertNull(policy.text(30_000, "chat", "Chat", false, chosen, false, true))
        assertNull(policy.text(40_000, "telp", "Telp", true, chosen, false, true))
        assertEquals("Panggilan masuk", policy.text(50_000, "telp", "Telp", true, chosen, true, true))
    }

    @Test
    fun caseChargingSurvivesPodsLeaving() {
        val tracker = BatteryTracker()
        val inside = tracker.accept(0, reading(0x51, 0x66, 0x4A))
        assertTrue(inside.case.charging)
        val outside = tracker.accept(60_000, reading(0x01, 0x66, 0x4A))
        assertTrue(mergeCase(PodLevel(100), outside, true).charging)
        val stale = BatteryTracker().accept(0, reading(0x01, 0x66, 0x43))
        assertEquals(PodLevel(100), mergeCase(PodLevel(100), stale, true))
        assertEquals(PodLevel(30), mergeCase(PodLevel(), stale, false))
    }

    @Test
    fun wrongDropRecoversQuickly() {
        val tracker = BatteryTracker()
        tracker.accept(0, reading(0x01, 0x99, 0x03))
        assertEquals(80, tracker.accept(1_000, reading(0x01, 0x98, 0x03)).right.percent)
        var last: Int? = null
        for (t in 2_000L..26_000L step 1_000L) last = tracker.accept(t, reading(0x01, 0x99, 0x03)).right.percent
        assertEquals(90, last)
    }

    @Test
    fun tonesFollowLevel() {
        assertEquals(BatteryTone.GOOD, batteryTone(30))
        assertEquals(BatteryTone.WARN, batteryTone(20))
        assertEquals(BatteryTone.LOW, batteryTone(10))
    }

    @Test
    fun effectsCanBeSharedAndMigrated() {
        val effect = EqEffect("Punyaku", listOf(1, 2, 3, 4, 5, -5, -4, -3, -2, -1))
        assertEquals(effect, EqCurve.decode(EqCurve.encode(effect)))
        assertNull(EqCurve.decode("PMP-EQ|x|1,2"))
        assertNull(EqCurve.decode("halo"))
        assertEquals(10, EqCurve.migrate(listOf(7, 4, 0, 0, 1)).size)
        assertEquals(EqCurve.flat, EqCurve.migrate(listOf(1)))
    }

    @Test
    fun buttonsKeepDefaultUnlessChanged() {
        val map = mapOf(PodButton.NEXT to ButtonAction.VOLUME_UP)
        assertEquals(map, ButtonMap.decode(ButtonMap.encode(map)))
        assertEquals(ButtonAction.VOLUME_UP, ButtonMap.resolve(ButtonMap.button(87)!!, map))
        assertEquals(ButtonAction.TOGGLE, ButtonMap.resolve(ButtonMap.button(127)!!, map))
        assertTrue(ButtonMap.changed(map))
        assertFalse(ButtonMap.changed(emptyMap()))
    }

    @Test
    fun historyCanFollowOneSide() {
        val samples = listOf(Sample(1, 90, 40, 100), Sample(2, 80, 30, 100))
        assertEquals(listOf(80), HistoryMath.buckets(samples, 10, 10, 1, HistorySide.LEFT))
        assertEquals(listOf(100), HistoryMath.buckets(samples, 10, 10, 1, HistorySide.CASE))
        assertEquals(listOf(30), HistoryMath.buckets(samples, 10, 10, 1))
    }
}
