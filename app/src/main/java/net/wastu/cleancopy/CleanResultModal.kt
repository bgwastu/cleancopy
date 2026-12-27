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
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
    val previewHeight = (maxHeight * 0.36f).coerceIn(104.dp, 240.dp)
    val headerSubtitle = if (result.kind != MediaKind.LINK && mediaItems.size == 1)
        mediaItems.first().sourceName else result.subtitle
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().heightIn(max = maxHeight).verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(result.title, style = MaterialTheme.typography.headlineSmallEmphasized)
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
                FilledTonalIconButton(onClick = onDismiss, shapes = IconButtonDefaults.shapes(), enabled = !busy) {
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
                ActionButton("Copy", onCopyToClipboard, Modifier.fillMaxWidth(), Icons.Outlined.ContentCopy,
                    primary = true, enabled = !busy)
                if (onShare != null || onOpenInBrowser != null) ResultActions {
                    if (onShare != null) ResultAction(Icons.Outlined.Share, "Share", onShare, enabled = !busy)
                    if (onOpenInBrowser != null) ResultAction(Icons.AutoMirrored.Outlined.OpenInNew,
                        if (LinkSanitizer.firstLink(result.cleanedText.orEmpty()) == result.cleanedText) "Open" else "Open first",
                        onOpenInBrowser, enabled = !busy)
                }
                val original = result.originalText?.takeUnless { it == result.cleanedText }
                if (original != null || result.removedDetails.isNotEmpty()) ResultDetails {
                    val count = result.removedDetails.size + if (original != null) 1 else 0
                    result.removedDetails.forEachIndexed { index, detail -> CleanupRow(index, count, detail) }
                    if (original != null) SelectionContainer {
                        GroupRow(count - 1, count, headline = original, overline = "Original")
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
                // Few apps accept a pasted video, so Share leads for video and Copy moves to the menu.
                val copy = onCopyMedia?.takeUnless { (item?.kind ?: result.kind) == MediaKind.VIDEO }
                val shareInRow = copy == null && mediaItems.size <= 1
                if (copy != null) {
                    ActionButton("Copy", { copy(current, false) }, Modifier.fillMaxWidth(), Icons.Outlined.ContentCopy,
                        primary = true, enabled = !busy)
                } else if (!shareInRow && onShareMedia != null) {
                    ActionButton("Share", { onShareMedia(current, false) }, Modifier.fillMaxWidth(), Icons.Outlined.Share,
                        primary = true, enabled = !busy)
                }
                ResultActions {
                    if (onShareMedia != null && (copy != null || shareInRow)) {
                        ResultAction(Icons.Outlined.Share, "Share", { onShareMedia(current, false) }, enabled = !busy,
                            primary = copy == null)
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
                    Text(if (converting) "Making H.264 copy…" else "Retrying files…", style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
                    MediaProgress(progress)
                    if (converting && onCancelConversion != null) {
                        TextButton(onClick = onCancelConversion, shapes = ButtonDefaults.shapes()) { Text("Cancel conversion") }
                    }
                } else if (busy) {
                    MediaProgress(null)
                }
                if (issues.isNotEmpty()) {
                    ResultDetails(if (issues.size == 1) "1 file failed" else "${issues.size} files failed") { MediaIssueList(issues) }
                    if (onRetry != null && !retrying) {
                        TextButton(onClick = onRetry, shapes = ButtonDefaults.shapes(), enabled = !busy) { Text("Retry failed files") }
                    }
                }
                if (item != null) ResultDetails {
                    val details = item.cleanedDetails.ifEmpty { listOf("No known metadata found") }
                    details.forEachIndexed { index, detail -> CleanupRow(index, details.size, detail) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultActions(content: @Composable FlowRowScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= (224 * LocalDensity.current.fontScale).dp) 2 else 1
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

@Composable
private fun ResultDetails(label: String = "Details", content: @Composable ColumnScope.() -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        TextButton(
            onClick = { expanded = !expanded },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
        ) {
            Text(label)
            Spacer(Modifier.width(4.dp))
            Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
        }
        if (expanded) content()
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
private fun CleanupRow(index: Int, count: Int, detail: String) {
    GroupRow(index, count, headline = detail,
        leading = { Icon(cleanupIcon(detail), contentDescription = null, tint = MaterialTheme.colorScheme.primary) })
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
