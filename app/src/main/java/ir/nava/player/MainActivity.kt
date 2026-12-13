package ir.nava.player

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
import ir.nava.player.data.LibraryStore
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
    private var leftAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySystemBars(isDark = systemIsDark())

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
                        NavaRoot(library = library, player = player)
                    }
                }
            }
        }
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
