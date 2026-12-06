package np.com.sunilpr.nil.data

import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.lockStore by preferencesDataStore("parental_lock")
private val saltKey = stringPreferencesKey("pin_salt")
private val hashKey = stringPreferencesKey("pin_hash")
private val lockedKey = stringSetPreferencesKey("locked_groups")
private val hiddenKey = stringSetPreferencesKey("hidden_groups")

data class LockState(
  val pinSet: Boolean = false,
  val locked: Set<String> = emptySet(),
  val hidden: Set<String> = emptySet(),
)

object ParentalLock {
  private val open = MutableStateFlow(false)
  val unlocked: StateFlow<Boolean> = open.asStateFlow()

  private var failures = 0
  private var blockedUntil = 0L

  fun unlock() { open.value = true }
  fun lockNow() { open.value = false }

  fun key(providerId: Long, group: String) = "$providerId\u0001$group"

  internal fun waitMessage(): String? {
    val left = blockedUntil - SystemClock.elapsedRealtime()
    return if (left > 0) "Too many tries. Wait ${(left + 999) / 1000} s." else null
  }

  internal fun failed(): String {
    failures++
    if (failures >= 5) {
      failures = 0
      blockedUntil = SystemClock.elapsedRealtime() + 30_000L
      return "Too many tries. Wait 30 s."
    }
    return "Wrong PIN"
  }

  internal fun succeeded() { failures = 0 }
}

fun Context.lockState(): Flow<LockState> = lockStore.data.map {
  LockState(it[hashKey] != null, it[lockedKey] ?: emptySet(), it[hiddenKey] ?: emptySet())
}

fun Context.restrictedGroups(): Flow<Set<String>> =
  combine(lockState(), ParentalLock.unlocked) { state, open ->
    if (!state.pinSet || open) emptySet() else state.locked + state.hidden
  }

fun Context.hiddenGroups(): Flow<Set<String>> =
  combine(lockState(), ParentalLock.unlocked) { state, open ->
    if (!state.pinSet || open) emptySet() else state.hidden
  }

private fun hash(salt: String, pin: String): String =
  MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray()).joinToString("") { "%02x".format(it) }

suspend fun Context.setPin(pin: String) {
  val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
  lockStore.edit {
    it[saltKey] = salt
    it[hashKey] = hash(salt, pin)
  }
}

suspend fun Context.verifyPin(pin: String): String? {
  ParentalLock.waitMessage()?.let { return it }
  val prefs = lockStore.data.first()
  val salt = prefs[saltKey]
  val stored = prefs[hashKey]
  if (salt == null || stored == null) return null
  val same = MessageDigest.isEqual(hash(salt, pin).toByteArray(), stored.toByteArray())
  return if (same) {
    ParentalLock.succeeded()
    null
  } else {
    ParentalLock.failed()
  }
}

suspend fun Context.unlockWithPin(pin: String): String? =
  verifyPin(pin).also { if (it == null) ParentalLock.unlock() }

suspend fun Context.removePin() {
  lockStore.edit {
    it.remove(saltKey)
    it.remove(hashKey)
    it.remove(lockedKey)
    it.remove(hiddenKey)
  }
  ParentalLock.lockNow()
}

suspend fun Context.setGroupLocked(providerId: Long, group: String, on: Boolean) {
  val entry = ParentalLock.key(providerId, group)
  lockStore.edit { it[lockedKey] = (it[lockedKey] ?: emptySet()).let { set -> if (on) set + entry else set - entry } }
}

suspend fun Context.setGroupHidden(providerId: Long, group: String, on: Boolean) {
  val entry = ParentalLock.key(providerId, group)
  lockStore.edit { it[hiddenKey] = (it[hiddenKey] ?: emptySet()).let { set -> if (on) set + entry else set - entry } }
}
