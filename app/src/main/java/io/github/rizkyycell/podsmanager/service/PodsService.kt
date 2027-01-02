package io.github.rizkyycell.podsmanager.service

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.graphics.drawable.IconCompat
import io.github.rizkyycell.podsmanager.MainActivity
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.BatteryTracker
import io.github.rizkyycell.podsmanager.core.BeaconSelector
import io.github.rizkyycell.podsmanager.core.ButtonAction
import io.github.rizkyycell.podsmanager.core.DeviceKind
import io.github.rizkyycell.podsmanager.core.Devices
import io.github.rizkyycell.podsmanager.core.LidCalibration
import io.github.rizkyycell.podsmanager.core.LidMode
import io.github.rizkyycell.podsmanager.core.LidSample
import io.github.rizkyycell.podsmanager.core.PodsReading
import io.github.rizkyycell.podsmanager.core.PopupGate
import io.github.rizkyycell.podsmanager.core.ProximityParser
import io.github.rizkyycell.podsmanager.core.Sample
import io.github.rizkyycell.podsmanager.core.ScanPace
import io.github.rizkyycell.podsmanager.core.VolumeCap
import io.github.rizkyycell.podsmanager.core.scanPace
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.HistoryStore
import io.github.rizkyycell.podsmanager.data.LastPlace
import io.github.rizkyycell.podsmanager.data.MediaHub
import io.github.rizkyycell.podsmanager.data.NoticeStyle
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.ServiceStatus
import io.github.rizkyycell.podsmanager.data.Snapshot
import io.github.rizkyycell.podsmanager.data.StatusIcon
import io.github.rizkyycell.podsmanager.data.ThemeMode
import io.github.rizkyycell.podsmanager.data.WidgetLook
import io.github.rizkyycell.podsmanager.data.WidgetStyle
import io.github.rizkyycell.podsmanager.system.BatteryWidget
import io.github.rizkyycell.podsmanager.system.WidgetPainter
import io.github.rizkyycell.podsmanager.update.Updater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@SuppressLint("MissingPermission")
class PodsService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val selector = BeaconSelector()
    private val tracker = BatteryTracker()
    private val gate = PopupGate()
    private val refreshTask = Runnable { refreshConnection() }
    private val fallbackTask = Runnable {
        val state = PodsRepository.state.value
        if (state.connected && !state.hasPods && state.single != null) automation?.onReading(state)
        tryPopup()
    }
    private val calmTask = Runnable { updateScan() }
    private val silentTask = Runnable { PodsRepository.silent() }
    private val burstTask = Runnable { burst(true) }
    private val burstEnd = Runnable { burst(false) }
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val effects = SoundEffects(::volumePercent) { audio.isMusicActive }
    private val volumeTask = Runnable { onVolume(true) }
    private var lastVolume = -1
    private val link = DirectLink(handler, ::onDirectReading)
    private var linkWanted = false
    private var automation: Automation? = null
    private var listening: ListeningMonitor? = null
    private var adapter: BluetoothAdapter? = null
    private var scanner: PodsScanner? = null
    private var popup: PopupWindow? = null
    private var buttons: ButtonRemap? = null
    private var phonePercent = -1
    private var a2dp: BluetoothProfile? = null
    private var headset: BluetoothProfile? = null
    private var target: BluetoothDevice? = null
    private var connectedAt = 0L
    private var screenOn = true
    private var lastText: String? = null
    private var lastMusic: Triple<String?, Boolean?, Boolean>? = null
    private var lastSummary: String? = null
    private val loggedAt = HashMap<String, Long>()
    private var ready = false
    private var pace = ScanPace.OFF
    private var lastReading: PodsReading? = null
    private var readAt = 0L
    private var inCase = false
    private var plugged = false
    private var wired: String? = null
    private var wiredActive: String? = null
    private var wiredKnown = false
    private val busy: Boolean get() = target != null || wiredActive != null

    private val outputs = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = refreshWired()

        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = refreshWired()
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dp = proxy
                BluetoothProfile.HEADSET -> headset = proxy
            }
            refreshConnection()
            if (!busy) automation?.releaseQuiet()
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dp = null
                BluetoothProfile.HEADSET -> headset = null
            }
            refreshConnection()
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> {
                    screenOn = true
                    updateScan()
                }
                Intent.ACTION_SCREEN_OFF -> {
                    screenOn = false
                    updateScan()
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> onAdapterState(
                    intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR),
                )
                ACTION_BATTERY -> onHeadsetBattery(intent)
                ACTION_VOLUME -> if (intent.getIntExtra(EXTRA_STREAM, AudioManager.STREAM_MUSIC) == AudioManager.STREAM_MUSIC) onVolume()
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION ->
                    effects.openSession(intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0), Prefs.settings.value, busy)
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION ->
                    effects.closeSession(intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0))
                Intent.ACTION_BATTERY_CHANGED -> {
                    plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                    if (plugged && !busy) Updater.auto(this@PodsService)
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 2 + if (plugged) 1 else 0
                    if (level != phonePercent) {
                        phonePercent = level
                        BatteryWidget.refresh(this@PodsService)
                    }
                }
                else -> {
                    refreshConnection()
                    handler.removeCallbacks(refreshTask)
                    handler.postDelayed(refreshTask, SETTLE_DELAY)
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!enterForeground()) {
            stopSelf()
            return
        }
        ready = true
        ServiceStatus.running = true
        Revive.watch(this)
        screenOn = getSystemService(PowerManager::class.java).isInteractive
        popup = PopupWindow(this)
        buttons = ButtonRemap(this, ::onButton)
        MediaHub.start(this)
        automation = Automation(this)
        listening = ListeningMonitor(this, handler)
        adapter = getSystemService(BluetoothManager::class.java)?.adapter
        adapter?.let { scanner = PodsScanner(it, handler, ::onBeacon) }
        registerEvents()
        openProfiles()
        getSystemService(AudioManager::class.java).registerAudioDeviceCallback(outputs, handler)
        scope.launch { PodsRepository.state.collect { onState(it) } }
        scope.launch { PodsRepository.uiVisible.collect { updateScan() } }
        scope.launch {
            Prefs.settings.collect {
                val t0 = System.nanoTime(); gate.cooldown = it.popupCooldown * 1_000L
                refreshConnection()
                target?.let { device -> PodsRepository.kind(kindOf(device, PodsRepository.state.value.model)) }
                effects.apply(it, busy)
                listening?.update(busy)
                onVolume()
                updateButtons()
                lastText = null
                showNotification(PodsRepository.state.value)
                android.util.Log.i("UJI", "kolektor ${(System.nanoTime() - t0) / 1_000_000} ms"); if (it.directLink != linkWanted) {
                    linkWanted = it.directLink
                    updateLink()
                }
            }
        }
        scope.launch {
            MediaHub.now.collect {
                updateButtons()
                val shown = Triple(it?.title, it?.playing, it?.cover != null)
                if (shown != lastMusic) {
                    lastMusic = shown
                    BatteryWidget.refresh(this@PodsService)
                }
            }
        }
        scope.launch { ButtonRemap.testing.collect { updateButtons() } }
        scope.launch { DirectLink.retries.drop(1).collect { updateLink() } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!ready) return START_NOT_STICKY
        enterForeground()
        when (intent?.action) {
            ACTION_POPUP -> if (Access.overlay(this)) popup?.show(PodsRepository.state.value, Prefs.settings.value)
            ACTION_STOP -> {
                Prefs.update { it.copy(monitor = false) }
                Revive.stop(this)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (ready && Prefs.settings.value.monitor) Revive.onSwiped(this)
    }

    override fun onDestroy() {
        scope.cancel()
        handler.removeCallbacksAndMessages(null)
        if (ready) {
            runCatching { unregisterReceiver(receiver) }
            getSystemService(AudioManager::class.java).unregisterAudioDeviceCallback(outputs)
            automation?.releaseQuiet()
            ServiceStatus.running = false
            ServiceStatus.pace = ScanPace.OFF
            scanner?.setMode(null)
            popup?.hide()
            buttons?.close()
            automation?.close()
            effects.close()
            EarTest.stop()
            listening?.close()
            LiveListen.stop()
            AmbientPlayer.stop()
            SleepTimer.cancel()
            link.close()
            FindSound.stop()
            closeProfiles()
            PodsRepository.disconnected()
        }
        super.onDestroy()
    }

    private fun registerEvents() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(ACTION_BATTERY)
            addAction(ACTION_VOLUME)
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    private fun openProfiles() {
        val bluetooth = adapter ?: return
        if (!bluetooth.isEnabled) return
        runCatching {
            if (a2dp == null) bluetooth.getProfileProxy(this, profileListener, BluetoothProfile.A2DP)
            if (headset == null) bluetooth.getProfileProxy(this, profileListener, BluetoothProfile.HEADSET)
        }
    }

    private fun closeProfiles() {
        runCatching {
            a2dp?.let { adapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
            headset?.let { adapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) }
        }
        a2dp = null
        headset = null
    }

    private fun onAdapterState(state: Int) {
        when (state) {
            BluetoothAdapter.STATE_ON -> openProfiles()
            BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_OFF -> {
                scanner?.forget()
                closeProfiles()
            }
        }
        refreshConnection()
    }

    private fun refreshConnection() {
        val devices = listOfNotNull(a2dp, headset)
            .flatMap { proxy -> runCatching { proxy.connectedDevices }.getOrNull().orEmpty() }
            .distinctBy { it.address }
        ServiceStatus.devices = devices.map { Access.displayName(it) }
        val chosen = Prefs.settings.value.deviceAddress
        val next = when {
            chosen != null -> devices.firstOrNull { it.address == chosen }
            else -> devices.firstOrNull { it.address == target?.address } ?: devices.firstOrNull()
        }
        if (next?.address == target?.address) {
            syncWired()
            updateScan()
            return
        }
        val now = SystemClock.elapsedRealtime()
        handler.removeCallbacks(fallbackTask)
        val previous = target
        target = next
        selector.reset()
        tracker.reset()
        loggedAt.clear()
        lastReading = null
        inCase = false
        handler.removeCallbacks(silentTask)
        if (next == null) {
            gate.onDisconnected(now)
            automation?.onDisconnected()
            FindSound.stop()
            AmbientPlayer.stop()
            previous?.let { LastPlace.capture(this, Access.displayName(it)) }
            PodsRepository.disconnected()
            PodsRepository.log("terputus")
        } else {
            connectedAt = now
            wiredActive = null
            gate.onConnected(now, Prefs.settings.value.popupConnect)
            automation?.onConnected()
            val name = Access.displayName(next)
            PodsRepository.connected(next.address, name, kindOf(next, null))
            PodsRepository.log("tersambung ke $name")
            readHeadsetBattery(next)
            LastPlace.capture(this, name)
            handler.postDelayed(fallbackTask, FALLBACK_DELAY)
            handler.removeCallbacks(calmTask)
            handler.postDelayed(calmTask, FAST_PERIOD)
        }
        applyAudio()
        if (next == null) LiveListen.stop()
        syncWired()
        updateLink()
        updateScan()
    }

    private fun volumePercent(): Int =
        audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

    private fun onVolume(force: Boolean = false) {
        if (!busy) return
        val settings = Prefs.settings.value
        val now = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        VolumeCap.lowered(now, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC), settings.volumeLimit)?.let { target ->
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
        }
        val percent = volumePercent()
        if (percent == lastVolume && !force) return
        lastVolume = percent
        if (settings.equalLoud) effects.apply(settings, true)
    }

    private fun applyAudio() {
        effects.apply(Prefs.settings.value, busy)
        handler.removeCallbacks(volumeTask)
        if (busy) handler.postDelayed(volumeTask, ROUTE_DELAY)
        listening?.update(busy)
        updateButtons()
    }

    private fun kindOf(device: BluetoothDevice, model: Int?): DeviceKind =
        Devices.chosen(Prefs.settings.value.kinds, device.address)
            ?: Prefs.settings.value.look.kind
            ?: Devices.detect(Access.displayName(device), runCatching { device.bluetoothClass?.deviceClass }.getOrNull(), model)

    private fun refreshWired() {
        val found = getSystemService(AudioManager::class.java)
            .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.type in WIRED_TYPES || it.type == 2 && Prefs.settings.value.swapSides }
        val name = when {
            found == null -> null
            found.type == AudioDeviceInfo.TYPE_USB_HEADSET -> found.productName?.toString()?.ifBlank { null } ?: DeviceKind.WIRED.label
            else -> DeviceKind.WIRED.label
        }
        val first = !wiredKnown
        wiredKnown = true
        if (name == wired) return
        wired = name
        syncWired(quiet = first)
    }

    private fun syncWired(quiet: Boolean = false) {
        val wanted = if (target == null) wired else null
        if (wanted == wiredActive) return
        wiredActive = wanted
        val now = SystemClock.elapsedRealtime()
        if (wanted != null) {
            PodsRepository.connected(WIRED_ADDRESS, wanted, DeviceKind.WIRED)
            PodsRepository.log("kabel dicolok: $wanted")
            automation?.onConnected()
            automation?.greet(PodsRepository.state.value)
            if (!quiet && Prefs.settings.value.popupConnect) {
                gate.onConnected(now)
                tryPopup()
            }
        } else if (target == null) {
            PodsRepository.disconnected()
            PodsRepository.log("kabel dicabut")
            automation?.onDisconnected()
            gate.onDisconnected(now)
            AmbientPlayer.stop()
            Snapshot.init(this)
        }
        applyAudio()
    }

    private fun updateScan() {
        val enabled = adapter?.isEnabled == true
        val fresh = SystemClock.elapsedRealtime() - connectedAt < FAST_PERIOD
        val settings = Prefs.settings.value
        val next = scanPace(
            active = target != null && enabled,
            screenOn = screenOn,
            visible = PodsRepository.uiVisible.value,
            fresh = fresh,
            inCase = inCase,
            saver = settings.saver,
            needsWear = settings.autoPause && PodsRepository.state.value.earSeen,
        )
        if (next == pace) return
        pace = next
        ServiceStatus.pace = next
        gate.resume()
        handler.removeCallbacks(burstTask)
        handler.removeCallbacks(burstEnd)
        when (next) {
            ScanPace.OFF -> scanner?.setMode(null)
            ScanPace.BURST -> burst(false)
            ScanPace.LOW -> scanner?.setMode(ScanSettings.SCAN_MODE_LOW_POWER)
            ScanPace.BALANCED -> scanner?.setMode(ScanSettings.SCAN_MODE_BALANCED)
            ScanPace.FAST -> scanner?.setMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
        }
    }

    private fun burst(on: Boolean) {
        gate.resume()
        scanner?.setMode(if (on) ScanSettings.SCAN_MODE_BALANCED else null)
        handler.postDelayed(if (on) burstEnd else burstTask, if (on) BURST_TIME else BURST_EVERY)
    }

    private fun onBeacon(address: String, rssi: Int, data: ByteArray) {
        if (target == null) return
        val now = SystemClock.elapsedRealtime()
        ServiceStatus.beaconAt = now
        val reading = ProximityParser.parse(data)?.let { if (Prefs.settings.value.swapSides) it.copy(left = it.right, right = it.left) else it }
        if (reading == null) {
            logBeacon(address, rssi, data, "tak dikenal")
            return
        }
        if (!selector.accept(now, address, reading.model ?: 0, rssi)) {
            if (rssi >= NEARBY_RSSI) logBeacon(address, rssi, data, "lain")
            return
        }
        logBeacon(address, rssi, data, "")
        handler.removeCallbacks(silentTask)
        handler.postDelayed(silentTask, SIGNAL_LIFE)
        val shown = tracker.accept(now, reading)
        if (shown != lastReading || now - readAt >= READ_EVERY) {
            lastReading = shown
            readAt = now
            if (link.hasBattery) {
                PodsRepository.signal(rssi)
            } else {
                PodsRepository.reading(shown, rssi)
                automation?.onReading(PodsRepository.state.value)
            }
            target?.let { device ->
                val kind = kindOf(device, reading.model)
                if (kind != PodsRepository.state.value.kind) PodsRepository.kind(kind)
            }
        }
        reading.lid?.let { ServiceStatus.lid.tryEmit(LidSample(now, it)) }
        val stored = shown.left.inCase || shown.right.inCase
        val mode = Prefs.settings.value.lidMode
        if (gate.onBeacon(now, LidCalibration.open(reading.lid, mode), stored, mode == LidMode.PRESENCE)) {
            ServiceStatus.lidOpen = gate.lidOpen
            PodsRepository.log(if (gate.lidOpen == true) "case dibuka" else "case ditutup")
        }
        if (stored != inCase) {
            inCase = stored
            updateScan()
        }
        if (PodsRepository.state.value.hasData) tryPopup()
    }

    private fun onDirectReading(reading: PodsReading) {
        if (target == null) return
        PodsRepository.reading(reading)
        automation?.onReading(PodsRepository.state.value, confirmed = true)
        tryPopup()
    }

    private fun updateButtons() {
        buttons?.update(Prefs.settings.value, busy, MediaHub.now.value?.playing == true)
    }

    private fun onButton(action: ButtonAction) {
        when (action) {
            ButtonAction.BATTERY -> automation?.speakBattery()
            ButtonAction.POPUP -> if (Access.overlay(this)) popup?.show(PodsRepository.state.value, Prefs.settings.value)
            ButtonAction.AMBIENT -> AmbientPlayer.toggle(this)
            ButtonAction.FIND_PHONE -> Chime.ringPhone(this)
            ButtonAction.ASSISTANT -> runCatching {
                startActivity(Intent(Intent.ACTION_VOICE_COMMAND).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            else -> Unit
        }
    }

    private fun updateLink() {
        val device = target
        if (device != null && Prefs.settings.value.directLink) link.open(device) else link.close()
    }

    private fun logBeacon(address: String, rssi: Int, data: ByteArray, note: String) {
        val hex = data.joinToString("") { "%02X".format(it) }
        val key = address + hex.take(LOGGED_BYTES * 2)
        val now = SystemClock.elapsedRealtime()
        val last = loggedAt[key]
        if (last != null && now - last < LOG_REPEAT) return
        if (loggedAt.size > MAX_LOGGED) loggedAt.clear()
        loggedAt[key] = now
        val source = address.takeLast(5).replace(":", "")
        PodsRepository.log(listOf(source, "$rssi", note, hex).filter { it.isNotEmpty() }.joinToString(" "))
    }

    private fun onHeadsetBattery(intent: Intent) {
        val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        if (device == null || device.address != target?.address) return
        val level = intent.getIntExtra(EXTRA_BATTERY, -1)
        if (level in 0..100) {
            PodsRepository.log("baterai headset $level%")
            PodsRepository.single(level)
            reportSingle()
        }
    }

    private fun readHeadsetBattery(device: BluetoothDevice) {
        val level = runCatching {
            BluetoothDevice::class.java.getMethod("getBatteryLevel").invoke(device) as Int
        }.getOrDefault(-1)
        if (level in 0..100) PodsRepository.single(level)
        reportSingle()
    }

    private fun reportSingle() {
        val state = PodsRepository.state.value
        if (state.kind == DeviceKind.TWS || state.solo?.percent == null) return
        automation?.onReading(state)
        tryPopup()
    }

    private fun tryPopup() {
        val state = PodsRepository.state.value
        if (!state.connected || !state.ready) return
        val settings = Prefs.settings.value
        val rssi = state.rssi
        if (rssi != null && rssi < settings.popupRange.minRssi) return
        val visible = popup?.visible == true
        if (!gate.tryShow(SystemClock.elapsedRealtime(), visible)) return
        if (visible) {
            popup?.renew(settings)
            return
        }
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val allowed = settings.popup && screenOn && (settings.popupLandscape || !landscape)
        if (!allowed || !Access.overlay(this)) return
        val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if (!locked) {
            popup?.show(state, settings)
        } else if (settings.popupLocked) {
            val intent = Intent(this, LockPopupActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            runCatching { startActivity(intent) }
        }
    }

    private fun onState(state: PodsState) {
        showNotification(state)
        val summary = "${state.connected} ${state.shownName} ${state.summary()}"
        if (summary == lastSummary) return
        lastSummary = summary
        Snapshot.save(state)
        if (state.connected && state.hasPods) {
            HistoryStore.add(Sample(System.currentTimeMillis(), state.left.percent, state.right.percent, state.case.percent))
        }
        BatteryWidget.refresh(this)
    }

    private fun enterForeground(): Boolean = runCatching {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(PodsRepository.state.value), type)
    }.isSuccess

    private fun showNotification(state: PodsState) {
        val text = "${state.shownName} ${describe(state)}"
        if (text == lastText) return
        lastText = text
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(state))
    }

    private fun notification(state: PodsState): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, tr("Status TWS"), NotificationManager.IMPORTANCE_LOW)
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_buds)
            .setContentTitle(if (state.connected) state.shownName ?: "TWS" else "Pods Manager Pro")
            .setContentText(describe(state))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
        val percent = state.headline
        val settings = Prefs.settings.value
        when (settings.statusIcon) {
            StatusIcon.BUDS -> Unit
            StatusIcon.CASE -> builder.setSmallIcon(R.drawable.ic_case)
            StatusIcon.HEADSET -> builder.setSmallIcon(R.drawable.ic_headset)
            StatusIcon.PERCENT -> if (state.connected && percent != null) builder.setSmallIcon(numberIcon(percent))
        }
        if (state.connected && state.hasData) {
            when (settings.noticeStyle) {
                NoticeStyle.NORMAL -> Unit
                NoticeStyle.SHORT -> builder.setContentTitle(state.summary()).setContentText(null)
                NoticeStyle.PICTURE -> builder.setStyle(
                    NotificationCompat.BigPictureStyle().bigPicture(noticePicture(state)).setSummaryText(state.summary()),
                )
            }
        }
        if (state.connected && state.ready) builder.addAction(0, tr("Popup"), command(ACTION_POPUP, 1))
        builder.addAction(0, tr("Berhenti"), command(ACTION_STOP, 2))
        return builder.build()
    }

    private fun noticePicture(state: PodsState): Bitmap {
        val look = WidgetLook(WidgetStyle.PICTURE, theme = ThemeMode.DARK)
        return WidgetPainter(this, look, state, null).paint(360, 160, 2.2f)
    }

    private fun command(action: String, code: Int): PendingIntent = PendingIntent.getService(
        this,
        code,
        Intent(this, PodsService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun numberIcon(value: Int): IconCompat {
        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            textSize = if (value == 100) 52f else 72f
        }
        val middle = size / 2f - (paint.ascent() + paint.descent()) / 2f
        Canvas(bitmap).drawText("$value", size / 2f, middle, paint)
        return IconCompat.createWithBitmap(bitmap)
    }

    private fun describe(state: PodsState): String = when {
        !state.connected -> tr("Menunggu TWS tersambung")
        state.wired -> tr("Tersambung")
        state.hasData -> state.summary()
        else -> tr("Tersambung, menunggu data baterai")
    }

    companion object {
        private const val CHANNEL_ID = "status"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_POPUP = "popup"
        private const val ACTION_STOP = "stop"
        private const val ACTION_BATTERY = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BATTERY = "android.bluetooth.device.extra.BATTERY_LEVEL"
        private const val ACTION_VOLUME = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_STREAM = "android.media.EXTRA_VOLUME_STREAM_TYPE"
        private const val ROUTE_DELAY = 2_500L
        private const val SETTLE_DELAY = 800L
        private const val FALLBACK_DELAY = 6_000L
        private const val FAST_PERIOD = 30_000L
        private const val LOGGED_BYTES = 9
        private const val MAX_LOGGED = 60
        private const val LOG_REPEAT = 60_000L
        private const val NEARBY_RSSI = -65
        private const val WIRED_ADDRESS = "wired"
        private const val SIGNAL_LIFE = 12_000L
        private const val READ_EVERY = 900L
        private const val BURST_TIME = 12_000L
        private const val BURST_EVERY = 6 * 60_000L
        private val WIRED_TYPES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
        )

        fun popup(context: Context) {
            if (!Prefs.settings.value.monitor || !Access.bluetooth(context)) return
            val intent = Intent(context, PodsService::class.java).setAction(ACTION_POPUP)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun sync(context: Context) {
            val intent = Intent(context, PodsService::class.java)
            if (Prefs.settings.value.monitor && Access.bluetooth(context)) {
                runCatching { ContextCompat.startForegroundService(context, intent) }
                    .onFailure { PodsRepository.log("layanan gagal jalan: ${it.message}") }
            } else {
                Revive.stop(context)
                context.stopService(intent)
            }
        }
    }
}
