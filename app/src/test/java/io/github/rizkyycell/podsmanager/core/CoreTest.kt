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
        assertNull(reading.lid)
    }

    @Test
    fun readsLidOnlyInsideCase() {
        val open = ProximityParser.parse(message(0x24, 0x77, 0x33, 0x31))!!.lid
        val closed = ProximityParser.parse(message(0x24, 0x77, 0x33, 0x39))!!.lid
        assertEquals(true, LidCalibration.open(open, LidMode.NORMAL))
        assertEquals(false, LidCalibration.open(closed, LidMode.NORMAL))
        assertEquals(false, LidCalibration.open(open, LidMode.INVERTED))
        assertNull(LidCalibration.open(open, LidMode.PRESENCE))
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

    private fun PopupGate.lid(from: Long, open: Boolean) = repeat(3) { onBeacon(from + it * 200L, open, true, false) }

    @Test
    fun flickeringSignalsDoNotSpam() {
        val gate = PopupGate(cooldown = 0)
        gate.onConnected(0)
        assertTrue(gate.tryShow(0))
        for (t in 1_000L..60_000L step 1_000L) {
            gate.onBeacon(t, (t / 1_000) % 2 == 0L, true, false)
            assertFalse(gate.tryShow(t))
        }
        gate.onDisconnected(61_000)
        gate.onConnected(61_500)
        assertFalse(gate.tryShow(61_600))
    }

    @Test
    fun popupShowsOnEveryOpen() {
        val gate = PopupGate()
        gate.onConnected(0)
        assertTrue(gate.tryShow(0))
        gate.lid(1_000, true)
        assertFalse(gate.tryShow(1_700))
        var shown = 0
        for (round in 1..5) {
            val start = round * 8_000L
            gate.lid(start, false)
            assertFalse(gate.tryShow(start + 700))
            gate.lid(start + 1_500, true)
            if (gate.tryShow(start + 2_200)) shown++
            assertFalse(gate.tryShow(start + 2_300))
        }
        assertEquals(5, shown)
        gate.lid(50_000, false)
        gate.lid(51_000, true)
        assertTrue(gate.tryShow(51_700, visible = true))
        gate.lid(52_000, false)
        gate.lid(53_000, true)
        assertTrue(gate.tryShow(53_700, visible = true))
    }

    @Test
    fun popupReturnsWithSignal() {
        val gate = PopupGate()
        gate.onConnected(0)
        assertTrue(gate.tryShow(0))
        for (t in 1_000L..20_000L step 1_000L) gate.onBeacon(t, null, true, true)
        assertFalse(gate.tryShow(20_100))
        gate.onBeacon(30_000, null, true, true)
        assertTrue(gate.tryShow(30_000))
        gate.resume()
        gate.onBeacon(90_000, null, true, true)
        assertFalse(gate.tryShow(90_000))
        gate.onBeacon(120_000, null, false, true)
        assertFalse(gate.tryShow(120_000))
    }

    @Test
    fun openCaseCountsWhenConnectPopupIsOff() {
        val gate = PopupGate()
        gate.onConnected(0, show = false)
        assertFalse(gate.tryShow(100))
        gate.onDisconnected(10_000)
        gate.onConnected(20_000, show = false)
        gate.lid(21_000, true)
        assertTrue(gate.tryShow(21_700))
        gate.onDisconnected(30_000)
        gate.onConnected(40_000, show = false)
        gate.onBeacon(41_000, null, false, false)
        assertFalse(gate.tryShow(41_100))
    }

    @Test
    fun calibrationFindsLidMeaning() {
        fun samples(from: Long, vararg values: Int) = values.mapIndexed { index, value -> LidSample(from + index * 500L, value) }
        val open = samples(0, 0x39, 0x31, 0x31, 0x32)
        assertEquals(LidMode.NORMAL, LidCalibration.decide(open, samples(10_000, 0x31, 0x39, 0x39, 0x3A), 20_000))
        assertEquals(LidMode.INVERTED, LidCalibration.decide(samples(0, 0x3A, 0x3A), samples(10_000, 0x32, 0x32), 20_000))
        assertEquals(LidMode.PRESENCE, LidCalibration.decide(open, emptyList(), 20_000))
        assertEquals(LidMode.PRESENCE, LidCalibration.decide(open, samples(10_000, 0x31, 0x31), 20_000))
        assertNull(LidCalibration.decide(open, samples(18_000, 0x31, 0x31, 0x31, 0x31), 20_000))
        assertNull(LidCalibration.decide(emptyList(), open, 20_000))
    }

    @Test
    fun scanSlowsDownWhenNotNeeded() {
        fun pace(screen: Boolean, visible: Boolean = false, inCase: Boolean = false, saver: Boolean = true, wear: Boolean = false) =
            scanPace(true, screen, visible, false, inCase, saver, wear)
        assertEquals(ScanPace.FAST, pace(true, visible = true))
        assertEquals(ScanPace.BALANCED, pace(true, inCase = true))
        assertEquals(ScanPace.LOW, pace(true))
        assertEquals(ScanPace.BURST, pace(false))
        assertEquals(ScanPace.LOW, pace(false, wear = true))
        assertEquals(ScanPace.LOW, pace(false, saver = false))
        assertEquals(ScanPace.OFF, scanPace(false, true, true, true, true, true, true))
    }

    @Test
    fun recognizesDeviceKinds() {
        assertEquals(DeviceKind.TWS, Devices.detect("MINIBEST M8 Pro ANC", 0x0404, 0x2720))
        assertEquals(DeviceKind.HEADPHONE, Devices.detect("AirPods", null, 0x0A20))
        assertEquals(DeviceKind.HEADPHONE, Devices.detect("WH-1000XM5", 0x0404, null))
        assertEquals(DeviceKind.HEADPHONE, Devices.detect("Apa saja", 0x0418, null))
        assertEquals(DeviceKind.TWS, Devices.detect("Galaxy Buds2", 0x0418, null))
        assertEquals(DeviceKind.HEADSET, Devices.detect("WI-C100", 0x0404, null))
        val saved = Devices.choose(Devices.choose("", "AA:BB", DeviceKind.HEADPHONE), "CC:DD", DeviceKind.HEADSET)
        assertEquals(DeviceKind.HEADPHONE, Devices.chosen(saved, "AA:BB"))
        assertNull(Devices.chosen(Devices.choose(saved, "AA:BB", null), "AA:BB"))
        assertEquals(DeviceKind.HEADSET, Devices.chosen(Devices.choose(saved, "AA:BB", null), "CC:DD"))
    }

    @Test
    fun cropStaysInsideImage() {
        var box = CropBox(1_600, 900, 1.35f)
        assertEquals(900, box.area().height)
        repeat(20) { box = box.moved(0.4f, -0.3f, 1.2f) }
        repeat(20) { box = box.moved(-0.9f, 0.9f, 0.7f) }
        val area = box.area()
        assertTrue(area.left >= 0 && area.top >= 0)
        assertTrue(area.left + area.width <= 1_600 && area.top + area.height <= 900)
        assertEquals(1.35f, area.width.toFloat() / area.height, 0.02f)
    }

    @Test
    fun translationsFillValues() {
        assertEquals("Sisa 5 mnt", tr("Sisa {0} mnt", 5))
        Lang.words = mapOf("Sisa {0} mnt" to "{0} min left")
        assertEquals("5 min left", tr("Sisa {0} mnt", 5))
        assertEquals("Tidak ada", tr("Tidak ada"))
        Lang.words = emptyMap()
    }

    @Test
    fun loopsRecordingWithoutGap() {
        val source = LoopSource(shortArrayOf(1, 2, 3))
        val buffer = ShortArray(5)
        source.fill(buffer)
        assertEquals(listOf<Short>(1, 2, 3, 1, 2), buffer.toList())
        source.fill(buffer)
        assertEquals(listOf<Short>(3, 1, 2, 3, 1), buffer.toList())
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
        NoiseKind.entries.filter { it.file == null }.forEach { kind ->
            val buffer = ShortArray(44_100)
            NoiseGenerator(kind, kotlin.random.Random(1)).fill(buffer)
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

    @Test
    fun imageFillsBoxAndStaysInside() {
        var place = ImagePlace()
        val start = place.frame(1000, 500, 300f, 300f)
        assertEquals(600f, start.width, 0.1f)
        assertEquals(-150f, start.left, 0.1f)
        repeat(20) { place = place.moved(80f, 80f, 1f, 1000, 500, 300f, 300f) }
        assertEquals(0f, place.frame(1000, 500, 300f, 300f).left, 0.1f)
        place = place.moved(-10_000f, 0f, 2f, 1000, 500, 300f, 300f)
        val end = place.frame(1000, 500, 300f, 300f)
        assertEquals(300f, end.left + end.width, 0.1f)
    }

    @Test
    fun fittedImageIsWhole() {
        val frame = ImagePlace(fit = true).frame(1000, 500, 300f, 300f)
        assertEquals(300f, frame.width, 0.1f)
        assertEquals(75f, frame.top, 0.1f)
        assertEquals(ImagePlace(2f, 0.25f, 1f, true), ImagePlace.decode(ImagePlace(2f, 0.25f, 1f, true).encode()))
        assertEquals(ImagePlace(), ImagePlace.decode("rusak"))
        assertEquals(1f, ImagePlace.decode("0.1,0.5,0.5,0").zoom, 0f)
    }

    @Test
    fun mapTilesCoverScreen() {
        val monas = Mercator.point(-6.1754, 106.8272)
        assertEquals(0.79674, monas.x, 0.0001)
        assertEquals(0.51719, monas.y, 0.0001)
        val tiles = Mercator.visible(monas, 16, 256.0, 1000.0, 800.0)
        assertTrue(tiles.size in 16..30)
        assertEquals(Tile(16, (monas.x * 65536).toInt(), (monas.y * 65536).toInt()), tiles.first())
        assertTrue(Mercator.visible(MapPoint(0.0, 0.0), 3, 256.0, 1000.0, 800.0).all { it.x >= 0 && it.y >= 0 })
    }

    @Test
    fun estimateIgnoresFlapping() {
        val minute = 60_000L
        val flapping = (0..20).map { Sample(it * 2 * minute, if (it % 2 == 0) 100 else 90, null, null) }
        assertNull(HistoryMath.minutesLeft(flapping, 90, HistorySide.LEFT))
        val recharged = listOf(100 to 0, 90 to 30, 80 to 60, 100 to 90, 90 to 120, 80 to 150)
            .map { (value, at) -> Sample(at * minute, value, null, null) }
        assertEquals(240, HistoryMath.minutesLeft(recharged, 80, HistorySide.LEFT))
    }

    private fun energy(samples: List<Short>) = samples.sumOf { it.toDouble() * it } / samples.size

    private fun filtered(input: ShortArray, channels: Int, mode: FocusMode, strength: Int = 100): ShortArray {
        val filter = VoiceFilter(44_100, channels)
        val result = ShortArray(input.size)
        val block = ShortArray(VoiceFilter.HOP * channels)
        for (start in 0..input.size - block.size step block.size) {
            System.arraycopy(input, start, block, 0, block.size)
            filter.process(block, mode, strength)
            System.arraycopy(block, 0, result, start, block.size)
        }
        return result
    }

    @Test
    fun filterKeepsSoundWhenOff() {
        val random = java.util.Random(4)
        val input = ShortArray(44_032 * 2) { (random.nextGaussian() * 2_000).toInt().toShort() }
        val output = filtered(input, 2, FocusMode.VOICE, 0)
        val delay = VoiceFilter.HOP * 2
        for (index in delay * 2 until output.size) {
            assertTrue(kotlin.math.abs(output[index] - input[index - delay]) <= 2)
        }
    }

    @Test
    fun filterSeparatesSpeechFromNoise() {
        val random = java.util.Random(7)
        val rate = 44_100
        val noise = ShortArray(rate * 6) { (random.nextGaussian() * 400).toInt().toShort() }
        val input = ShortArray(noise.size) { index ->
            val time = index.toDouble() / rate
            val talk = time > 3 && (time * 3 % 1.0) < 0.6
            val tone = if (talk) listOf(200, 400, 800, 1_600).sumOf { kotlin.math.sin(2 * Math.PI * it * time) } * 1_500 else 0.0
            (noise[index] + tone).toInt().toShort()
        }
        fun part(source: ShortArray, from: Double, to: Double) = energy(source.slice((from * rate).toInt() until (to * rate).toInt()))
        val voice = filtered(input, 1, FocusMode.VOICE)
        val around = filtered(input, 1, FocusMode.AROUND)
        assertTrue(part(voice, 1.5, 2.9) < part(input, 1.5, 2.9) * 0.1)
        assertTrue(part(voice, 3.0, 6.0) > part(input, 3.0, 6.0) * 0.6)
        assertTrue(part(around, 1.5, 2.9) > part(input, 1.5, 2.9) * 0.5)
        assertTrue(part(around, 3.0, 6.0) < part(input, 3.0, 6.0) * 0.35)
    }

    @Test
    fun stereoIsDetectedAndMade() {
        val random = java.util.Random(2)
        val same = ShortArray(44_100 * 2)
        for (index in 0 until 44_100) {
            val value = (random.nextGaussian() * 900).toInt().toShort()
            same[index * 2] = value
            same[index * 2 + 1] = value
        }
        assertEquals(false, StereoCheck().add(same))
        assertNull(StereoCheck().add(ShortArray(88_200)))
        Widener(44_100).process(same)
        assertEquals(true, StereoCheck().add(same))
    }

    @Test
    fun balanceLowersOnlyOneSide() {
        assertEquals(0f, Balance.left(0), 0f)
        assertEquals(0f, Balance.left(-40), 0f)
        assertEquals(-60f, Balance.right(-100), 0f)
        assertEquals(-6f, Balance.left(50), 0.1f)
    }

    @Test
    fun touchLogMergesVolumeSteps() {
        var log = TouchLog.volume(emptyList(), 50, 56, 1_000)
        log = TouchLog.volume(log, 56, 63, 1_400)
        assertEquals(1, log.size)
        assertEquals(50, log.first().from)
        assertEquals(63, log.first().to)
        log = TouchLog.volume(log, 63, 56, 1_600)
        log = TouchLog.press(log, PodButton.TOGGLE, 1_700)
        log = TouchLog.press(log, PodButton.TOGGLE, 1_800)
        assertEquals(4, log.size)
        assertEquals(4, log.first().id)
        assertEquals(Gesture.TWO, TouchLog.following(setOf(Gesture.ONE), Gesture.ONE))
        assertEquals(Gesture.ONE, TouchLog.following(setOf(Gesture.DOWN), Gesture.DOWN))
        assertNull(TouchLog.following(Gesture.entries.toSet(), Gesture.DOWN))
    }

    @Test
    fun defaultEffectStaysBass() {
        assertEquals("Bass", EqCurve.music[1].name)
    }

    private val setup = SoundSetup(true, List(10) { 3 }, "Pop", 40, 0, 20, 0, 5, "OFF")

    @Test
    fun gameModeRestoresPreviousSound() {
        val start = ModeState(SoundMode.NONE, setup, "", "")
        val game = start.switch(SoundMode.GAME)
        assertEquals(false, game.current.equalizer)
        assertEquals(setup, game.switch(SoundMode.NONE).current)
    }

    @Test
    fun switchingModesKeepsTheOriginalSound() {
        val off = setup.copy(equalizer = false)
        val end = ModeState(SoundMode.NONE, off, "", "").switch(SoundMode.GAME).switch(SoundMode.MUSIC)
        assertEquals(true, end.current.equalizer)
        assertEquals(off, end.switch(SoundMode.NONE).current)
    }

    @Test
    fun editsInMusicModeStayInMusicProfile() {
        val off = setup.copy(equalizer = false)
        val music = ModeState(SoundMode.NONE, off, "", "").switch(SoundMode.MUSIC)
        val edited = music.edited(music.current.copy(bass = 70))
        val again = edited.switch(SoundMode.NONE)
        assertEquals(off, again.current)
        assertEquals(70, again.switch(SoundMode.MUSIC).current.bass)
    }

    @Test
    fun editingSoundEndsGameMode() {
        val game = ModeState(SoundMode.NONE, setup, "", "").switch(SoundMode.GAME)
        assertEquals(SoundMode.NONE, game.edited(game.current.copy(equalizer = true, bass = 10)).mode)
    }

    @Test
    fun headroomFollowsTheBoost() {
        assertEquals(0f, Headroom.decibels(List(10) { -2 }, 0), 0.001f)
        assertEquals(6.9f, Headroom.decibels(List(10) { 9 }, 80), 0.001f)
    }

    @Test
    fun orbitMovesSmoothlyAndNeverBoosts() {
        listOf(Spatial.EIGHT, Spatial.SIXTEEN).forEach { kind ->
            val orbit = Orbit.start(kind)
            val step = 0.05f / orbit.seconds
            var turn = 0f
            while (turn < 1f) {
                assertTrue(orbit.left(turn) <= 0f && orbit.right(turn) <= 0f)
                assertTrue(kotlin.math.abs(orbit.left(turn + step) - orbit.left(turn)) < 1.5f)
                turn += step
            }
        }
    }

    @Test
    fun orbitReachesBothSides() {
        val orbit = Orbit(10, 90, false)
        assertEquals(orbit.left(0f), orbit.right(0f), 0.001f)
        assertTrue(orbit.right(0.25f) - orbit.left(0.25f) > 15f)
        assertTrue(orbit.left(0.75f) - orbit.right(0.75f) > 15f)
        assertTrue(orbit.left(0.5f) < orbit.left(0f))
    }

    @Test
    fun orbitSettingsSurviveStorage() {
        assertEquals(Orbit(4, 55, true), Orbit.decode(Orbit(4, 55, true).encode(), Spatial.EIGHT))
        assertEquals(Orbit.start(Spatial.SIXTEEN), Orbit.decode("", Spatial.SIXTEEN))
        assertEquals(Orbit(20, 10, false), Orbit.decode("99,1,0", Spatial.EIGHT))
    }

    @Test
    fun equalLoudnessFadesAsVolumeRises() {
        val flat = List(10) { 0 }
        assertEquals(flat, EqualLoud.add(flat, 60))
        assertEquals(flat, EqualLoud.add(flat, 100))
        assertEquals(7, EqualLoud.add(flat, 0).first())
        assertTrue(EqualLoud.add(flat, 20).first() > EqualLoud.add(flat, 45).first())
        assertEquals(12, EqualLoud.add(List(10) { 11 }, 0).first())
    }

    @Test
    fun volumeCapOnlyLowers() {
        assertEquals(null, VolumeCap.lowered(15, 15, VolumeCap.OFF))
        assertEquals(9, VolumeCap.lowered(15, 15, 60))
        assertEquals(null, VolumeCap.lowered(9, 15, 60))
        assertEquals(1, VolumeCap.index(15, 1))
    }

    @Test
    fun gameModeStopsSpatialAndRestoresIt() {
        val round = setup.copy(spatial = "EIGHT")
        val game = ModeState(SoundMode.NONE, round, "", "").switch(SoundMode.GAME)
        assertEquals("OFF", game.current.spatial)
        assertEquals(round, game.switch(SoundMode.NONE).current)
    }

    @Test
    fun oldSoundProfilesStillLoad() {
        val old = setup.encode().split("\n").dropLast(1).joinToString("\n")
        assertEquals(setup, SoundSetup.decode(old))
    }

    @Test
    fun lookNamesDoNotReplaceOwnName() {
        assertEquals("AirPods Pro", PodsLook.name("Punyaku", PodsLook.PRO))
        assertEquals("Punyaku", PodsLook.name("Punyaku", PodsLook.ROUND))
        assertEquals("", PodsLook.name("AirPods Max", PodsLook.ROUND))
        assertEquals(PodsLook.MINI, PodsLook.AUTO.real("MiniBest M8"))
        assertEquals(PodsLook.OPEN, PodsLook.OPEN.real("MiniBest M8"))
        assertEquals("", PodsLook.name("AirPods Pro", PodsLook.AUTO))
        assertEquals("Punyaku", PodsLook.name("Punyaku", PodsLook.AUTO))
    }

    @Test
    fun killCheckIgnoresUpdatesAndOldEndings() {
        val update = 1_000_000L
        assertEquals(false, KillCheck.killed(listOf(Ending(update - 50, true)), 1, update, false))
        assertEquals(false, KillCheck.killed(listOf(Ending(update + 60_000, false)), 1, update, false))
        assertEquals(true, KillCheck.killed(listOf(Ending(update + 60_000, true)), 1, update, false))
        assertEquals(false, KillCheck.killed(listOf(Ending(update + 60_000, true)), 0, update, false))
        assertEquals(false, KillCheck.killed(listOf(Ending(update + 60_000, true)), update + 60_000, update, false))
        assertEquals(true, KillCheck.killed(emptyList(), 0, update, true))
    }

    @Test
    fun dockJoinsMenuAndSearchAtTheCorner() {
        val dock = Dock(1080f, 2.625f, 5, false)
        assertEquals(dock.item(4f, 0f), dock.orb(0f).x, 0.5f)
        assertEquals(true, dock.orb(0f).y + dock.orb(0f).tall < dock.bar(0f).y - dock.bar(0f).tall)
        assertEquals(dock.bar(1f).y, dock.orb(1f).y, 0.5f)
        val pair = dock.bar(1f)
        val orb = dock.orb(1f)
        assertEquals(dock.bar(0f).x + dock.bar(0f).wide, pair.x + pair.wide, 0.5f)
        assertEquals(true, orb.x + orb.wide < pair.x + pair.wide && orb.tall < pair.tall)
        assertEquals(2 * pair.x, dock.item(3f, 1f) + orb.x, 0.5f)
        assertEquals(0f, dock.melt(0f), 0.01f)
    }

    @Test
    fun dockMirrorsForRightToLeft() {
        val left = Dock(1080f, 2.625f, 5, false)
        val right = Dock(1080f, 2.625f, 5, true)
        assertEquals(1080f, left.orb(0.3f).x + right.orb(0.3f).x, 0.5f)
        assertEquals(1080f, left.item(1f, 0f) + right.item(1f, 0f), 0.5f)
        assertEquals(-left.steps(50f), right.steps(50f), 0.001f)
    }

    @Test
    fun foldNeedsRealDistanceInOneDirection() {
        val track = FoldTrack(100f)
        assertEquals(null, track.move(-60f))
        assertEquals(null, track.move(20f))
        assertEquals(null, track.move(-60f))
        assertEquals(true, track.move(-60f))
        assertEquals(null, track.move(60f))
        assertEquals(false, track.move(60f))
    }

    @Test
    fun searchRanksTitlesAboveKeywords() {
        val title = Search.score("bass", listOf("Bass tetap terasa saat pelan"), "")
        val word = Search.score("bass", listOf("Equalizer"), "eq bass treble")
        assertEquals(true, title > word && word > 0)
        assertEquals(0, Search.score("bass kucing", listOf("Equalizer"), "eq bass treble"))
        assertEquals(0, Search.score("  ", listOf("Equalizer"), ""))
        assertEquals(true, Search.score("reglages", listOf("Réglages"), "") > 0)
        assertEquals(true, Search.score("タイマー", listOf("スリープタイマー"), "") > 0)
    }

    @Test
    fun searchUnderstandsMeaningAndTypos() {
        assertTrue(Search.score("suara", listOf("Batas volume"), "") > 0)
        assertTrue(Search.score("tombol tws", listOf("Earbud buttons", "Tombol TWS"), "") > 0)
        assertTrue(Search.score("button", listOf("Tombol TWS"), "") > 0)
        assertTrue(Search.score("volme", listOf("Batas volume"), "") > 0)
        assertTrue(Search.score("equalzer", listOf("Equalizer"), "") > 0)
        assertTrue(Search.score("notifiksai", listOf("Notifikasi"), "") > 0)
        assertTrue(Search.score("cara cari tws", listOf("Bunyikan TWS"), "ring hilang") > 0)
        assertEquals(0, Search.score("bas", listOf("Bahasa"), "language"))
        assertEquals(0, Search.score("kucing", listOf("Equalizer"), "eq bass treble"))
    }

    @Test
    fun searchKeepsExactMatchesFirst() {
        val exact = Search.score("suara", listOf("Suara latar"), "")
        val meaning = Search.score("suara", listOf("Batas volume"), "")
        val typo = Search.score("volme", listOf("Batas volume"), "")
        assertTrue(exact > meaning)
        assertTrue(meaning > typo)
    }

    @Test
    fun recentKeepsFiveNewestWithoutRepeats() {
        var saved = ""
        listOf("a", "b", "c", "a", "d", "e", "f").forEach { saved = Recent.add(saved, it) }
        assertEquals(listOf("f", "e", "d", "a", "c"), Recent.list(saved))
        assertEquals(emptyList<String>(), Recent.list(""))
    }

    @Test
    fun reportRespectsSenderChoice() {
        val base = Report(ReportKind.IDEA, " halo ", SenderName.TYPED, "Budi", "a@b.co", null)
        assertTrue("Nama" to "Budi" in base.fields())
        assertTrue("_replyto" to "a@b.co" in base.fields())
        assertTrue("Nama" to "Anonymous" in base.copy(sender = SenderName.ANONYMOUS).fields())
        val none = base.copy(sender = SenderName.NONE, contact = "0812")
        assertTrue(none.fields().none { it.first == "Nama" || it.first == "_replyto" || it.first == "HP" })
        assertEquals(false, Report.ready(ReportKind.IDEA, "  ", SenderName.NONE, ""))
        assertEquals(false, Report.ready(ReportKind.IDEA, "x", SenderName.TYPED, ""))
        assertEquals(true, Report.ready(ReportKind.IDEA, "x", SenderName.NONE, ""))
    }

    @Test
    fun multipartHoldsFieldsAndImages() {
        val text = String(Multipart.body("zz", listOf("Detail" to "é"), listOf(byteArrayOf(65, 66))))
        assertTrue(text.startsWith("--zz\r\nContent-Disposition: form-data; name=\"Detail\"\r\n\r\né\r\n"))
        assertTrue("filename=\"gambar1.jpg\"\r\nContent-Type: image/jpeg\r\n\r\nAB\r\n" in text)
        assertTrue(text.endsWith("--zz--\r\n"))
    }

    @Test
    fun cutoutRemovesPlainBackgroundAndKeepsTheObject() {
        val width = 40
        val height = 30
        val image = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            if (x in 10..19 && y in 5..24) 0xFF202020.toInt() else (0xFFE0E0E0.toInt() + y % 3)
        }
        val clean = Cutout.plain(image, width, height)
        assertEquals(0, clean[0] ushr 24)
        assertEquals(255, clean[15 * width + 15] ushr 24)
        assertEquals(Span(10, 5, 20, 25), Cutout.bounds(clean, width, height))
        assertEquals(false, Cutout.clear(image))
        assertEquals(true, Cutout.clear(clean))
        assertEquals(null, Cutout.bounds(IntArray(9), 3, 3))
    }

    @Test
    fun cutoutFrameKeepsRatioAndContent() {
        val (wide, tall) = Cutout.frame(Span(0, 0, 100, 200), 0.79f)
        assertEquals(0.79f, wide / tall.toFloat(), 0.01f)
        assertTrue(tall >= 200 && wide >= 100)
        val (flat, low) = Cutout.frame(Span(0, 0, 300, 50), 1.25f)
        assertEquals(1.25f, flat / low.toFloat(), 0.01f)
        assertTrue(flat >= 300)
    }

    @Test
    fun cutoutKeepsGrayObjectOnShadedBackground() {
        val width = 120
        val height = 90
        val image = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            val inside = x in 40..79 && y in 20..69
            val tone = if (inside) 205 - (y - 20) else 70 + x / 2 + y / 3
            (255 shl 24) or (tone shl 16) or (tone shl 8) or tone
        }
        val clean = Cutout.plain(image, width, height)
        val kept = (20..69).sumOf { y -> (40..79).count { x -> clean[y * width + x] ushr 24 > 0 } }
        assertTrue(kept > 50 * 40 * 0.95)
        assertEquals(0, clean[45 * width + 10] ushr 24)
        assertEquals(0, clean[80 * width + 110] ushr 24)
    }

    @Test
    fun cutoutWorksAgainOnAFramedPicture() {
        val width = 60
        val height = 60
        val image = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            when {
                y < 6 -> 0
                x in 20..39 && y in 20..49 -> 0xFFF0F0F0.toInt()
                else -> 0xFF405060.toInt()
            }
        }
        val clean = Cutout.plain(image, width, height)
        assertEquals(Span(20, 20, 40, 50), Cutout.bounds(clean, width, height))
    }
}
