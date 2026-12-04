package com.mystore.manager

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystore.manager.data.datastore.AppSettings
import com.mystore.manager.data.datastore.SettingsDataStore
import com.mystore.manager.data.datastore.ThemeMode
import com.mystore.manager.notifications.NotificationHelper
import com.mystore.manager.notifications.WorkScheduler
import com.mystore.manager.ui.navigation.AppNavHost
import com.mystore.manager.ui.screens.lock.LockScreen
import com.mystore.manager.ui.theme.StoreManagerTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var settingsDataStore: SettingsDataStore

    @Inject
    lateinit var notificationHelper: NotificationHelper

    @Inject
    lateinit var workScheduler: WorkScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        notificationHelper.ensureChannelsCreated()
        workScheduler.scheduleAll()

        setContent {
            val loadedSettings by settingsDataStore.settingsFlow
                .collectAsStateWithLifecycle(initialValue = null)

            var isUnlocked by rememberSaveable { mutableStateOf(false) }
            var lockCheckedOnLaunch by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(loadedSettings) {
                val s = loadedSettings
                if (s != null && !lockCheckedOnLaunch) {
                    if (!s.isAppLockEnabled) {
                        isUnlocked = true
                    }
                    lockCheckedOnLaunch = true
                }
            }

            val effectiveSettings = loadedSettings ?: AppSettings()
            val darkTheme = when (effectiveSettings.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                else -> isSystemInDarkTheme()
            }

            StoreManagerTheme(darkTheme = darkTheme) {
                if (loadedSettings == null || !lockCheckedOnLaunch) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.fillMaxSize())
                    }
                } else if (!isUnlocked) {
                    LockScreen(onUnlocked = { isUnlocked = true })
                } else {
                    AppNavHost()
                }
            }
        }
    }
}
