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
    /** The larger header above the day list: big symbol and temperature. */
    const val DAYS_HEADER_DP = 96f
    /** Space between the header and the day list. */
    const val DAY_LIST_GAP_DP = 12f
    /** Smallest day row; the rows stretch up to [DAY_ROW_MAX_DP] to fill the card. */
    const val DAY_ROW_DP = 34f
    const val DAY_ROW_MAX_DP = 48f
    const val HOUR_COLUMN_DP = 64f
}

fun weatherTier(cellsW: Int, cellsH: Int, widthDp: Float, heightDp: Float): WeatherTier = when {
    cellsH >= 3 -> WeatherTier.Days(
        ((heightDp - WeatherSizes.DAYS_HEADER_DP - WeatherSizes.DAY_LIST_GAP_DP) / WeatherSizes.DAY_ROW_DP).toInt().coerceIn(1, MetNorway.MAX_DAYS),
    )
    cellsH == 2 -> WeatherTier.Hours(
        ((widthDp - WeatherSizes.PADDING_DP) / WeatherSizes.HOUR_COLUMN_DP).toInt().coerceIn(1, MetNorway.MAX_HOURS),
    )
    cellsW >= 3 -> WeatherTier.Wide
    else -> WeatherTier.Compact
}

data class DayRows(val count: Int, val rowDp: Float)

/**
 * How many days fit into [listDp] below the header, each row at least [minRowDp] tall (more
 * with a large system font), at most [maxCount]; the rows stretch to fill, up to
 * [WeatherSizes.DAY_ROW_MAX_DP]. Days that do not fit are left out rather than cut.
 */
fun dayRows(listDp: Float, minRowDp: Float, maxCount: Int): DayRows {
    val count = (listDp / minRowDp).toInt().coerceIn(1, maxCount.coerceAtLeast(1))
    val row = (listDp / count).coerceAtLeast(minRowDp).coerceAtMost(maxOf(minRowDp, WeatherSizes.DAY_ROW_MAX_DP))
    return DayRows(count, row)
}

/** Height of each of [count] day rows in a card [heightDp] tall: they share the space below the header. */
fun dayRowHeightDp(heightDp: Float, count: Int): Float =
    ((heightDp - WeatherSizes.DAYS_HEADER_DP - WeatherSizes.DAY_LIST_GAP_DP) / count.coerceAtLeast(1))
        .coerceIn(WeatherSizes.DAY_ROW_DP, WeatherSizes.DAY_ROW_MAX_DP)
