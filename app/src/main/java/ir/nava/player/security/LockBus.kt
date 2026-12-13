package ir.nava.player.security

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Lets any screen ask the activity to show the lock screen immediately,
 * for example the "lock now" button in the security settings.
 */
object LockBus {
    private val _requests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val requests: SharedFlow<Unit> = _requests

    fun requestLock() {
        _requests.tryEmit(Unit)
    }
}
