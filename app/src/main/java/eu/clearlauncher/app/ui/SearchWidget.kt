package eu.clearlauncher.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.model.panelRadius

/** A search bar on the homescreen: a tap opens the drawer with its search field ready to type. */
@Composable
fun SearchWidget(item: BuiltinWidgetItem, ui: LauncherUiState, drag: DragController) {
    BuiltinWidgetFrame(
        item, ui, drag,
        onTap = {
            ui.drawerKeyboardOnce = true
            ui.drawer.open()
        },
    ) { SearchBarFace(item.onGlass) }
}

/** The bar, also for the preview in the settings. It keeps its height and stands in the middle of a taller widget. */
@Composable
fun SearchBarFace(onGlass: Boolean) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(52.dp)) {
            if (onGlass) {
                BuiltinSurface { SearchBarContent() }
            } else {
                val layout by LocalLauncherModel.current.store.layout.collectAsState()
                val shape = RoundedCornerShape(layout.appearance.panelRadius().dp)
                Box(Modifier.fillMaxSize().clip(shape).background(Color.Black.copy(alpha = 0.28f))) {
                    CompositionLocalProvider(LocalContentColor provides Color.White) { SearchBarContent() }
                }
            }
        }
    }
}

@Composable
private fun SearchBarContent() {
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Search, null, Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.search),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
