package kr.lonelydev.notificationmanager.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import kr.lonelydev.notificationmanager.R
import kr.lonelydev.notificationmanager.shizuku.ShizukuManager
import kr.lonelydev.notificationmanager.ui.theme.AppTheme
import kr.lonelydev.notificationmanager.ui.viewmodel.AppListViewModel

class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                val windowSizeClass = calculateWindowSizeClass(this)
                val viewModel: AppListViewModel = viewModel()
                var showLog by rememberSaveable { mutableStateOf(false) }

                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

                if (showLog) {
                    BackHandler { showLog = false }
                    LogScreen(onBack = { showLog = false })
                } else {
                    AppListScreen(
                        viewModel = viewModel,
                        widthSizeClass = windowSizeClass.widthSizeClass,
                        onOpenLog = { showLog = true },
                        onOpenAppNotificationSettings = { app -> openAppNotificationSettings(app.packageName) },
                        onInstallShizuku = ::openShizukuInstallPage,
                        onOpenShizuku = ::openShizukuApp,
                    )
                }
            }
        }
    }

    private fun openAppNotificationSettings(packageName: String) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        if (!tryStart(intent)) {
            // 대체: 앱 정보 화면
            tryStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    private fun openShizukuInstallPage() {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${ShizukuManager.SHIZUKU_PACKAGE}"))
        if (!tryStart(market)) {
            tryStart(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
        }
    }

    private fun openShizukuApp() {
        val launch = packageManager.getLaunchIntentForPackage(ShizukuManager.SHIZUKU_PACKAGE)
        if (launch == null || !tryStart(launch)) {
            Toast.makeText(this, R.string.open_settings_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun tryStart(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
