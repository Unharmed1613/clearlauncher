package eu.clearlauncher.app.weather

/** What the weather widget shows at its size; it grows with the widget. */
sealed interface WeatherTier {
    /** Symbol and temperature. */
    data object Compact : WeatherTier
    /** Plus place, condition, high and low. */
    data object Wide : WeatherTier
    /** Two rows: the next [count] hours side by side. */
    data class Hours(val count: Int) : WeatherTier
    /** Three rows and more: the next [count] days as a list, no hours. */
    data class Days(val count: Int) : WeatherTier
}

object WeatherSizes {
    const val PADDING_DP = 32f
    const val HEADER_DP = 84f
    /** Space between the header and the day list. */
    const val DAY_LIST_GAP_DP = 12f
    const val DAY_ROW_DP = 40f
    const val HOUR_COLUMN_DP = 64f
}

fun weatherTier(cellsW: Int, cellsH: Int, widthDp: Float, heightDp: Float): WeatherTier = when {
    cellsH >= 3 -> WeatherTier.Days(
        ((heightDp - WeatherSizes.HEADER_DP - WeatherSizes.DAY_LIST_GAP_DP) / WeatherSizes.DAY_ROW_DP).toInt().coerceIn(1, MetNorway.MAX_DAYS),
    )
    cellsH == 2 -> WeatherTier.Hours(
        ((widthDp - WeatherSizes.PADDING_DP) / WeatherSizes.HOUR_COLUMN_DP).toInt().coerceIn(1, MetNorway.MAX_HOURS),
    )
    cellsW >= 3 -> WeatherTier.Wide
    else -> WeatherTier.Compact
}
