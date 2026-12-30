package io.github.rizkyycell.podsmanager.service

import android.app.Notification
import android.os.PowerManager
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import io.github.rizkyycell.podsmanager.core.AnnouncePolicy
import io.github.rizkyycell.podsmanager.data.Apps
import io.github.rizkyycell.podsmanager.data.MediaHub
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs

class NotificationReader : NotificationListenerService() {
    private val policy = AnnouncePolicy()
    private var announcer: Announcer? = null

    override fun onNotificationPosted(posted: StatusBarNotification) {
        val settings = Prefs.settings.value
        if (!settings.announceApps && !settings.announceCalls) return
        if (posted.packageName == packageName || !PodsRepository.state.value.connected) return
        val call = posted.notification.category == Notification.CATEGORY_CALL
        if (!call && settings.announceScreenOff && getSystemService(PowerManager::class.java).isInteractive) return
        if (posted.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val text = policy.text(
            now = SystemClock.elapsedRealtime(),
            app = posted.packageName,
            label = Apps.label(this, posted.packageName),
            isCall = call,
            chosen = if (settings.announceApps) settings.announcePackages else emptySet(),
            calls = settings.announceCalls,
            ongoing = posted.isOngoing,
            content = if (settings.announceContent) content(posted.notification) else null,
        ) ?: return
        (announcer ?: Announcer(this).also { announcer = it }).say(text)
    }

    private fun content(notification: Notification): String = listOfNotNull(
        notification.extras.getCharSequence(Notification.EXTRA_TITLE),
        notification.extras.getCharSequence(Notification.EXTRA_TEXT),
    ).joinToString(". ")

    override fun onListenerConnected() = MediaHub.start(this)

    override fun onListenerDisconnected() = MediaHub.stop()

    override fun onDestroy() {
        announcer?.close()
        super.onDestroy()
    }
}
