package eu.clearlauncher.app.agenda

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

data class GoogleTaskList(val id: String, val title: String)

/** Eine Seite aus `tasks.list`. */
data class GoogleTaskPage(val tasks: List<Task>, val nextPageToken: String?)

/**
 * Liest Antworten der Google-Tasks-Schnittstelle (REST v1) und den eigenen Zwischenspeicher.
 * `due` enthält laut Google nur das Datum (als UTC-Mitternacht); die Uhrzeit ist nicht lesbar.
 */
object GoogleTasksJson {

    fun lists(json: String): List<GoogleTaskList> {
        val items = JSONObject(json).optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).map { i ->
            val o = items.getJSONObject(i)
            GoogleTaskList(o.getString("id"), o.optString("title"))
        }
    }

    /** Offene Aufgaben mit Datum; erledigte, gelöschte, versteckte und undatierte fallen weg. */
    fun tasks(json: String, listId: String, zone: ZoneId): GoogleTaskPage {
        val root = JSONObject(json)
        val items = root.optJSONArray("items") ?: JSONArray()
        val tasks = (0 until items.length()).mapNotNull { i ->
            val o = items.getJSONObject(i)
            val due = o.optString("due").takeIf { it.length >= 10 } ?: return@mapNotNull null
            if (o.optString("status") != "needsAction") return@mapNotNull null
            if (o.optBoolean("deleted") || o.optBoolean("hidden")) return@mapNotNull null
            val taskId = o.getString("id")
            Task(
                id = stableId(taskId),
                title = o.optString("title"),
                due = LocalDate.parse(due.substring(0, 10)).atStartOfDay(zone).toInstant().toEpochMilli(),
                dueAllDay = true,
                ref = GoogleTaskRef(listId, taskId, o.optString("webViewLink").takeIf { it.isNotEmpty() }),
            )
        }
        return GoogleTaskPage(tasks, root.optString("nextPageToken").takeIf { it.isNotEmpty() })
    }

    fun toCache(tasks: List<Task>): String = JSONArray().apply {
        for (t in tasks) {
            val ref = t.ref as? GoogleTaskRef ?: continue
            put(JSONObject().apply {
                put("title", t.title)
                put("due", t.due)
                put("list", ref.listId)
                put("id", ref.taskId)
                ref.webLink?.let { put("link", it) }
            })
        }
    }.toString()

    fun fromCache(json: String): List<Task> {
        val arr = JSONArray(json)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val taskId = o.getString("id")
            Task(
                id = stableId(taskId),
                title = o.getString("title"),
                due = o.getLong("due"),
                dueAllDay = true,
                ref = GoogleTaskRef(o.getString("list"), taskId, o.optString("link").takeIf { it.isNotEmpty() }),
            )
        }
    }

    /** Zahl-ID für die Agenda; Google-IDs sind Text. */
    private fun stableId(taskId: String): Long = taskId.hashCode().toLong()
}
