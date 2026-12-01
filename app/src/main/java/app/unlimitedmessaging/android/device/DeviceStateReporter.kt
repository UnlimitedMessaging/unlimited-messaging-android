package app.unlimitedmessaging.android.device

import android.util.Log
import app.unlimitedmessaging.android.analytics.OfflineEpisodeTracker
import app.unlimitedmessaging.android.api.DeviceApi
import app.unlimitedmessaging.android.api.DeviceStateRequest
import app.unlimitedmessaging.android.api.OutageReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant

/**
 * Tells the server what it needs to explain an outage (`PUT /device/state`):
 * the phone's state when it changes, a stop on purpose just before it
 * happens, and the outage the gateway just came back from.
 *
 * Every call is best effort: a failure is logged and forgotten, it never
 * gets in the way of sending SMS.
 */
class DeviceStateReporter(private val reader: DeviceStateReader, private val api: DeviceApi) {

    /** What the server last got; null sends everything at the next check. */
    @Volatile
    private var lastSent: DeviceSnapshot? = null

    /** Sends the phone's state if it changed in a way that matters since the last one sent. */
    suspend fun reportIfChanged() {
        val now = reader.read()
        if (!DeviceStateRules.changed(lastSent, now)) return
        if (send(now.toRequest())) lastSent = now
    }

    /** After a registration: the server forgets an earlier stop, send the full state again. */
    fun forget() {
        lastSent = null
    }

    /** The gateway is about to stop on purpose: `paused`, `permission_revoked` or `shutdown`. Quick, it may be the last call. */
    suspend fun reportStopping(reason: String) {
        withTimeoutOrNull(STOPPING_TIMEOUT_MS) { send(reader.read().toRequest(stopping = reason)) }
        lastSent = null
    }

    /** The server answers again after an outage. */
    suspend fun reportOutage(episode: OfflineEpisodeTracker.Episode) {
        send(
            DeviceStateRequest(
                outage = OutageReport(
                    durationS = episode.durationSeconds,
                    attempts = episode.attempts,
                    errorClass = episode.errorClass.takeIf { CLASS_NAME.matches(it) },
                ),
            ),
        )
    }

    private suspend fun send(request: DeviceStateRequest): Boolean = try {
        api.reportState(request)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Could not report the device state (${e.message})")
        false
    }

    private fun DeviceSnapshot.toRequest(stopping: String? = null) = DeviceStateRequest(
        batteryPercent = batteryPercent?.let(DeviceStateRules::batteryStep),
        charging = charging,
        network = network,
        batteryOptimized = batteryOptimized,
        backgroundRestricted = backgroundRestricted,
        bootedAt = Instant.ofEpochMilli(bootedAtMillis).toString(),
        stopping = stopping,
    )

    private companion object {
        const val TAG = "DeviceStateReporter"
        const val STOPPING_TIMEOUT_MS = 3_000L
        val CLASS_NAME = Regex("^[A-Za-z0-9_.$]{1,80}$")
    }
}
