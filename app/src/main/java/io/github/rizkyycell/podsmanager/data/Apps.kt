package io.github.rizkyycell.podsmanager.data

import android.content.Context
import android.content.Intent

object Apps {
    fun launchable(context: Context): List<Pair<String, String>> {
        val manager = context.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return manager.queryIntentActivities(query, 0)
            .map { it.activityInfo.packageName to it.loadLabel(manager).toString() }
            .filter { it.first != context.packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }

    fun label(context: Context, name: String): String = runCatching {
        val manager = context.packageManager
        manager.getApplicationLabel(manager.getApplicationInfo(name, 0)).toString()
    }.getOrDefault(name)
}
