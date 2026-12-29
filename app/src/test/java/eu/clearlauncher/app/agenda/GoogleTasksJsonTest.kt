package eu.clearlauncher.app.agenda

import eu.clearlauncher.app.agenda.AgendaBuilder
import eu.clearlauncher.app.agenda.ItemKind
import eu.clearlauncher.app.agenda.GoogleTaskRef
import eu.clearlauncher.app.agenda.TimeLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class GoogleTasksJsonTest {
    private val zone = ZoneId.of("Europe/Berlin")

    @Test
    fun `lists are read with id and title`() {
        val json = """{"items":[{"id":"L1","title":"Einkauf"},{"id":"L2","title":"Timo"}]}"""
        assertEquals(listOf(GoogleTaskList("L1", "Einkauf"), GoogleTaskList("L2", "Timo")), GoogleTasksJson.lists(json))
    }

    @Test
    fun `open task with due date becomes an all-day task on that local day`() {
        val json = """{"items":[{"id":"T1","title":"Berliner Brot","status":"needsAction",
            "due":"2026-12-12T00:00:00.000Z","webViewLink":"https://tasks.google.com/task/T1"}]}"""
        val page = GoogleTasksJson.tasks(json, listId = "L1", zone = zone)
        val task = page.tasks.single()
        assertEquals("Berliner Brot", task.title)
        assertEquals(true, task.dueAllDay)
        assertEquals(LocalDate.of(2026, 12, 12).atStartOfDay(zone).toInstant().toEpochMilli(), task.due)
        assertEquals(GoogleTaskRef("L1", "T1", "https://tasks.google.com/task/T1"), task.ref)
        assertNull(page.nextPageToken)
    }

    @Test
    fun `completed, deleted, hidden and undated tasks are skipped`() {
        val json = """{"items":[
            {"id":"A","title":"erledigt","status":"completed","due":"2026-12-12T00:00:00.000Z"},
            {"id":"B","title":"gelöscht","status":"needsAction","deleted":true,"due":"2026-12-12T00:00:00.000Z"},
            {"id":"C","title":"versteckt","status":"needsAction","hidden":true,"due":"2026-12-12T00:00:00.000Z"},
            {"id":"D","title":"ohne Datum","status":"needsAction"},
            {"id":"E","title":"Unteraufgabe","status":"needsAction","parent":"X","due":"2026-12-13T00:00:00.000Z"}
        ],"nextPageToken":"p2"}"""
        val page = GoogleTasksJson.tasks(json, listId = "L1", zone = zone)
        assertEquals(listOf("Unteraufgabe"), page.tasks.map { it.title })
        assertEquals("p2", page.nextPageToken)
    }

    @Test
    fun `missing webViewLink stays null`() {
        val json = """{"items":[{"id":"T","title":"x","status":"needsAction","due":"2026-12-12T00:00:00.000Z"}]}"""
        assertEquals(GoogleTaskRef("L1", "T", null), GoogleTasksJson.tasks(json, "L1", zone).tasks.single().ref)
    }

    @Test
    fun `cache round trip keeps every field`() {
        val json = """{"items":[{"id":"T1","title":"Brot \"frisch\"","status":"needsAction",
            "due":"2026-12-12T00:00:00.000Z","webViewLink":"https://tasks.google.com/task/T1"},
            {"id":"T2","title":"ohne Link","status":"needsAction","due":"2026-12-14T00:00:00.000Z"}]}"""
        val tasks = GoogleTasksJson.tasks(json, "L1", zone).tasks
        assertEquals(tasks, GoogleTasksJson.fromCache(GoogleTasksJson.toCache(tasks)))
    }

    @Test
    fun `google task reaches the agenda item with its reference`() {
        val json = """{"items":[{"id":"T1","title":"Brot","status":"needsAction","due":"2026-12-12T00:00:00.000Z"}]}"""
        val tasks = GoogleTasksJson.tasks(json, "L1", zone).tasks
        val agenda = AgendaBuilder.build(emptyList(), LocalDate.of(2026, 12, 10), zone, 14, tasks)
        val item = agenda.days.single { it.date == LocalDate.of(2026, 12, 12) }.items.single()
        assertEquals(ItemKind.TASK, item.kind)
        assertEquals(TimeLabel.AllDay, item.time)
        assertEquals(GoogleTaskRef("L1", "T1", null), item.task)
    }
}
