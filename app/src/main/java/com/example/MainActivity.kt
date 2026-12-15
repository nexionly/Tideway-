package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.TidewayApp
import com.example.ui.theme.TidewayTheme
import com.example.ui.viewmodel.AppContainer
import com.example.ui.viewmodel.TidewayViewModel
import com.example.util.MarineLocation
import com.example.util.ThemePreference
import com.example.widget.TidewayWidgetUpdater

data class WidgetLaunchTarget(
    val route: String,
    val location: MarineLocation? = null,
    val nonce: Long = System.nanoTime(),
)

class MainActivity : ComponentActivity() {
    private val appContainer: AppContainer by lazy { AppContainer(applicationContext) }
    private val widgetLaunchTarget = mutableStateOf<WidgetLaunchTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleWidgetIntent(intent)
        enableEdgeToEdge()
        setContent {
            val viewModel: TidewayViewModel = viewModel(
                factory = TidewayViewModel.Factory(appContainer),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (uiState.preferences.themePreference) {
                ThemePreference.SYSTEM -> systemDark
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            DisposableEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        )
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        )
                    },
                )
                onDispose {}
            }

            TidewayTheme(darkTheme = useDarkTheme) {
                TidewayApp(
                    viewModel = viewModel,
                    widgetLaunchTarget = widgetLaunchTarget.value,
                    onConsumeWidgetLaunch = { widgetLaunchTarget.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        val route = intent?.getStringExtra(TidewayWidgetUpdater.EXTRA_WIDGET_ROUTE) ?: return
        val encodedLoc = intent.getStringExtra(TidewayWidgetUpdater.EXTRA_WIDGET_LOCATION_ENCODED)
        val location = encodedLoc?.let { MarineLocation.decodeFavorites(it).firstOrNull() }
        widgetLaunchTarget.value = WidgetLaunchTarget(route = route, location = location)
    }
}
