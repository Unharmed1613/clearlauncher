package eu.clearlauncher.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.model.DEFAULT_DOCK_MARGINS
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.coercedDock
import eu.clearlauncher.app.model.dockIcons
import eu.clearlauncher.app.model.panelRadius

/**
 * The dock's places in one row, with its background behind them if switched on. Used by
 * the homescreen and the settings preview; [content] draws what is in one place, with the
 * dock's icon size and labels.
 */
@Composable
fun DockRow(
    layout: Layout,
    modifier: Modifier = Modifier,
    inner: Modifier = Modifier,
    content: @Composable (slot: Int, iconSize: Dp, labels: AreaLabels) -> Unit,
) {
    val style = layout.appearance.dock
    val places = layout.dock.size.coerceAtLeast(1)
    var rows by remember { mutableStateOf<ScreenRows?>(null) }
    val frame = LocalGlass.current?.frame
    val labels = dockLabels(layout.appearance, rows)
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = layout.appearance.dockMargins.coercedDock().horizontal.dp).then(inner).screenRows(frame) { rows = it }) {
        val vertical = layout.appearance.dockMargins.coercedDock().vertical.dp
        // With the background the icons fit inside the bar, which the vertical margin makes thinner.
        // Counted from the default (the bar's inset before margins existed), so the default dock looks as before.
        val thinner = (vertical - DEFAULT_DOCK_MARGINS.vertical.dp).coerceAtLeast(0.dp) * 2
        val height = if (style.background) (maxHeight - thinner).coerceAtLeast(0.dp) else maxHeight
        val iconSize = fittedIconSize(layout.appearance.dockIcons(), maxWidth / places, height, fontScale = LocalDensity.current.fontScale)
        if (style.background) {
            // Glass instead of the colour when glass is on.
            val kind = layout.appearance.glass.kind
            val shape = RoundedCornerShape(layout.appearance.panelRadius().dp)
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(vertical = vertical)
                    .then(
                        if (glassActive(kind)) Modifier.glass(LocalGlass.current, shape, kind)
                        else Modifier.clip(shape).background(style.backgroundColor.color(style.backgroundOpacity)),
                    ),
            )
        }
        Row(Modifier.fillMaxSize()) {
            repeat(layout.dock.size) { slot ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    content(slot, iconSize, labels)
                }
            }
        }
    }
}
