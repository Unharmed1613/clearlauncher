package eu.clearlauncher.app.agenda

/**
 * Übersetzt die Google-Farbnummern aus dem Kalenderspeicher in die Farben,
 * die Google Kalender tatsächlich zeigt. Der Speicher enthält nur die alten,
 * blassen API-Farben (z. B. Food #FBE983), Google zeigt eigene Töne.
 */
object GoogleColors {

    /** Aufgaben in Google Kalender (Dunkelmodus, gemessen). */
    const val TASKS = 0xFFDC793A.toInt()

    /**
     * Kalenderfarben nach `calendar_color_index` (Google-API colorId 1–24).
     * Mit * markierte Werte sind im Dunkelmodus gemessen, die übrigen sind
     * Googles Standardpalette und können leicht abweichen.
     */
    private val CALENDAR = mapOf(
        "1" to 0xFF795548, // Kakao
        "2" to 0xFFE67C73, // Flamingo
        "3" to 0xFFD50000, // Tomate
        "4" to 0xFFF4511E, // Mandarine
        "5" to 0xFFEF6C00, // Kürbis
        "6" to 0xFFF09300, // Mango
        "7" to 0xFF009688, // Eukalyptus
        "8" to 0xFF479B8E, // Basilikum *
        "9" to 0xFF7CB342, // Pistazie
        "10" to 0xFFC0CA33, // Avocado
        "11" to 0xFFD8BE63, // Zitrone *
        "12" to 0xFFF6BF26, // Banane
        "13" to 0xFF5AAF80, // Salbei *
        "14" to 0xFF539ACF, // Pfau *
        "15" to 0xFF4285F4, // Kobalt
        "16" to 0xFF3F51B5, // Heidelbeere
        "17" to 0xFF7986CB, // Lavendel
        "18" to 0xFFB39DDB, // Glyzinie
        "19" to 0xFF616161, // Graphit
        "20" to 0xFFA4998D, // Birke *
        "21" to 0xFFAD1457, // Radicchio
        "22" to 0xFFD85D79, // Kirschblüte *
        "23" to 0xFFAB61BC, // Weintraube *
        "24" to 0xFF9E69AF, // Amethyst
    ).mapValues { it.value.toInt() }

    /** Terminfarben nach `eventColor_index` (Google-API Event-colorId 1–11). */
    private val EVENT = mapOf(
        "1" to 0xFF7986CB, // Lavendel
        "2" to 0xFF33B679, // Salbei
        "3" to 0xFF8E24AA, // Weintraube
        "4" to 0xFFE67C73, // Flamingo
        "5" to 0xFFF6BF26, // Banane
        "6" to 0xFFF4511E, // Mandarine
        "7" to 0xFF039BE5, // Pfau
        "8" to 0xFF616161, // Graphit
        "9" to 0xFF3F51B5, // Heidelbeere
        "10" to 0xFF0B8043, // Basilikum
        "11" to 0xFFD50000, // Tomate
    ).mapValues { it.value.toInt() }

    fun display(calendarColorKey: String?, eventColorKey: String?, raw: Int): Int =
        eventColorKey?.let { EVENT[it] }
            ?: calendarColorKey?.let { CALENDAR[it] }
            ?: raw
}
