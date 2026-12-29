package eu.clearlauncher.app.battery

import eu.clearlauncher.app.R
import eu.clearlauncher.app.text.AppText

/** The phone's battery; [remainingMs] until it is full, only while charging and if Android can tell. */
data class BatteryState(val percent: Int, val charging: Boolean, val remainingMs: Long?)

enum class BatteryTone { Low, Normal, Charging }

private const val LOW_PERCENT = 15
private const val STATUS_CHARGING = 2
private const val STATUS_FULL = 5
private const val MINUTE_MS = 60_000L

/** From the extras of ACTION_BATTERY_CHANGED; null if they make no sense. */
fun batteryState(level: Int, scale: Int, status: Int, remainingMs: Long): BatteryState? {
    if (level < 0 || scale <= 0) return null
    return BatteryState(
        percent = (level * 100 / scale).coerceIn(0, 100),
        charging = status == STATUS_CHARGING || status == STATUS_FULL,
        remainingMs = remainingMs.takeIf { it > 0 && status == STATUS_CHARGING },
    )
}

fun BatteryState.tone(): BatteryTone = when {
    charging -> BatteryTone.Charging
    percent <= LOW_PERCENT -> BatteryTone.Low
    else -> BatteryTone.Normal
}

/** "Full in 45 min"; null without an estimate or below a minute. */
fun chargeText(remainingMs: Long?, text: AppText): String? {
    val minutes = ((remainingMs ?: return null) / MINUTE_MS).toInt()
    if (minutes < 1) return null
    val duration =
        if (minutes < 60) text.get(R.string.duration_min, minutes)
        else text.get(R.string.duration_h_min, minutes / 60, minutes % 60)
    return text.get(R.string.battery_full_in, duration)
}
