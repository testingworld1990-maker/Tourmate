package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.configureAppCheck
import com.example.data.preferences.ThemeModePref
import com.example.platform.VoiceAssistantManager
import com.example.ui.navigation.TourMateAppRoot
import com.example.ui.theme.TourMateTheme
import com.example.ui.viewmodel.TourMateMainViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var voiceManager: VoiceAssistantManager

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Safe Firebase App Check initialization; app runs offline if google-services.json is absent
        try {
            configureAppCheck(this, intent)
        } catch (_: Throwable) {
            // Offline/local fallback mode active
        }

        enableEdgeToEdge()

        setContent {
            val widthSizeClass = calculateWindowSizeClass(this).widthSizeClass
            val mainViewModel: TourMateMainViewModel = hiltViewModel()
            val prefs by mainViewModel.localPrefs.collectAsStateWithLifecycle()

            val darkTheme = when (prefs.themeMode) {
                ThemeModePref.SYSTEM -> isSystemInDarkTheme()
                ThemeModePref.LIGHT -> false
                ThemeModePref.DARK -> true
            }

            TourMateTheme(
                darkTheme = darkTheme,
                dynamicColor = prefs.dynamicColorEnabled,
                largeTextMode = prefs.largeTextMode
            ) {
                TourMateAppRoot(
                    widthSizeClass = widthSizeClass,
                    mainViewModel = mainViewModel,
                    voiceManager = voiceManager
                )
            }
        }
    }
}
