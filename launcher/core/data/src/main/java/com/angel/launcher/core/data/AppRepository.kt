package com.angel.launcher.core.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.LruCache
import com.angel.launcher.core.model.AppIconSource
import com.angel.launcher.core.model.AppInfo
import com.angel.launcher.core.model.AppKeys
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator

/**
 * Consulta las apps instaladas con [LauncherApps] (la API oficial para launchers: no requiere
 * permisos especiales), las abre y renderiza sus iconos.
 */
class AppRepository(
    private val context: Context,
    private val scope: CoroutineScope,
) : AppIconSource {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _removedPackages = MutableSharedFlow<String>(extraBufferCapacity = 32)
    /** Paquetes desinstalados del perfil principal (para limpiar la pantalla de inicio). */
    val removedPackages: SharedFlow<String> = _removedPackages.asSharedFlow()

    @Volatile
    private var activities: Map<String, LauncherActivityInfo> = emptyMap()
    private val iconCache = LruCache<String, Bitmap>(400)

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            if (user == Process.myUserHandle()) _removedPackages.tryEmit(packageName)
            refresh()
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) = refresh()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refresh()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
    }

    fun start() {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        refresh()
    }

    fun refresh() {
        scope.launch(Dispatchers.Default) { reload() }
    }

    @Synchronized
    private fun reload() {
        val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
        val me = Process.myUserHandle()
        val found = LinkedHashMap<String, Pair<AppInfo, LauncherActivityInfo>>()
        for (user in launcherApps.profiles) {
            val serial = userManager.getSerialNumberForUser(user)
            val isWork = user != me
            for (info in launcherApps.getActivityList(null, user)) {
                val component = info.componentName
                if (component.packageName == context.packageName) continue
                val key = AppKeys.make(serial, component.packageName, component.className)
                val app = AppInfo(key, component.packageName, component.className, info.label.toString(), serial, isWork)
                found[key] = app to info
            }
        }
        val sorted = found.values.sortedWith { a, b -> collator.compare(a.first.label, b.first.label) }
        activities = sorted.associate { it.first.key to it.second }
        iconCache.evictAll()
        _apps.value = sorted.map { it.first }
    }

    fun launch(key: String, sourceBounds: Rect?): Boolean {
        val info = activities[key] ?: return false
        return runCatching {
            launcherApps.startMainActivity(info.componentName, info.user, sourceBounds, null)
        }.isSuccess
    }

    fun openAppInfo(key: String, sourceBounds: Rect?) {
        val info = activities[key] ?: return
        runCatching { launcherApps.startAppDetailsActivity(info.componentName, info.user, sourceBounds, null) }
    }

    fun uninstall(key: String) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:" + AppKeys.packageOf(key)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun componentOf(key: String): ComponentName? = activities[key]?.componentName

    override fun cached(key: String): Bitmap? = iconCache.get(key)

    override suspend fun load(key: String): Bitmap? {
        iconCache.get(key)?.let { return it }
        return withContext(Dispatchers.Default) {
            val info = activities[key] ?: return@withContext null
            val bitmap = runCatching { IconRenderer.render(info.getIcon(0), ICON_SIZE) }.getOrNull()
            if (bitmap != null) iconCache.put(key, bitmap)
            bitmap
        }
    }

    private companion object {
        const val ICON_SIZE = 160
    }
}
