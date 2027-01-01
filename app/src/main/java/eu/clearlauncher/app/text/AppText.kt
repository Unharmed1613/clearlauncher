package eu.clearlauncher.app.text

import android.content.Context
import android.text.format.DateFormat
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import eu.clearlauncher.app.R
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Texts and formats in the language clearlauncher speaks. An interface, so the wording can be
 * tested without Android.
 */
interface AppText {
    /** The language of the texts, not of the device: English on a French phone. */
    val locale: Locale
    /** Whether the times inside texts ("15:00") count to 24. */
    val is24h: Boolean
    fun get(@StringRes id: Int, vararg args: Any): String
    fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String
    /** The usual order for the fields of [skeleton] in [locale], as a date pattern. */
    fun datePattern(skeleton: String): String
}

/** With a capital first letter, for a line of its own: many languages write weekdays in lower case. */
fun String.asLineStart(locale: Locale): String = replaceFirstChar { it.titlecase(locale) }

fun AppText.date(date: LocalDate, skeleton: String): String =
    date.format(DateTimeFormatter.ofPattern(datePattern(skeleton), locale))

/** "15:00" or "3:00 PM". */
fun AppText.time(time: LocalTime): String =
    if (is24h) "%02d:%02d".format(Locale.ROOT, time.hour, time.minute)
    else isolated("%d:%02d %s".format(Locale.ROOT, hour12(time.hour), time.minute, amPm(time.hour)))

/** A full hour where there is little room: "15" or "3 PM". */
fun AppText.hour(hour: Int): String = if (is24h) hour.toString() else isolated("${hour12(hour)} ${amPm(hour)}")

/** Keeps "3:00 PM" together in Arabic text, where "PM" would otherwise move to the other side of the number. */
private fun AppText.isolated(time: String) = if (locale.language == "ar") "\u2066$time\u2069" else time

private fun hour12(hour: Int) = if (hour % 12 == 0) 12 else hour % 12
private fun amPm(hour: Int) = if (hour < 12) "AM" else "PM"

/** [AppText] from the string resources of [context]. */
class ResourceText(private val context: Context) : AppText {
    override val locale: Locale = run {
        // The resources decide the language; the region (order of day and month) is the device's.
        // Normalised, because Android may spell a language the old way ("in" for Indonesian).
        val language = Locale.forLanguageTag(context.getString(R.string.text_language)).language
        val device = context.resources.configuration.locales[0]
        if (device.language == language) device
        else Locale.Builder().setLanguage(language).setRegion(device.country).build()
    }

    /** German texts read "15:00 Uhr", which only works with 24 hours. */
    override val is24h: Boolean = locale.language == "de" || DateFormat.is24HourFormat(context)

    override fun get(id: Int, vararg args: Any): String =
        if (args.isEmpty()) context.getString(id) else context.getString(id, *args)

    override fun plural(id: Int, count: Int, vararg args: Any): String =
        context.resources.getQuantityString(id, count, *args)

    override fun datePattern(skeleton: String): String = DateFormat.getBestDateTimePattern(locale, skeleton)
}

@Composable
fun rememberAppText(): AppText {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val is24h = DateFormat.is24HourFormat(context)
    return remember(context, configuration, is24h) { ResourceText(context) }
}
