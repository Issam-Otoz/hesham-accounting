package com.hesham.pos

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.hesham.pos.core.designsystem.theme.HeshamTheme
import com.hesham.pos.core.locale.LocaleManager
import com.hesham.pos.navigation.AppNavHost
import dagger.hilt.android.AndroidEntryPoint

/**
 * AppCompatActivity (not ComponentActivity) so per-app language switching
 * via AppCompatDelegate works on every supported API level.
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Must run after super.onCreate(): on API 33+, AppCompatDelegate's locale calls
        // are a no-op without an attached Activity, so this can't live in Application.onCreate()
        // or run before super.onCreate(). On first launch this recreates the Activity once.
        LocaleManager.ensureDefault()
        setContent {
            HeshamTheme {
                AppNavHost()
            }
        }
    }
}
