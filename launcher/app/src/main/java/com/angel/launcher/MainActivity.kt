package com.angel.launcher

import android.app.role.RoleManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.angel.launcher.feature.home.HomeViewModel
import com.angel.launcher.feature.widgets.WidgetAddFlow

class MainActivity : ComponentActivity(), PlatformActions {

    private val graph get() = (application as LauncherApp).graph

    private val viewModel: HomeViewModel by viewModels {
        HomeViewModel.Factory(
            apps = graph.appRepository,
            layouts = graph.layoutRepository,
            settings = graph.settingsRepository,
            defaults = graph.defaultLayoutFactory,
            backgrounds = graph.backgroundStore,
            releaseWidget = { id -> graph.widgetHost.release(id) },
        )
    }

    private val defaultHomeState = mutableStateOf(false)
    override val isDefaultHome: State<Boolean> get() = defaultHomeState

    private lateinit var widgetFlow: WidgetAddFlow

    private val bindLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            widgetFlow.onBindResult(result.resultCode == RESULT_OK)
        }

    private val roleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshDefaultHome()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        widgetFlow = WidgetAddFlow(
            activity = this,
            controller = graph.widgetHost,
            launchBind = { intent -> bindLauncher.launch(intent) },
            onAdded = { id, provider, spanX, spanY -> viewModel.addWidget(id, provider, spanX, spanY) },
        )
        setContent {
            LauncherRoot(
                vm = viewModel,
                widgetHost = graph.widgetHost,
                iconSource = graph.appRepository,
                platform = this,
            )
        }
    }

    override fun onStart() {
        super.onStart()
        graph.widgetHost.start()
    }

    override fun onResume() {
        super.onResume()
        refreshDefaultHome()
    }

    override fun onStop() {
        graph.widgetHost.stop()
        viewModel.flush()
        super.onStop()
    }

    /** Pulsar el botón Inicio estando en el launcher: cierra capas o vuelve a la primera página. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.onHomePressed()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        widgetFlow.onConfigureResult(requestCode, resultCode == RESULT_OK)
    }

    private fun refreshDefaultHome() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        defaultHomeState.value = resolved?.activityInfo?.packageName == packageName
    }

    // ---- PlatformActions --------------------------------------------------------------------

    override fun startWidgetAdd(info: AppWidgetProviderInfo, spanX: Int, spanY: Int) {
        widgetFlow.start(info, spanX, spanY)
    }

    override fun openSystemWallpaper() {
        runCatching {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Fondo de pantalla"))
        }
    }

    override fun requestDefaultHome() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = getSystemService(RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
                roleLauncher.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
                return
            }
        }
        val opened = runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }.isSuccess
        if (!opened) runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
    }
}
