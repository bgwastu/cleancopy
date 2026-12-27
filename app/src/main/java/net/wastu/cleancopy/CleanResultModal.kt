@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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
    val compatible: Boolean = false,
    val editable: Boolean = false
)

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
    onRetry: (() -> Unit)? = null,
    initialPage: Int = 0,
    onEdit: ((Int) -> Unit)? = null
) {
    val pager = rememberPagerState(initialPage = initialPage, pageCount = { mediaItems.size.coerceAtLeast(1) })
    val current = pager.currentPage.coerceIn(0, (mediaItems.size - 1).coerceAtLeast(0))
    val item = mediaItems.getOrNull(current)
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true,
        confirmValueChange = { !busy || it != SheetValue.Hidden })
    val maxHeight = with(LocalDensity.current) { (LocalWindowInfo.current.containerSize.height * 0.9f).toDp() }
    val previewHeight = (maxHeight * 0.3f).coerceIn(104.dp, 220.dp)
    val headerSubtitle = if (result.kind != MediaKind.LINK && mediaItems.size == 1)
        mediaItems.first().sourceName else result.subtitle
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().heightIn(max = maxHeight).padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(result.title, style = MaterialTheme.typography.titleLarge)
                    if (headerSubtitle.isNotBlank()) Text(headerSubtitle, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                val copyFromMenu = onCopyMedia?.takeIf { item?.kind == MediaKind.VIDEO }
                val convertFromMenu = onConvert?.takeIf { item?.kind == MediaKind.VIDEO && !item.compatible }
                if (copyFromMenu != null || convertFromMenu != null) {
                    var menuOpen by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menuOpen = true }, shapes = IconButtonDefaults.shapes(),
                            enabled = !busy && !retrying) {
                            Icon(Icons.Outlined.MoreVert, "Video options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false },
                            shape = MaterialTheme.shapes.large) {
                            if (copyFromMenu != null) DropdownMenuItem(text = { Text("Copy video") },
                                leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) }, onClick = {
                                    menuOpen = false
                                    copyFromMenu(current, false)
                                })
                            if (convertFromMenu != null) DropdownMenuItem(text = { Text("Make H.264 copy") },
                                leadingIcon = { Icon(Icons.Outlined.Movie, null) }, onClick = {
                                    menuOpen = false
                                    convertFromMenu(current)
                                })
                        }
                    }
                }
                IconButton(onClick = onDismiss, shapes = IconButtonDefaults.shapes(), enabled = !busy) {
                    Icon(Icons.Outlined.Close, "Close result")
                }
            }
            if (result.warning != null) {
                Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.large) {
                    Text(result.warning, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (result.kind == MediaKind.LINK) {
                Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceBright,
                    shape = MaterialTheme.shapes.large) {
                    SelectionContainer {
                        Text(result.cleanedText.orEmpty(), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                val original = result.originalText?.takeUnless { it == result.cleanedText }
                if (original != null || result.removedDetails.isNotEmpty()) DetailsCard {
                    result.removedDetails.forEach { CleanupRow(it) }
                    if (original != null) Column {
                        Text("Original", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SelectionContainer { Text(original, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            } else {
                Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceBright,
                    modifier = Modifier.fillMaxWidth().height(previewHeight)) {
                    if (mediaItems.size > 1) {
                        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { index ->
                            val page = mediaItems[index]
                            CleanMediaPreview(page.uri, page.kind, page.sourceName, Modifier.fillMaxSize(), active = index == current)
                        }
                    } else {
                        CleanMediaPreview(mediaItems.firstOrNull()?.uri ?: result.primaryUri, result.kind, result.sourceName,
                            Modifier.fillMaxSize())
                    }
                }
                if (mediaItems.size > 1) Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(item?.sourceName.orEmpty(), style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${current + 1} of ${mediaItems.size}", style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (item != null) DetailsCard {
                    item.cleanedDetails.ifEmpty { listOf("No known metadata found") }.forEach { CleanupRow(it) }
                }
                if (issues.isNotEmpty()) {
                    SectionHeader(if (issues.size == 1) "1 file failed" else "${issues.size} files failed")
                    MediaIssueList(issues)
                    if (onRetry != null && !retrying) {
                        TextButton(onClick = onRetry, shapes = ButtonDefaults.shapes(), enabled = !busy) { Text("Retry failed files") }
                    }
                }
            }
        }
        // Share always leads. Everything else sits in one row under it.
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (result.kind == MediaKind.LINK) {
                if (onShare != null) ActionButton("Share", onShare, Modifier.fillMaxWidth(), Icons.Outlined.Share,
                    primary = true, enabled = !busy)
                ResultActions(count = if (onOpenInBrowser != null) 2 else 1) {
                    ResultAction(Icons.Outlined.ContentCopy, "Copy", onCopyToClipboard, enabled = !busy)
                    if (onOpenInBrowser != null) ResultAction(Icons.AutoMirrored.Outlined.OpenInNew,
                        if (LinkSanitizer.firstLink(result.cleanedText.orEmpty()) == result.cleanedText) "Open" else "Open first",
                        onOpenInBrowser, enabled = !busy)
                }
            } else {
                if (onShareMedia != null) ActionButton("Share", { onShareMedia(current, false) }, Modifier.fillMaxWidth(),
                    Icons.Outlined.Share, primary = true, enabled = !busy)
                val edit = onEdit?.takeIf { item?.editable == true }
                // Few apps accept a pasted video, so its Copy lives in the menu.
                val copy = onCopyMedia?.takeUnless { item?.kind == MediaKind.VIDEO }
                val several = mediaItems.size > 1
                ResultActions(count = listOf(edit != null, copy != null, onSaveMedia != null,
                    several && onShareMedia != null).count { it }) {
                    if (edit != null) ResultAction(Icons.Outlined.Edit, "Edit", { edit(current) }, enabled = !busy && !retrying)
                    if (copy != null) ResultAction(Icons.Outlined.ContentCopy, "Copy", { copy(current, false) }, enabled = !busy)
                    val saveAll = saveAllAvailable && several
                    if (onSaveMedia != null) {
                        val label = when {
                            saving -> "Saving…"
                            saveAll -> "Save all"
                            !saveAllAvailable -> "Save as"
                            else -> "Save"
                        }
                        ResultAction(Icons.Outlined.FileDownload, label, { onSaveMedia(current, saveAll) }, enabled = !busy)
                    }
                    if (several && onShareMedia != null) {
                        ResultAction(Icons.Outlined.Share, "Share all", { onShareMedia(current, true) }, enabled = !busy)
                    }
                }
                if (converting || retrying) {
                    Text(if (converting) "Making H.264 copy…" else "Retrying files…", style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
                    MediaProgress(progress)
                    if (converting && onCancelConversion != null) {
                        TextButton(onClick = onCancelConversion, shapes = ButtonDefaults.shapes()) { Text("Cancel conversion") }
                    }
                } else if (busy) {
                    MediaProgress(null)
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultActions(count: Int, content: @Composable FlowRowScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Three fit side by side on a normal phone; four read better as two rows of two.
        val roomy = maxWidth >= (300 * LocalDensity.current.fontScale).dp
        val columns = if (count == 3 && roomy) 3 else if (maxWidth >= (224 * LocalDensity.current.fontScale).dp) 2 else 1
        FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = columns,
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content)
    }
}

@Composable
private fun RowScope.ResultAction(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean,
    primary: Boolean = false) {
    ActionButton(label, onClick, Modifier.weight(1f), icon, primary = primary, enabled = enabled)
}

/** What was removed, shown in full. */
@Composable
private fun DetailsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceBright, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Cleanup details", style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
internal fun MediaProgress(progress: Float?) {
    if (progress == null) LinearWavyProgressIndicator(Modifier.fillMaxWidth())
    else LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun MediaIssueList(issues: List<MediaIssue>) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        issues.forEachIndexed { index, issue ->
            GroupRow(index, issues.size, headline = issue.name, supporting = issue.message,
                leading = { Icon(Icons.Outlined.WarningAmber, null, tint = MaterialTheme.colorScheme.error) })
        }
    }
}

@Composable
private fun CleanupRow(detail: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(cleanupIcon(detail), contentDescription = null, modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f))
    }
}

private fun cleanupIcon(detail: String): ImageVector {
    val text = detail.lowercase()
    return when {
        "edited" in text -> Icons.Outlined.Edit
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
