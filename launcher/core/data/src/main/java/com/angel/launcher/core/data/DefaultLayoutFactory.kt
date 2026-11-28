package com.angel.launcher.core.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import com.angel.launcher.core.model.AppInfo
import com.angel.launcher.core.model.AppItem
import com.angel.launcher.core.model.HomeItem
import com.angel.launcher.core.model.HomeLayout
import com.angel.launcher.core.model.LayoutEngine
import com.angel.launcher.core.model.newId

/** Crea el diseño inicial la primera vez (dock con apps básicas + una primera página con apps comunes). */
class DefaultLayoutFactory(private val context: Context) {

    fun create(apps: List<AppInfo>, cols: Int, rows: Int, dockSlots: Int): HomeLayout {
        val main = apps.filter { !it.isWorkProfile }
        val used = mutableSetOf<String>()

        fun firstOfPackage(pkg: String?): AppInfo? {
            if (pkg == null || pkg == "android") return null
            return main.firstOrNull { it.packageName == pkg && it.key !in used }
        }

        val pm = context.packageManager
        fun resolve(intent: Intent): String? =
            runCatching { pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName }.getOrNull()

        val dockCandidates = listOf(
            resolve(Intent(Intent.ACTION_DIAL)),
            resolve(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))),
            resolve(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))),
            resolve(Intent(MediaStore.ACTION_IMAGE_CAPTURE)),
        )
        val dock = MutableList<HomeItem?>(dockSlots) { null }
        var slot = 0
        for (pkg in dockCandidates) {
            if (slot >= dockSlots) break
            val app = firstOfPackage(pkg) ?: continue
            used += app.key
            dock[slot++] = AppItem(newId(), app.key)
        }

        val preferred = listOf(
            resolve(Intent(Settings.ACTION_SETTINGS)),
            "com.android.vending",
            "com.google.android.apps.photos",
            "com.google.android.apps.maps",
            "com.google.android.youtube",
            "com.google.android.gm",
            "com.google.android.deskclock",
            "com.google.android.calculator",
            "com.google.android.contacts",
            "com.google.android.apps.nbu.files",
        )
        val picks = mutableListOf<AppInfo>()
        for (pkg in preferred) {
            val app = firstOfPackage(pkg) ?: continue
            if (app.key in used) continue
            used += app.key
            picks += app
        }
        for (app in main) {
            if (picks.size >= 10) break
            if (app.key in used) continue
            used += app.key
            picks += app
        }

        var layout = HomeLayout(LayoutEngine.emptyLayout(dockSlots).pages, dock)
        picks.forEach { layout = LayoutEngine.addToHome(layout, AppItem(newId(), it.key), cols, rows, 0) }
        return layout
    }
}
