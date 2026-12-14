package ir.nava.player.security

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Stores the app-lock settings: a salted PIN hash plus toggles for
 * fingerprint unlock and how long the app may stay unlocked in background.
 * Only a hash of the PIN is kept — never the PIN itself.
 */
class AppLock(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences("nava_lock", Context.MODE_PRIVATE)

    val hasPin: Boolean get() = !prefs.getString(KEY_HASH, null).isNullOrBlank()

    val isEnabled: Boolean get() = prefs.getBoolean(KEY_ENABLED, false) && hasPin

    var biometricEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC, true)
        set(value) = prefs.edit().putBoolean(KEY_BIOMETRIC, value).apply()

    /** Seconds the app may stay in background before asking again. */
    var autoLockSeconds: Int
        get() = prefs.getInt(KEY_TIMEOUT, 60)
        set(value) = prefs.edit().putInt(KEY_TIMEOUT, value).apply()

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hash(pin, salt)
        prefs.edit()
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val saltText = prefs.getString(KEY_SALT, null) ?: return false
        val hashText = prefs.getString(KEY_HASH, null) ?: return false
        val salt = runCatching { Base64.decode(saltText, Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(hashText, Base64.NO_WRAP) }.getOrNull() ?: return false
        return MessageDigest.isEqual(hash(pin, salt), expected)
    }

    /**
     * Failed attempts survive a restart, so force-stopping the app cannot be
     * used to skip the cooldown after repeated wrong PINs.
     */
    var failedAttempts: Int
        get() = prefs.getInt(KEY_FAILS, 0)
        set(value) = prefs.edit().putInt(KEY_FAILS, value).apply()

    var lockoutUntil: Long
        get() = prefs.getLong(KEY_LOCKOUT, 0L)
        set(value) = prefs.edit().putLong(KEY_LOCKOUT, value).apply()

    /**
     * Counts one wrong PIN. Returns true when this attempt hit the limit, in
     * which case a cooldown was started and further tries are refused.
     */
    fun recordFailure(maxAttempts: Int = 5, lockoutMs: Long = 30_000L): Boolean {
        val next = failedAttempts + 1
        if (next >= maxAttempts) {
            failedAttempts = 0
            lockoutUntil = System.currentTimeMillis() + lockoutMs
            return true
        }
        failedAttempts = next
        return false
    }

    /** Milliseconds left before another PIN attempt is allowed. */
    fun lockoutRemaining(): Long =
        (lockoutUntil - System.currentTimeMillis()).coerceAtLeast(0L)

    fun resetFailures() {
        prefs.edit().putInt(KEY_FAILS, 0).putLong(KEY_LOCKOUT, 0L).apply()
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_HASH)
            .remove(KEY_SALT)
            .putBoolean(KEY_ENABLED, false)
            .putInt(KEY_FAILS, 0)
            .putLong(KEY_LOCKOUT, 0L)
            .apply()
    }

    private fun hash(pin: String, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        return digest.digest(pin.toByteArray(Charsets.UTF_8))
    }

    companion object {
        private const val KEY_ENABLED = "lock_enabled"
        private const val KEY_BIOMETRIC = "lock_biometric"
        private const val KEY_TIMEOUT = "lock_timeout"
        private const val KEY_HASH = "lock_hash"
        private const val KEY_SALT = "lock_salt"
        private const val KEY_FAILS = "lock_fails"
        private const val KEY_LOCKOUT = "lock_lockout"
    }
}
