package com.androgent.nova

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.androgent.nova.ui.AndrogentRootApp
import com.androgent.nova.ui.theme.AndrogentTheme
import com.androgent.nova.widgets.EXTRA_WIDGET_ROUTE

class MainActivity : ComponentActivity() {
    private lateinit var container: AndrogentAppContainer
    private var darkTheme by mutableStateOf(true)
    private var requestedRoute by mutableStateOf("home")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = AndrogentAppContainer(this)
        handleWidgetIntent(intent)
        enableEdgeToEdge()
        setContent {
            AndrogentTheme(darkTheme = darkTheme) {
                AndrogentRootApp(
                    container = container,
                    initialRoute = requestedRoute,
                    darkTheme = darkTheme,
                    onToggleTheme = { darkTheme = !darkTheme }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        val route = intent?.getStringExtra(EXTRA_WIDGET_ROUTE)
        if (!route.isNullOrBlank()) {
            requestedRoute = route
        }
    }

    override fun onDestroy() {
        container.release()
        super.onDestroy()
    }
}
