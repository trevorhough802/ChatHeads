package app.chatheads.data

import android.content.Context
import android.content.pm.ApplicationInfo
import java.util.concurrent.ConcurrentHashMap

data class InstalledApp(val packageName: String, val label: String, val isSystem: Boolean)

object InstalledApps {
    /**
     * App labels by package. Looking a label up is a PackageManager IPC, and it was happening for every
     * captured notification and on every recomposition of the activity log, so remember them for the
     * life of the process. [load] refreshes the whole map, which picks up renamed or updated apps.
     */
    private val labels = ConcurrentHashMap<String, String>()

    fun load(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val apps = pm.getInstalledApplications(0)
        return apps.map { info ->
            InstalledApp(
                packageName = info.packageName,
                label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName),
                isSystem = info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0,
            )
        }.also { list -> list.forEach { labels[it.packageName] = it.label } }
            .sortedWith(compareBy({ it.isSystem }, { it.label.lowercase() }))
    }

    fun label(context: Context, pkg: String): String {
        labels[pkg]?.let { return it }
        return runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.onSuccess { labels[pkg] = it }.getOrDefault(pkg) // don't cache the fallback: the app may not be installed yet
    }
}
