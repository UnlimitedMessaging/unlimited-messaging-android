package app.unlimitedmessaging.android.device

import kotlin.math.abs

/** What the phone looks like right now, as far as explaining an outage goes. */
data class DeviceSnapshot(
    val batteryPercent: Int?,
    val charging: Boolean?,
    /** `wifi`, `cellular`, `ethernet`, `other` or `none`. */
    val network: String,
    val batteryOptimized: Boolean,
    val backgroundRestricted: Boolean,
    /** When the phone last started, epoch milliseconds. */
    val bootedAtMillis: Long,
)

/**
 * When a snapshot is worth sending. The point is to explain an outage, not
 * to monitor the phone: the battery counts by steps of 10 % (every percent
 * at 5 % and below, where "battery dead" is decided), so a phone sends its
 * state a handful of times a day, not on every poll.
 */
object DeviceStateRules {
    private const val LOW_BATTERY_PERCENT = 5

    /** The boot time drifts by a few milliseconds between reads: only a real reboot counts. */
    private const val BOOT_TOLERANCE_MS = 2 * 60_000L

    fun batteryStep(percent: Int): Int =
        if (percent <= LOW_BATTERY_PERCENT) percent else percent / 10 * 10

    /** Whether [now] differs from what the server last got in a way that matters. */
    fun changed(lastSent: DeviceSnapshot?, now: DeviceSnapshot): Boolean {
        if (lastSent == null) return true
        return lastSent.batteryPercent?.let(::batteryStep) != now.batteryPercent?.let(::batteryStep) ||
            lastSent.charging != now.charging ||
            lastSent.network != now.network ||
            lastSent.batteryOptimized != now.batteryOptimized ||
            lastSent.backgroundRestricted != now.backgroundRestricted ||
            abs(lastSent.bootedAtMillis - now.bootedAtMillis) > BOOT_TOLERANCE_MS
    }
}
