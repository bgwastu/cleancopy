@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package net.wastu.cleancopy

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.text.format.DateUtils
import android.view.textclassifier.TextClassifier
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun HomePage(
    history: List<ClipboardHistoryEntry>,
    historyEnabled: Boolean,
    rewriteFilename: Boolean,
    compressVideo: Boolean,
    linkCleaningEnabled: Boolean,
    expandShortLinks: Boolean,
    quickSettingsPromptDismissed: Boolean,
    onCleanCurrentClipboard: () -> Unit,
    onChooseMedia: () -> Unit,
    onTakePhoto: () -> Unit,
    onEnterLink: () -> Unit,
    onRewriteFilenameChanged: (Boolean) -> Unit,
    onCompressVideoChanged: (Boolean) -> Unit,
    onExpandShortLinksChanged: (Boolean) -> Unit,
    onAddQuickSettingsTile: () -> Unit,
    onDismissQuickSettingsPrompt: () -> Unit,
    onHistorySelected: (ClipboardHistoryEntry) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ClipboardCard(onCleanCurrentClipboard)
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tile = Modifier.weight(1f).fillMaxHeight()
                    SourceTile(Icons.Outlined.PhotoLibrary, "Photos & videos", onChooseMedia, tile)
                    SourceTile(Icons.Outlined.PhotoCamera, "Camera", onTakePhoto, tile)
                    SourceTile(Icons.Outlined.Link, "Link", onEnterLink, tile)
                }
            }
        }

        item { SectionHeader("Options") }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OptionToggle("Sanitize filename", rewriteFilename, onRewriteFilenameChanged)
                OptionToggle("Compress videos", compressVideo, onCompressVideoChanged)
                if (linkCleaningEnabled) OptionToggle("Expand short links", expandShortLinks, onExpandShortLinksChanged)
            }
        }

        if (!quickSettingsPromptDismissed) {
            item {
                Box(Modifier.padding(top = 16.dp)) {
                    QuickSettingsPrompt(onAdd = onAddQuickSettingsTile, onDismiss = onDismissQuickSettingsPrompt)
                }
            }
        }

        if (historyEnabled) {
            item { SectionHeader("Recent") }
            if (history.isEmpty()) item { EmptyHistory() }
            else itemsIndexed(history, key = { _, entry -> entry.clipboardUri }) { index, entry ->
                HistoryRow(entry, index, history.size, onClick = { onHistorySelected(entry) })
            }
        }
    }
}

private enum class ClipKind(val label: String, val icon: ImageVector) {
    Empty("Nothing yet", Icons.Outlined.ContentPaste),
    Link("A link", Icons.Outlined.Link),
    Photo("A photo", Icons.Outlined.Image),
    Video("A video", Icons.Outlined.Movie),
    Media("Photos and videos", Icons.Outlined.PhotoLibrary),
    Text("Text", Icons.Outlined.ContentPaste)
}

/** Judges the clip by its type only, so the content isn't read and Android shows no paste notice. */
private fun clipKind(description: ClipDescription?): ClipKind {
    if (description == null) return ClipKind.Empty
    val video = description.hasMimeType("video/*")
    val image = description.hasMimeType("image/*")
    return when {
        video && image -> ClipKind.Media
        video -> ClipKind.Video
        image -> ClipKind.Photo
        Build.VERSION.SDK_INT >= 31 && description.classificationStatus == ClipDescription.CLASSIFICATION_COMPLETE &&
            description.getConfidenceScore(TextClassifier.TYPE_URL) > 0.5f -> ClipKind.Link
        else -> ClipKind.Text
    }
}

/** Null until the window has focus, which Android requires before an app may look at the clipboard. */
@Composable
private fun rememberClipKind(): ClipKind? {
    val context = LocalContext.current
    val focused = LocalWindowInfo.current.isWindowFocused
    var kind by remember { mutableStateOf<ClipKind?>(null) }
    DisposableEffect(focused) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        fun read() {
            kind = clipKind(runCatching { clipboard.primaryClipDescription }.getOrNull())
        }
        val listener = ClipboardManager.OnPrimaryClipChangedListener { read() }
        if (focused) {
            read()
            clipboard.addPrimaryClipChangedListener(listener)
        }
        onDispose { clipboard.removePrimaryClipChangedListener(listener) }
    }
    return kind
}

@Composable
private fun ClipboardCard(onClean: () -> Unit) {
    val kind = rememberClipKind()
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = colors.primaryContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ShapeIcon((kind ?: ClipKind.Empty).icon, MaterialShapes.Cookie9Sided, colors.primary, colors.onPrimary,
                    size = 56.dp)
                Column {
                    Text("On your clipboard", style = MaterialTheme.typography.labelLarge, color = colors.onPrimaryContainer)
                    Text(kind?.label ?: "…", style = MaterialTheme.typography.titleLarge, color = colors.onPrimaryContainer)
                }
            }
            ActionButton("Clean clipboard", onClean, Modifier.fillMaxWidth(), Icons.Outlined.CleaningServices,
                primary = true)
        }
    }
}

@Composable
private fun SourceTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(shape = MaterialTheme.shapes.large, pressedShape = MaterialTheme.shapes.small),
        modifier = modifier.heightIn(min = 80.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun OptionToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    ToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        icon = if (checked) {
            { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
        } else null,
        colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceBright)
    ) {
        Text(label)
    }
}

@Composable
private fun QuickSettingsPrompt(onAdd: () -> Unit, onDismiss: () -> Unit) {
    SegmentedListItem(
        onClick = onAdd,
        shapes = groupShapes(0, 1),
        colors = groupColors(),
        leadingContent = { ShapeIcon(painterResource(R.drawable.ic_clean_copy_mark), MaterialShapes.Cookie9Sided) },
        supportingContent = { Text("Tap to add") },
        trailingContent = {
            IconButton(onClick = onDismiss, shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Outlined.Close, contentDescription = "Dismiss Quick Settings prompt")
            }
        }
    ) {
        Text("Quick Settings tile")
    }
}

@Composable
private fun EmptyHistory() {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = colors.surfaceBright) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ShapeIcon(Icons.Outlined.History, MaterialShapes.SoftBurst, colors.tertiaryContainer,
                colors.onTertiaryContainer, size = 64.dp)
            Text("Nothing cleaned yet", style = MaterialTheme.typography.titleMedium)
            Text("You can also share files and links to CleanCopy from any app", textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun HistoryRow(entry: ClipboardHistoryEntry, index: Int, count: Int, onClick: () -> Unit) {
    val status = when {
        !entry.processed -> "Not processed"
        entry.kind != MediaKind.LINK && entry.after.isNotEmpty() -> "Metadata remains"
        else -> null
    }
    val kind = when (entry.kind) {
        MediaKind.IMAGE -> "Photo"
        MediaKind.VIDEO -> "Video"
        MediaKind.LINK -> "Link"
    }
    val now = System.currentTimeMillis()
    val age = if (now - entry.capturedAt < DateUtils.MINUTE_IN_MILLIS) "Just now" else DateUtils
        .getRelativeTimeSpanString(entry.capturedAt, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE)
        .toString()
    // A cleaned link says more than the stored name "Cleaned links".
    val title = if (entry.kind == MediaKind.LINK)
        entry.clipboardUri.substringAfter("://").removePrefix("www.") else entry.sourceName
    SegmentedListItem(
        onClick = onClick,
        shapes = groupShapes(index, count),
        colors = groupColors(),
        leadingContent = { HistoryThumbnail(entry) },
        supportingContent = {
            Text(listOfNotNull(kind, age, status).joinToString(" · "), maxLines = 2)
        }
    ) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The cleaned picture or first video frame, falling back to an icon for links and expired files. */
@Composable
private fun HistoryThumbnail(entry: ClipboardHistoryEntry) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val picture by produceState<Bitmap?>(null, entry.clipboardUri) {
        value = if (entry.kind == MediaKind.LINK) null else withContext(Dispatchers.IO) {
            thumbnail(context, Uri.parse(entry.clipboardUri), entry.kind)
        }
    }
    val (icon, container, content) = when (entry.kind) {
        MediaKind.IMAGE -> Triple(Icons.Outlined.Image, colors.primaryContainer, colors.onPrimaryContainer)
        MediaKind.VIDEO -> Triple(Icons.Outlined.Movie, colors.tertiaryContainer, colors.onTertiaryContainer)
        MediaKind.LINK -> Triple(Icons.Outlined.Link, colors.secondaryContainer, colors.onSecondaryContainer)
    }
    Box(Modifier.size(56.dp).clip(MaterialTheme.shapes.medium).background(container), contentAlignment = Alignment.Center) {
        val bitmap = picture
        if (bitmap == null) Icon(icon, contentDescription = null, tint = content)
        else {
            Image(bitmap.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize())
            if (entry.kind == MediaKind.VIDEO) {
                Surface(shape = MaterialShapes.Circle.toShape(), color = colors.scrim.copy(alpha = 0.5f)) {
                    Icon(Icons.Outlined.Movie, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.padding(4.dp).size(16.dp))
                }
            }
        }
    }
}

private fun thumbnail(context: Context, uri: Uri, kind: MediaKind): Bitmap? {
    if (kind == MediaKind.IMAGE) return decodeCleanPreview(context, uri, maxSize = 200)
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        if (Build.VERSION.SDK_INT >= 27) retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 200, 200)
        else retriever.frameAtTime
    } catch (_: Exception) {
        null
    } finally {
        retriever.release()
    }
}
