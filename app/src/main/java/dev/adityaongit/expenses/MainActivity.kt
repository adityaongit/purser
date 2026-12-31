package dev.adityaongit.expenses

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.adityaongit.expenses.data.ThemeMode
import dev.adityaongit.expenses.ui.theme.AppTheme
import dev.adityaongit.expenses.ui.theme.fitToScreen

class MainActivity : ComponentActivity() {
    private val app
        get() = application as App

    /** A notification or shortcut that was tapped, until the page it asks for is open. */
    private var asked by mutableStateOf<Intent?>(null)

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        fitToScreen()
    }

    override fun onStart() {
        super.onStart()
        lockIfNeeded(app.lock)
        app.runRepeats()
    }

    override fun onStop() {
        super.onStop()
        app.lock.left()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        asked = intent
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideInRecents(app.lock.on)
        if (savedInstanceState == null) asked = intent
        setContent { Themed(app) { AppNav(asked) { asked = null } } }
    }
}

/** The app's theme, with [content] on its background. */
@Composable
fun ComponentActivity.Themed(app: App, content: @Composable () -> Unit) {
    val dark =
        when (app.prefs.theme) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }
    // Bar icons follow the app's theme, which can differ from the system's.
    DisposableEffect(dark) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        enableEdgeToEdge(style, style)
        onDispose {}
    }
    AppTheme(dark, app.prefs.wallpaperColours, black = dark && app.prefs.pureBlack) {
        // Opaque and in the theme's colour: while one screen fades into the next, this shows
        // through instead of the window behind, which is white and ignores the app's theme.
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            CompositionLocalProvider(LocalApp provides app, content = content)
        }
    }
}
