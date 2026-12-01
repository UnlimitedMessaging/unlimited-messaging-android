package app.unlimitedmessaging.android.update

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import app.unlimitedmessaging.android.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Whether a newer release of the app is on GitHub.
 *
 * Asks GitHub at most once every [CHECK_EVERY_MS], whoever calls (the home
 * screen on resume, the watchdog every 15 minutes), and remembers the answer
 * across restarts. Debug and local builds never check: their versionCode
 * means nothing.
 */
class UpdateChecker(context: Context, private val http: OkHttpClient) {
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val enabled = !BuildConfig.DEBUG && BuildConfig.VERSION_CODE > 1

    private val _available = MutableStateFlow(if (enabled) stored() else null)

    /** The newer version to offer, or null when this one is the latest (or not known yet). */
    val available: StateFlow<AvailableUpdate?> = _available.asStateFlow()

    /** Asks GitHub when the last answer is old enough. Never throws. */
    suspend fun checkIfDue(): AvailableUpdate? {
        if (!enabled) return null
        val now = System.currentTimeMillis()
        if (now - prefs.getLong(KEY_CHECKED_AT, 0) < CHECK_EVERY_MS) return _available.value
        val release = withContext(Dispatchers.IO) { fetchLatest() } ?: return _available.value
        val update = UpdateRules.availableUpdate(release, BuildConfig.VERSION_CODE)
        prefs.edit {
            putLong(KEY_CHECKED_AT, now)
            if (update == null) {
                remove(KEY_CODE); remove(KEY_NAME); remove(KEY_URL)
            } else {
                putInt(KEY_CODE, update.versionCode); putString(KEY_NAME, update.versionName); putString(KEY_URL, update.apkUrl)
            }
        }
        _available.value = update
        return update
    }

    /** True the first time it is asked about [update]: one notification per version, not one per check. */
    fun shouldNotify(update: AvailableUpdate): Boolean {
        if (prefs.getInt(KEY_NOTIFIED_CODE, 0) >= update.versionCode) return false
        prefs.edit { putInt(KEY_NOTIFIED_CODE, update.versionCode) }
        return true
    }

    private fun fetchLatest(): GithubRelease? = try {
        val request = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .build()
        http.newCall(request).execute().use { response ->
            val body = response.body?.string()
            if (!response.isSuccessful || body == null) null else json.decodeFromString(GithubRelease.serializer(), body)
        }
    } catch (e: Exception) {
        Log.i(TAG, "update check failed: ${e.javaClass.simpleName}")
        null
    }

    private fun stored(): AvailableUpdate? {
        val code = prefs.getInt(KEY_CODE, 0)
        if (code <= BuildConfig.VERSION_CODE) return null
        return AvailableUpdate(code, prefs.getString(KEY_NAME, null) ?: return null, prefs.getString(KEY_URL, null) ?: return null)
    }

    private companion object {
        const val TAG = "UpdateChecker"
        const val LATEST_RELEASE_URL = "https://api.github.com/repos/UnlimitedMessaging/unlimited-messaging-android/releases/latest"
        const val CHECK_EVERY_MS = 6 * 60 * 60 * 1000L
        const val KEY_CHECKED_AT = "checked_at"
        const val KEY_CODE = "available_code"
        const val KEY_NAME = "available_name"
        const val KEY_URL = "available_url"
        const val KEY_NOTIFIED_CODE = "notified_code"
    }
}
