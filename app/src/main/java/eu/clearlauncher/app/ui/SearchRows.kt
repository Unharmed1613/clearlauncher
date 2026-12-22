package eu.clearlauncher.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import eu.clearlauncher.app.R
import eu.clearlauncher.app.data.ContactHit
import eu.clearlauncher.app.data.ShortcutEntry
import eu.clearlauncher.app.text.copyText
import java.math.BigDecimal
import java.util.Locale

/** Shortcuts and contacts found for [query]; while the next search still runs, those of the one before. */
data class SearchHits(
    val query: String = "",
    val shortcuts: List<Pair<ShortcutEntry, ShortcutInfo>> = emptyList(),
    val contacts: List<ContactHit> = emptyList(),
)

private val PictureSize = 40.dp
private val ShortcutGround = Color(0xFFF5F5F5)

/** One hit across the whole width of the drawer. */
@Composable
private fun ResultRow(onClick: () -> Unit, clickLabel: String? = null, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClickLabel = clickLabel, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** The small heading of a group of hits. */
@Composable
fun GroupTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
    )
}

@Composable
fun NoResults() {
    Text(
        stringResource(R.string.no_results),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(24.dp),
    )
}

/** Looks for the typed text in the Play Store; on the same [ground] as the search bar. */
@Composable
fun PlayStoreSearchButton(ground: Color, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    // The box keeps the button as wide as its text; the grid would stretch it.
    Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
        Row(
            Modifier
                .clip(CircleShape)
                .background(ground)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(start = 16.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(PlayStoreSymbol, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.search_play_store),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The result of a calculation; a tap copies it. */
@Composable
fun CalculationRow(text: String, onCopy: () -> Unit) {
    ResultRow(onCopy, stringResource(android.R.string.copy)) {
        Text(
            "= $text",
            // A formula reads from left to right in every language.
            style = MaterialTheme.typography.headlineSmall.copy(textDirection = TextDirection.Ltr),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(12.dp))
        Icon(CopySymbol, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

/** A shortcut with its own icon (otherwise the app's) and the app's name below. */
@Composable
fun ShortcutHitRow(entry: ShortcutEntry, label: String, shortcut: ShortcutInfo, onClick: () -> Unit) {
    val apps = LocalLauncherModel.current.apps
    val px = with(LocalDensity.current) { PictureSize.roundToPx() }
    // Null while loading, so the app's icon does not flash up first.
    val icon by produceState<Result<ImageBitmap?>?>(null, shortcut, px) { value = Result.success(apps.shortcutIcon(shortcut, px)) }
    val work = stringResource(R.string.work)
    ResultRow(onClick) {
        Box(Modifier.size(PictureSize)) {
            icon?.let { loaded ->
                val image = loaded.getOrNull()
                if (image != null) {
                    // Apps may draw a bare dark symbol, meant for a light menu.
                    Image(image, null, Modifier.fillMaxSize().clip(CircleShape).background(ShortcutGround))
                } else AppIconImage(entry.app, PictureSize)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                // The same app may be installed twice, for private use and for work.
                if (apps.find(entry.app)?.isWork == true) "${entry.appLabel} · $work" else entry.appLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A contact with picture or first letter; with a number there are buttons to call and to write. */
@Composable
fun ContactRow(hit: ContactHit, onOpen: () -> Unit, onCall: () -> Unit, onMessage: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    ResultRow(onOpen) {
        Box(
            Modifier.size(PictureSize).clip(CircleShape).background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                hit.name.firstLetter(),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onPrimaryContainer,
            )
            if (hit.photoUri != null) {
                AsyncImage(hit.photoUri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Spacer(Modifier.width(16.dp))
        Text(
            hit.name,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (hit.number != null) {
            ContactButton(Icons.Outlined.Call, stringResource(R.string.call_person, hit.name), onCall)
            ContactButton(MessageSymbol, stringResource(R.string.message_person, hit.name), onMessage)
        }
    }
}

@Composable
private fun ContactButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick) { Icon(icon, label, tint = MaterialTheme.colorScheme.onSurface) }
}

/** The whole first character, also if it takes two code units (emoji). */
private fun String.firstLetter(): String =
    trim().let { if (it.isEmpty()) "" else String(Character.toChars(it.codePointAt(0))) }.uppercase()

/** Puts the result into the clipboard; Android 13 and later show that themselves. */
fun Context.copyResult(value: BigDecimal, locale: Locale) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, copyText(value, locale)))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
}

/** Opens another app's screen for a contact; does nothing without an app for it (a tablet without telephone). */
fun Context.startOutside(intent: Intent?) {
    try {
        startActivity((intent ?: return).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Log.w("SearchRows", "No app for ${intent?.action}")
    }
}
