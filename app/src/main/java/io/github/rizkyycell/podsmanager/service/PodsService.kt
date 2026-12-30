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
import io.github.rizkyycell.podsmanager.core.PodsReading
import io.github.rizkyycell.podsmanager.core.PopupGate
import io.github.rizkyycell.podsmanager.core.ProximityParser
import io.github.rizkyycell.podsmanager.core.Sample
import io.github.rizkyycell.podsmanager.data.Access
import io.github.rizkyycell.podsmanager.data.HistoryStore
import io.github.rizkyycell.podsmanager.data.LastPlace
import io.github.rizkyycell.podsmanager.data.MediaHub
import io.github.rizkyycell.podsmanager.data.NoticeStyle
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Snapshot
import io.github.rizkyycell.podsmanager.data.StatusIcon
import io.github.rizkyycell.podsmanager.data.ThemeMode
import io.github.rizkyycell.podsmanager.data.WidgetLook
import io.github.rizkyycell.podsmanager.data.WidgetStyle
import io.github.rizkyycell.podsmanager.system.BatteryWidget
import io.github.rizkyycell.podsmanager.system.WidgetPainter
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
    private val fallbackTask = Runnable { tryPopup() }
    private val calmTask = Runnable { updateScan() }
    private val effects = SoundEffects()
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

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dp = proxy
                BluetoothProfile.HEADSET -> headset = proxy
            }
            refreshConnection()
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
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 2 +
                        if (intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0) 1 else 0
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
        scope.launch { PodsRepository.state.collect { onState(it) } }
        scope.launch { PodsRepository.uiVisible.collect { updateScan() } }
        scope.launch {
            Prefs.settings.collect {
                gate.cooldown = it.popupCooldown * 1_000L
                refreshConnection()
                effects.apply(it, target != null)
                listening?.update(target != null)
                updateButtons()
                lastText = null
                showNotification(PodsRepository.state.value)
                if (it.directLink != linkWanted) {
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
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        handler.removeCallbacksAndMessages(null)
        if (ready) {
            runCatching { unregisterReceiver(receiver) }
            scanner?.setMode(null)
            popup?.hide()
            buttons?.close()
            automation?.close()
            effects.release()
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
        val chosen = Prefs.settings.value.deviceAddress
        val next = when {
            chosen != null -> devices.firstOrNull { it.address == chosen }
            else -> devices.firstOrNull { it.address == target?.address } ?: devices.firstOrNull()
        }
        if (next?.address == target?.address) {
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
        if (next == null) {
            gate.onDisconnected(now)
            automation?.onDisconnected()
            FindSound.stop()
            previous?.let { LastPlace.capture(this, Access.displayName(it)) }
            PodsRepository.disconnected()
            PodsRepository.log("terputus")
            popup?.hide()
        } else {
            connectedAt = now
            gate.onConnected(now, Prefs.settings.value.popupConnect)
            automation?.onConnected()
            val name = Access.displayName(next)
            PodsRepository.connected(next.address, name)
            PodsRepository.log("tersambung ke $name")
            readHeadsetBattery(next)
            LastPlace.capture(this, name)
            handler.postDelayed(fallbackTask, FALLBACK_DELAY)
            handler.removeCallbacks(calmTask)
            handler.postDelayed(calmTask, FAST_PERIOD)
        }
        effects.apply(Prefs.settings.value, next != null)
        listening?.update(next != null)
        updateButtons()
        if (next == null) LiveListen.stop()
        updateLink()
        updateScan()
    }

    private fun updateScan() {
        val enabled = adapter?.isEnabled == true
        val fresh = SystemClock.elapsedRealtime() - connectedAt < FAST_PERIOD
        scanner?.setMode(
            when {
                target == null || !enabled -> null
                screenOn && (PodsRepository.uiVisible.value || fresh) -> ScanSettings.SCAN_MODE_LOW_LATENCY
                screenOn -> ScanSettings.SCAN_MODE_BALANCED
                else -> ScanSettings.SCAN_MODE_LOW_POWER
            },
        )
    }

    private fun onBeacon(address: String, rssi: Int, data: ByteArray) {
        if (target == null) return
        val now = SystemClock.elapsedRealtime()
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
        if (link.hasBattery) {
            PodsRepository.signal(rssi)
        } else {
            PodsRepository.reading(tracker.accept(now, reading), rssi)
            automation?.onReading(PodsRepository.state.value)
        }
        gate.onLid(now, reading.lidOpen)
        if (PodsRepository.state.value.hasPods) tryPopup()
    }

    private fun onDirectReading(reading: PodsReading) {
        if (target == null) return
        PodsRepository.reading(reading)
        automation?.onReading(PodsRepository.state.value, confirmed = true)
        tryPopup()
    }

    private fun updateButtons() {
        buttons?.update(Prefs.settings.value, target != null, MediaHub.now.value?.playing == true)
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
        }
    }

    private fun readHeadsetBattery(device: BluetoothDevice) {
        val level = runCatching {
            BluetoothDevice::class.java.getMethod("getBatteryLevel").invoke(device) as Int
        }.getOrDefault(-1)
        if (level in 0..100) PodsRepository.single(level)
    }

    private fun tryPopup() {
        val state = PodsRepository.state.value
        if (!state.connected || !state.hasData) return
        val settings = Prefs.settings.value
        val rssi = state.rssi
        if (rssi != null && rssi < settings.popupRange.minRssi) return
        if (!gate.tryShow(SystemClock.elapsedRealtime())) return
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
        val channel = NotificationChannel(CHANNEL_ID, "Status TWS", NotificationManager.IMPORTANCE_LOW)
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
        if (state.connected && state.hasData) builder.addAction(0, "Popup", command(ACTION_POPUP, 1))
        builder.addAction(0, "Berhenti", command(ACTION_STOP, 2))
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
        !state.connected -> "Menunggu TWS tersambung"
        state.hasData -> state.summary()
        else -> "Tersambung, menunggu data baterai"
    }

    companion object {
        private const val CHANNEL_ID = "status"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_POPUP = "popup"
        private const val ACTION_STOP = "stop"
        private const val ACTION_BATTERY = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BATTERY = "android.bluetooth.device.extra.BATTERY_LEVEL"
        private const val SETTLE_DELAY = 800L
        private const val FALLBACK_DELAY = 6_000L
        private const val FAST_PERIOD = 30_000L
        private const val LOGGED_BYTES = 9
        private const val MAX_LOGGED = 60
        private const val LOG_REPEAT = 60_000L
        private const val NEARBY_RSSI = -65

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
                context.stopService(intent)
            }
        }
    }
}
