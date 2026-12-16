package ir.nava.player

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.nava.player.data.IncomingMedia
import ir.nava.player.data.LibraryStore
import ir.nava.player.data.incomingMediaFrom
import ir.nava.player.playback.PlayerViewModel
import ir.nava.player.security.AppLock
import ir.nava.player.security.LockBus
import ir.nava.player.ui.AppLockScreen
import ir.nava.player.ui.LibraryViewModel
import ir.nava.player.ui.NavaRoot
import ir.nava.player.ui.theme.NavaTheme

class MainActivity : FragmentActivity() {

    private lateinit var lock: AppLock
    private val locked = mutableStateOf(false)
    private val incoming = mutableStateOf<IncomingMedia?>(null)
    private var leftAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySystemBars(isDark = systemIsDark())

        // Started from "Open with" in another app (file manager, browser…).
        // On a configuration change the same intent is re-delivered, so only
        // read it when the activity is freshly created.
        if (savedInstanceState == null) {
            incoming.value = incomingMediaFrom(intent)
        }

        lock = AppLock(this)
        locked.value = lock.isEnabled

        setContent {
            val library: LibraryViewModel = viewModel()
            val player: PlayerViewModel = viewModel()
            val themeMode by library.themeMode.collectAsState()
            val accentId by library.accentId.collectAsState()
            val dark = when (themeMode) {
                LibraryStore.THEME_DARK -> true
                LibraryStore.THEME_LIGHT -> false
                else -> systemIsDark()
            }
            LaunchedEffect(dark) {
                applySystemBars(isDark = dark)
            }
            LaunchedEffect(Unit) {
                LockBus.requests.collect {
                    if (lock.isEnabled) locked.value = true
                }
            }
            NavaTheme(themeMode = themeMode, accentId = accentId) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    if (locked.value) {
                        AppLockScreen(
                            lock = lock,
                            onUnlocked = { locked.value = false }
                        )
                    } else {
                        NavaRoot(
                            library = library,
                            player = player,
                            incoming = incoming.value,
                            onIncomingConsumed = { incoming.value = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingMediaFrom(intent)?.let { incoming.value = it }
    }

    override fun onStart() {
        super.onStart()
        if (leftAt > 0L && lock.isEnabled) {
            val awaySeconds = (SystemClock.elapsedRealtime() - leftAt) / 1000L
            if (awaySeconds >= lock.autoLockSeconds) locked.value = true
        }
        leftAt = 0L
    }

    override fun onStop() {
        leftAt = SystemClock.elapsedRealtime()
        super.onStop()
    }

    private fun systemIsDark(): Boolean =
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES

    /** Keeps status/navigation icons readable for the selected theme. */
    private fun applySystemBars(isDark: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = if (isDark) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            },
            navigationBarStyle = if (isDark) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            }
        )
    }
}
