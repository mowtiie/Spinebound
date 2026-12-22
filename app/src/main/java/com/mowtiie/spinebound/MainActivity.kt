package com.mowtiie.spinebound

import android.graphics.Color
import android.os.Bundle
import android.os.Looper
import android.view.KeyEvent
import android.webkit.WebSettings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.mowtiie.spinebound.domain.model.ThemeMode
import com.mowtiie.spinebound.ui.MainViewModel
import com.mowtiie.spinebound.ui.crash.CrashReportRoute
import com.mowtiie.spinebound.ui.navigation.SpineboundNavHost
import com.mowtiie.spinebound.ui.reader.ReaderKeyHost
import com.mowtiie.spinebound.ui.reader.VolumeKeyHandler
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// FragmentActivity because Readium's EPUB navigator is a Fragment.
@AndroidEntryPoint
class MainActivity :
    FragmentActivity(),
    ReaderKeyHost {
    private val viewModel: MainViewModel by viewModels()

    override var volumeKeyHandler: VolumeKeyHandler? = null

    override var keyboardHandler: ((KeyEvent) -> Boolean)? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (keyboardHandler?.invoke(event) == true) return true
        // Escape goes back wherever it is pressed. A text field would otherwise keep it.
        if (event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBackPressedDispatcher.onBackPressed()
            return true
        }
        val handler = volumeKeyHandler
        val isVolumeKey = event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
        val isDown = event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (handler == null || !isVolumeKey || !handler.takes(isDown)) return super.dispatchKeyEvent(event)
        // The release is swallowed too, so the volume panel never appears.
        if (event.action == KeyEvent.ACTION_DOWN) handler.onPress(isDown, event.repeatCount > 0)
        return true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        warmUpWebView()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            // Draw nothing until the theme preference is read, so the wrong theme never flashes.
            if (uiState.isLoading) return@setContent

            val darkTheme = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // System bar icons must follow the app theme, which can differ from the system's.
            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme }
                )
            }
            SpineboundTheme(
                darkTheme = darkTheme,
                dynamicColor = uiState.dynamicColor,
                contrast = uiState.contrastLevel
            ) {
                // Keeps the window background from showing through screen transitions.
                Surface(modifier = Modifier.fillMaxSize()) {
                    SpineboundNavHost(
                        isRailExpanded = uiState.isRailExpanded,
                        onRailExpandedChange = viewModel::onRailExpandedChanged
                    )
                    CrashReportRoute()
                }
            }
        }
    }

    // Loading the engine that draws books takes a good part of the first book's opening. It is asked for once the
    // library has been drawn and the main thread has nothing to do, and off that thread.
    private fun warmUpWebView() {
        window.decorView.post {
            Looper.myQueue().addIdleHandler {
                lifecycleScope.launch(Dispatchers.IO) {
                    // A device whose WebView is being updated can refuse; the reader will say so itself.
                    runCatching { WebSettings.getDefaultUserAgent(applicationContext) }
                }
                false
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Picks up files added, deleted or moved while the app was away.
        viewModel.onAppForegrounded()
    }

    private companion object {
        // The defaults enableEdgeToEdge() uses behind three-button navigation.
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
