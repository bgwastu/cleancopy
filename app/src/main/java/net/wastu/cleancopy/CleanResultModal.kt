package net.wastu.cleancopy

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class CleanResultData(
    val title: String = "Clean result",
    val subtitle: String = "",
    val kind: MediaKind = MediaKind.IMAGE,
    val primaryUri: Uri? = null,
    val cleanedText: String? = null,
    val originalText: String? = null,
    val sourceName: String = "",
    val removedCount: Int = 0,
    val removedDetails: List<String> = emptyList(),
    val wasAlreadyClean: Boolean = false,
    val isSaved: Boolean = false,
    val historyId: Long? = null,
    val warning: String? = null
)

data class CleanResultMediaItem(
    val uri: Uri,
    val sourceName: String,
    val kind: MediaKind,
    val cleanedDetails: List<String> = emptyList(),
    val compatible: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanResultModal(
    result: CleanResultData,
    onDismiss: () -> Unit,
    onCopyToClipboard: () -> Unit,
    mediaItems: List<CleanResultMediaItem> = emptyList(),
    onCopyMedia: ((Int, Boolean) -> Unit)? = null,
    onSaveMedia: ((Int, Boolean) -> Unit)? = null,
    onShareMedia: ((Int, Boolean) -> Unit)? = null,
    onOpenInBrowser: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    busy: Boolean = false,
    saving: Boolean = false,
    saveAllAvailable: Boolean = true,
    converting: Boolean = false,
    progress: Float? = null,
    onConvert: ((Int) -> Unit)? = null,
    onCancelConversion: (() -> Unit)? = null,
    issues: List<MediaIssue> = emptyList(),
    retrying: Boolean = false,
    onRetry: (() -> Unit)? = null
) {
    val pager = rememberPagerState(pageCount = { mediaItems.size.coerceAtLeast(1) })
    val current = pager.currentPage.coerceIn(0, (mediaItems.size - 1).coerceAtLeast(0))
    val item = mediaItems.getOrNull(current)
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true,
        confirmValueChange = { !busy || it != SheetValue.Hidden })
    val maxHeight = with(LocalDensity.current) { (LocalWindowInfo.current.containerSize.height * 0.9f).toDp() }
    val previewHeight = (maxHeight * 0.36f).coerceIn(104.dp, 232.dp)
    val headerSubtitle = if (result.kind != MediaKind.LINK && mediaItems.size == 1)
        mediaItems.first().sourceName else result.subtitle
    val actionShape = MaterialTheme.shapes.large
    val actionModifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().heightIn(max = maxHeight).verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(result.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    if (headerSubtitle.isNotBlank()) Text(headerSubtitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (item?.kind == MediaKind.VIDEO && !item.compatible && onConvert != null) {
                    var menuOpen by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menuOpen = true }, enabled = !busy && !retrying) {
                            Icon(Icons.Outlined.MoreVert, "Video options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("Make H.264 copy") }, onClick = {
                                menuOpen = false
                                onConvert(current)
                            })
                        }
                    }
                }
                IconButton(onClick = onDismiss, enabled = !busy) { Icon(Icons.Outlined.Close, "Close result") }
            }
            if (result.warning != null) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                    Text(result.warning, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            if (result.kind == MediaKind.LINK) {
                Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                    SelectionContainer {
                        Text(result.cleanedText.orEmpty(), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Button(onClick = onCopyToClipboard, modifier = actionModifier, shape = actionShape, enabled = !busy) {
                    ActionLabel(Icons.Outlined.ContentCopy, "Copy")
                }
                if (onShare != null || onOpenInBrowser != null) ResultActions {
                    if (onShare != null) ResultAction(Icons.Outlined.Share, "Share", onShare, enabled = !busy)
                    if (onOpenInBrowser != null) ResultAction(Icons.AutoMirrored.Outlined.OpenInNew,
                        if (LinkSanitizer.firstLink(result.cleanedText.orEmpty()) == result.cleanedText) "Open" else "Open first",
                        onOpenInBrowser, enabled = !busy)
                }
                val original = result.originalText?.takeUnless { it == result.cleanedText }
                if (original != null || result.removedDetails.isNotEmpty()) ResultDetails {
                    if (result.removedDetails.isNotEmpty()) CleanupRows(result.removedDetails)
                    if (original != null) {
                        Text("Original", style = MaterialTheme.typography.labelLarge)
                        SelectionContainer { Text(original, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            } else {
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().height(previewHeight)) {
                    if (mediaItems.size > 1) {
                        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { index ->
                            val item = mediaItems[index]
                            CleanMediaPreview(item.uri, item.kind, item.sourceName, Modifier.fillMaxSize(), active = index == current)
                        }
                    } else {
                        CleanMediaPreview(mediaItems.firstOrNull()?.uri ?: result.primaryUri, result.kind, result.sourceName,
                            Modifier.fillMaxSize())
                    }
                }
                if (mediaItems.size > 1) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item?.sourceName.orEmpty(), style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${current + 1} of ${mediaItems.size}", style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val primaryShare = onShareMedia?.takeIf { (item?.kind ?: result.kind) == MediaKind.VIDEO || onCopyMedia == null }
                if (primaryShare != null) {
                    Button(onClick = { primaryShare(current, false) },
                        modifier = actionModifier, shape = actionShape, enabled = !busy) {
                        ActionLabel(Icons.Outlined.Share, "Share")
                    }
                } else if (onCopyMedia != null) {
                    Button(onClick = { onCopyMedia(current, false) },
                        modifier = actionModifier, shape = actionShape, enabled = !busy) {
                        ActionLabel(Icons.Outlined.ContentCopy, "Copy")
                    }
                }
                ResultActions {
                    if (primaryShare != null && onCopyMedia != null) {
                        ResultAction(Icons.Outlined.ContentCopy, "Copy", { onCopyMedia(current, false) }, enabled = !busy)
                    }
                    if (primaryShare == null && onShareMedia != null) {
                        ResultAction(Icons.Outlined.Share, "Share", { onShareMedia(current, false) }, enabled = !busy)
                    }
                    val saveAll = saveAllAvailable && mediaItems.size > 1
                    if (onSaveMedia != null) {
                        val label = when {
                            saving -> "Saving…"
                            saveAll -> "Save all"
                            !saveAllAvailable -> "Save as"
                            else -> "Save"
                        }
                        ResultAction(Icons.Outlined.FileDownload, label, { onSaveMedia(current, saveAll) }, enabled = !busy)
                    }
                    if (onShareMedia != null && mediaItems.size > 1) {
                        ResultAction(Icons.Outlined.Share, "Share all", { onShareMedia(current, true) }, enabled = !busy)
                    }
                }
                if (converting || retrying) {
                    Text(if (converting) "Making H.264 copy…" else "Retrying files…", style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    MediaProgress(progress)
                    if (converting && onCancelConversion != null) TextButton(onClick = onCancelConversion) { Text("Cancel conversion") }
                } else if (busy) {
                    MediaProgress(null)
                }
                if (issues.isNotEmpty()) {
                    ResultDetails(if (issues.size == 1) "1 file failed" else "${issues.size} files failed") { MediaIssueList(issues) }
                    if (onRetry != null && !retrying) TextButton(onClick = onRetry, enabled = !busy) { Text("Retry failed files") }
                }
                if (item != null) ResultDetails {
                    CleanupRows(item.cleanedDetails.ifEmpty { listOf("No known metadata found") })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ResultActions(content: @Composable FlowRowScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= (224 * LocalDensity.current.fontScale).dp) 2 else 1
        FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = columns,
            horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
internal fun RowScope.ResultAction(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.large, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        ActionLabel(icon, label)
    }
}

@Composable
private fun ActionLabel(icon: ImageVector, label: String) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(6.dp))
    Text(label)
}

@Composable
private fun ResultDetails(label: String = "Details", content: @Composable ColumnScope.() -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        TextButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" },
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            Text(label)
            Spacer(Modifier.width(4.dp))
            Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
        }
        if (expanded) Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.medium) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
        }
    }
}

@Composable
internal fun MediaProgress(progress: Float?) {
    if (progress == null) LinearProgressIndicator(Modifier.fillMaxWidth())
    else LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun MediaIssueList(issues: List<MediaIssue>) {
    for (issue in issues) {
        ListItem(
            headlineContent = { Text(issue.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            supportingContent = { Text(issue.message) },
            leadingContent = { Icon(Icons.Outlined.WarningAmber, null, tint = MaterialTheme.colorScheme.error) },
            colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
        )
    }
}

@Composable
private fun CleanupRows(details: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        details.forEach { detail ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(cleanupIcon(detail), contentDescription = null, modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f))
            }
        }
    }
}

private fun cleanupIcon(detail: String): ImageVector {
    val text = detail.lowercase()
    return when {
        "could not" in text || "incomplete" in text || "remain" in text -> Icons.Outlined.WarningAmber
        "no known" in text -> Icons.Outlined.Info
        text.startsWith("removed ") -> Icons.Outlined.LinkOff
        "location" in text || "gps" in text -> Icons.Outlined.LocationOff
        "camera" in text || "lens" in text -> Icons.Outlined.PhotoCamera
        "date" in text || "timestamp" in text -> Icons.Outlined.Schedule
        "label" in text || "creator" in text -> Icons.Outlined.Badge
        "filename" in text -> Icons.Outlined.DriveFileRenameOutline
        "heic" in text || "image" in text || "jpeg" in text -> Icons.Outlined.Image
        "video" in text || "compressed" in text || "converted" in text -> Icons.Outlined.Movie
        "section" in text || "embedded" in text -> Icons.Outlined.CleaningServices
        else -> Icons.Outlined.Tune
    }
}
