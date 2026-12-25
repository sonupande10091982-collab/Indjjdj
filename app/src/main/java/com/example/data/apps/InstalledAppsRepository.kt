package com.example.data.apps

import android.content.Context
import android.content.Intent
import com.example.data.model.InstalledTvApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Queries real installed Android TV (Leanback) and standard launcher apps so DeskOS TV
 * can function as a genuine Android TV desktop launcher.
 */
class InstalledAppsRepository(private val context: Context) {

    suspend fun loadLaunchableApps(): List<InstalledTvApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val map = linkedMapOf<String, InstalledTvApp>()

        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        pm.queryIntentActivities(leanbackIntent, 0).forEach { info ->
            val pkg = info.activityInfo.packageName
            if (pkg != selfPkg) {
                map[pkg] = InstalledTvApp(
                    packageName = pkg,
                    label = info.loadLabel(pm).toString(),
                    icon = runCatching { info.loadIcon(pm) }.getOrNull(),
                    isLeanback = true,
                )
            }
        }

        val stdIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(stdIntent, 0).forEach { info ->
            val pkg = info.activityInfo.packageName
            if (pkg != selfPkg && !map.containsKey(pkg)) {
                map[pkg] = InstalledTvApp(
                    packageName = pkg,
                    label = info.loadLabel(pm).toString(),
                    icon = runCatching { info.loadIcon(pm) }.getOrNull(),
                    isLeanback = false,
                )
            }
        }

        map.values.sortedWith(compareBy({ !it.isLeanback }, { it.label.lowercase() }))
    }

    fun launchApp(packageName: String): Boolean {
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: pm.getLaunchIntentForPackage(packageName)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
