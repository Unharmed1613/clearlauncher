package eu.clearlauncher.app.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BuiltinWidgetTest {
    /** Same settings as LayoutStore. */
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val a = AppKey("com.a", "com.a.Main", 0)

    private fun roundTrip(layout: Layout): Layout =
        json.decodeFromString(Layout.serializer(), json.encodeToString(Layout.serializer(), layout))

    @Test
    fun layoutFromBeforeBuiltinWidgetsStillLoads() {
        val old = """
            {"columns":4,"rows":8,"pageCount":1,"items":[
              {"type":"app","id":1,"rect":{"page":0,"x":0,"y":0},"app":{"packageName":"com.a","className":"com.a.Main","userSerial":0}},
              {"type":"folder","id":2,"rect":{"page":0,"x":1,"y":0},"name":"","apps":[]},
              {"type":"widget","id":3,"rect":{"page":0,"x":0,"y":1,"w":4,"h":2},"appWidgetId":7,"provider":"p/q","userSerial":0}
            ],"nextId":4}
        """.trimIndent()
        val layout = json.decodeFromString(Layout.serializer(), old)
        assertEquals(listOf(AppItem::class, FolderItem::class, WidgetItem::class), layout.items.map { it::class })
    }

    @Test
    fun addBuiltinWidgetGoesToNextPageWithRoom() {
        val full = Layout(columns = 4, rows = 2, items = listOf(WidgetItem(1, CellRect(0, 0, 0, 4, 2), 5, "p/q", 0)), nextId = 2)
        val (layout, id) = full.addBuiltinWidget(BuiltinKind.Weather, 4, 2, 0)
        val item = layout.item(id) as BuiltinWidgetItem
        assertEquals(CellRect(1, 0, 0, 4, 2), item.rect)
        assertEquals(2, layout.pageCount)
        assertEquals(WeatherPlace.Device, item.place)
    }

    @Test
    fun weatherPlaceSurvivesSaving() {
        val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Weather, 4, 2, 0)
        val fixed = WeatherPlace.Fixed("Berlin", 52.52, 13.405)
        val saved = roundTrip(layout.setWeatherPlace(id, fixed))
        assertEquals(fixed, (saved.item(id) as BuiltinWidgetItem).place)
    }

    @Test
    fun builtinWidgetMovesAndResizesLikeAWidget() {
        val (layout, id) = Layout(dock = List(4) { null }).addBuiltinWidget(BuiltinKind.Weather, 2, 1, 0)
        val moved = layout.drop(DragSource.Home(id), DropTarget.HomeCell(0, 1, 3))
        assertNotNull(moved)
        assertEquals(CellRect(0, 1, 3, 2, 1), moved!!.item(id)!!.rect)
        val resized = moved.resize(id, CellRect(0, 0, 3, 4, 3))
        assertEquals(CellRect(0, 0, 3, 4, 3), resized!!.item(id)!!.rect)
    }

    @Test
    fun setWeatherPlaceChangesOnlyThatItem() {
        val (one, first) = Layout().addBuiltinWidget(BuiltinKind.Weather, 2, 1, 0)
        val (two, second) = one.addBuiltinWidget(BuiltinKind.Weather, 2, 1, 0)
        val changed = two.setWeatherPlace(second, WeatherPlace.Fixed("Hamburg", 53.55, 9.99))
        assertEquals(WeatherPlace.Device, (changed.item(first) as BuiltinWidgetItem).place)
        assertEquals("Hamburg", ((changed.item(second) as BuiltinWidgetItem).place as WeatherPlace.Fixed).name)
    }

    @Test
    fun clockOnGlassSurvivesSaving() {
        val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Clock, 4, 2, 0)
        val saved = roundTrip(layout.setBuiltinOnGlass(id, true))
        val item = saved.item(id) as BuiltinWidgetItem
        assertEquals(BuiltinKind.Clock, item.kind)
        assertEquals(true, item.onGlass)
    }

    @Test
    fun builtinFromBeforeTheClockLoadsOffGlass() {
        val old = """
            {"columns":4,"rows":8,"pageCount":1,"items":[
              {"type":"builtin","id":1,"rect":{"page":0,"x":0,"y":0,"w":4,"h":2},"kind":"Weather","place":{"type":"device"}}
            ],"nextId":2}
        """.trimIndent()
        val item = json.decodeFromString(Layout.serializer(), old).item(1) as BuiltinWidgetItem
        assertEquals(BuiltinKind.Weather, item.kind)
        assertEquals(false, item.onGlass)
    }

    @Test
    fun clockShowsTheAlarmUntilSwitchedOff() {
        val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Clock, 4, 2, 0)
        assertEquals(true, (layout.item(id) as BuiltinWidgetItem).showAlarm)
        val saved = roundTrip(layout.setClockShowsAlarm(id, false))
        assertEquals(false, (saved.item(id) as BuiltinWidgetItem).showAlarm)
    }

    @Test
    fun setBuiltinOnGlassChangesOnlyThatItem() {
        val (one, first) = Layout().addBuiltinWidget(BuiltinKind.Clock, 2, 1, 0)
        val (two, second) = one.addBuiltinWidget(BuiltinKind.Clock, 2, 1, 0)
        val changed = two.setBuiltinOnGlass(second, true)
        assertEquals(false, (changed.item(first) as BuiltinWidgetItem).onGlass)
        assertEquals(true, (changed.item(second) as BuiltinWidgetItem).onGlass)
    }

    @Test
    fun weatherPlacesIgnoreClocks() {
        val fixed = WeatherPlace.Fixed("Berlin", 52.52, 13.405)
        val (one, weather) = Layout().addBuiltinWidget(BuiltinKind.Weather, 4, 2, 0)
        val (two, _) = one.setWeatherPlace(weather, fixed).addBuiltinWidget(BuiltinKind.Clock, 4, 2, 0)
        assertEquals(setOf<WeatherPlace>(fixed), two.weatherPlaces())
    }

    @Test
    fun weatherStartsAtFourByFourClockAtFourByTwo() {
        assertEquals(4 to 4, BuiltinKind.Weather.defaultSize())
        assertEquals(4 to 2, BuiltinKind.Clock.defaultSize())
    }

    @Test
    fun appCannotDropOntoBuiltinWidget() {
        val (layout, _) = Layout(dock = List(4) { null }).addBuiltinWidget(BuiltinKind.Weather, 2, 1, 0)
        assertEquals(null, layout.drop(DragSource.Drawer(a), DropTarget.HomeCell(0, 1, 0)))
    }

    @Test
    fun agendaStartsAtFourByThree() {
        assertEquals(4 to 3, BuiltinKind.Agenda.defaultSize())
    }

    @Test
    fun agendaCannotShrinkBelowThreeByTwo() {
        val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Agenda, 4, 3, 0)
        val r = layout.item(id)!!.rect
        assertNull(layout.resize(id, r.copy(w = 2)))
        assertNull(layout.resize(id, r.copy(h = 1)))
        assertNotNull(layout.resize(id, r.copy(w = 3, h = 2)))
    }

    @Test
    fun clockStillShrinksToOneByOne() {
        val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Clock, 4, 2, 0)
        assertNotNull(layout.resize(id, layout.item(id)!!.rect.copy(w = 1, h = 1)))
    }

    @Test
    fun agendaWidgetSurvivesRoundTrip() {
        val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Agenda, 4, 3, 0)
        assertEquals(BuiltinKind.Agenda, (roundTrip(layout).item(id) as BuiltinWidgetItem).kind)
    }

    @Test
    fun searchSizes() {
        assertEquals(4 to 1, BuiltinKind.Search.defaultSize())
        assertEquals(2 to 1, BuiltinKind.Search.minSize())
    }

    @Test
    fun batterySizesAndGlass() {
        assertEquals(2 to 2, BuiltinKind.Battery.defaultSize())
        assertEquals(1 to 1, BuiltinKind.Battery.minSize())
        val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Battery, 2, 2, 0)
        assertEquals(true, (layout.item(id) as BuiltinWidgetItem).onGlass)
    }

    @Test
    fun musicSizesAndGlass() {
        assertEquals(4 to 2, BuiltinKind.Music.defaultSize())
        assertEquals(2 to 1, BuiltinKind.Music.minSize())
        val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Music, 4, 2, 0)
        assertEquals(true, (layout.item(id) as BuiltinWidgetItem).onGlass)
    }

    @Test
    fun clockStillStartsWithoutGlass() {
        val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Clock, 4, 2, 0)
        assertEquals(false, (layout.item(id) as BuiltinWidgetItem).onGlass)
    }
}
