package io.github.rizkyycell.podsmanager.service

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.ApplicationExitInfo
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import io.github.rizkyycell.podsmanager.core.Ending
import io.github.rizkyycell.podsmanager.core.KillCheck
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.ServiceStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object Revive {
    const val ACTION = "io.github.rizkyycell.podsmanager.REVIVE"
    private const val JOB = 71
    private const val PERIOD = 15 * 60_000L
    private const val SAFE_AFTER = 15_000L
    private val handler = Handler(Looper.getMainLooper())
    private val state = MutableStateFlow(false)
    val killed: StateFlow<Boolean> = state.asStateFlow()

    fun init(context: Context) {
        val store = store(context)
        val swiped = store.getBoolean("swiped", false)
        val seen = store.getLong("seenAt", 0L)
        val updated = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }.getOrDefault(0L)
        val fresh = KillCheck.killed(endings(context), seen, updated, swiped)
        state.value = store.getBoolean("killed", false) || fresh
        store.edit()
            .putBoolean("swiped", false)
            .putBoolean("killed", state.value)
            .putLong("seenAt", System.currentTimeMillis())
            .apply()
        if (fresh) PodsRepository.log("aplikasi sempat dimatikan HP")
    }

    fun forget(context: Context) {
        state.value = false
        store(context).edit().putBoolean("killed", false).apply()
    }

    fun onSwiped(context: Context) {
        store(context).edit().putBoolean("swiped", true).commit()
        handler.postDelayed({ store(context).edit().putBoolean("swiped", false).apply() }, SAFE_AFTER)
        val alarms = context.getSystemService(AlarmManager::class.java)
        listOf(5_000L, 60_000L).forEachIndexed { index, wait ->
            val intent = Intent(context, StartReceiver::class.java).setAction(ACTION)
            val target = PendingIntent.getBroadcast(context, JOB + index, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            runCatching {
                alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + wait, target)
            }
        }
    }

    fun watch(context: Context) {
        val jobs = context.getSystemService(JobScheduler::class.java)
        if (jobs.getPendingJob(JOB) != null) return
        val job = JobInfo.Builder(JOB, ComponentName(context, ReviveJob::class.java))
            .setPeriodic(PERIOD)
            .setPersisted(true)
            .build()
        runCatching { jobs.schedule(job) }
    }

    fun stop(context: Context) = context.getSystemService(JobScheduler::class.java).cancel(JOB)

    private fun endings(context: Context): List<Ending> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        return runCatching {
            context.getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(context.packageName, 0, 5)
                .map { Ending(it.timestamp, it.reason == ApplicationExitInfo.REASON_USER_REQUESTED) }
        }.getOrDefault(emptyList())
    }

    private fun store(context: Context): SharedPreferences = context.getSharedPreferences("revive", Context.MODE_PRIVATE)
}

class ReviveJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        if (!ServiceStatus.running) PodsService.sync(this)
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}
