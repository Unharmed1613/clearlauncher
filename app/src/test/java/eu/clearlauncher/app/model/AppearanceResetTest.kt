package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceResetTest {
    private val a = AppKey("com.a", "com.a.Main", 0)
    private val b = AppKey("com.b", "com.b.Main", 0)
    private val c = AppKey("com.c", "com.c.Main", 0)

    private val changed = Appearance(
        icons = GlobalIcons(sizePercent = 120, shape = IconShape.Circle, labels = true),
        iconShape = IconShape.Circle,
        home = IconStyle(sizePercent = 130, labels = true),
        homeLabel = LabelStyle(16, 2, false, LabelColor.Dark),
        pageIndicator = true,
        cornerRadius = 8,
        drawerSameAsHome = true,
        drawer = DrawerStyle(columns = 6, icons = IconStyle(80, false), iconShape = IconShape.Square),
        drawerKeyboard = true,
        drawerBackground = DrawerBackground.Color,
        drawerColor = DrawerColor.Dark,
        drawerOpacity = 50,
        drawerLabel = LabelStyle(18, 2, true, LabelColor.Dark),
        dock = DockStyle(enabled = false, followGrid = false, places = 6, iconPercent = 70, background = false),
        folder = FolderStyle(preview = FolderPreview.Stack, color = PanelColor.Dark, opacity = 40, columns = 6),
        glass = GlassStyle(kind = GlassKind.Off, blurPercent = 60, tint = PanelColor.Dark, tintOpacity = 70),
        iconPack = "com.pack",
        iconPackFallback = false,
        iconBackground = IconBackground.Black,
    )
    private val widget = BuiltinWidgetItem(3, CellRect(0, 0, 0, 2, 2), BuiltinKind.Agenda)
    private val app = AppItem(1, CellRect(0, 5, 6), a)
    private val folder = FolderItem(2, CellRect(0, 0, 3), "Games", listOf(b, c))
    private val layout = Layout(
        columns = 6,
        rows = 7,
        dock = List(6) { null },
        items = listOf(app, folder, widget),
        nextId = 4,
        drawerPinned = listOf(a),
        drawerHidden = listOf(b),
        secretApps = listOf(c),
        drawerSort = DrawerSort.MostUsed,
        hideHomeApps = false,
        appEdits = listOf(AppEdit(a, label = "Alpha")),
        appearance = changed,
    )

    @Test
    fun lookIsBackToTheDefaultsExceptTheKeyboardSetting() {
        val reset = layout.resetAppearance()
        val kept = DockStyle(enabled = false, followGrid = false, places = 6)
        assertEquals(Appearance().copy(drawerKeyboard = true, cornerRadius = DEFAULT_PANEL_RADIUS, dock = kept), reset.appearance)
    }

    @Test
    fun gridAndItemPositionsStay() {
        val reset = layout.resetAppearance()
        assertEquals(6, reset.columns)
        assertEquals(7, reset.rows)
        assertEquals(layout.items, reset.items)
        assertEquals(layout.dock, reset.dock)
        assertEquals(layout.dockFolders, reset.dockFolders)
        assertEquals(layout.pageCount, reset.pageCount)
    }

    @Test
    fun keyboardSettingStaysOffWhenItWasOff() {
        val reset = layout.copy(appearance = changed.copy(drawerKeyboard = false)).resetAppearance()
        assertEquals(false, reset.appearance.drawerKeyboard)
    }

    @Test
    fun noAppFolderOrWidgetIsLost() {
        val reset = layout.resetAppearance()
        assertEquals(setOf(app.id, folder.id, widget.id), reset.items.map { it.id }.toSet())
        assertEquals(listOf(b, c), (reset.items.single { it.id == folder.id } as FolderItem).apps)
        assertEquals(BuiltinKind.Agenda, (reset.items.single { it.id == widget.id } as BuiltinWidgetItem).kind)
        assertEquals(a, (reset.items.single { it.id == app.id } as AppItem).app)
    }

    @Test
    fun appsOutsideTheDrawerLookStay() {
        val reset = layout.resetAppearance()
        assertEquals(layout.drawerPinned, reset.drawerPinned)
        assertEquals(layout.drawerHidden, reset.drawerHidden)
        assertEquals(layout.secretApps, reset.secretApps)
        assertEquals(DrawerSort.MostUsed, reset.drawerSort)
        assertEquals(false, reset.hideHomeApps)
        assertEquals(layout.appEdits, reset.appEdits)
    }

    @Test
    fun alreadyDefaultLayoutIsUnchanged() {
        val plain = Layout(appearance = Appearance().copy(cornerRadius = DEFAULT_PANEL_RADIUS))
        assertEquals(plain, plain.resetAppearance())
        assertTrue(Layout().resetAppearance().items.isEmpty())
    }

    @Test
    fun resetAppearanceKeepsNotificationDots() =
        assertTrue(layout.copy(notificationDots = true).resetAppearance().notificationDots)

    @Test
    fun resetBringsBackTheSystemFontAndKeepsTheOwnFile() {
        val own = OwnFont("a.ttf", "Meine")
        val reset = Layout(appearance = Appearance(font = AppFont.Own, ownFont = own)).resetAppearance().appearance
        assertEquals(AppFont.System, reset.font)
        assertEquals(own, reset.ownFont)
    }
}
