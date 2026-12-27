@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package net.wastu.cleancopy

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

enum class HistoryAccess { Checking, Ready, Expired, Unavailable }

@Composable
fun CleanCopyApp(
    selectedTab: Int,
    history: List<ClipboardHistoryEntry>,
    historyEnabled: Boolean,
    rewriteFilename: Boolean,
    compressVideo: Boolean,
    selectedHistory: ClipboardHistoryEntry?,
    historyAccess: HistoryAccess,
    historyActionPending: Boolean,
    linkCleaningEnabled: Boolean,
    expandShortLinks: Boolean,
    quickSettingsPromptDismissed: Boolean,
    onTabSelected: (Int) -> Unit,
    onCleanCurrentClipboard: () -> Unit,
    onChooseMedia: () -> Unit,
    onTakePhoto: () -> Unit,
    onEnterLink: () -> Unit,
    onHistorySelected: (ClipboardHistoryEntry) -> Unit,
    onHistoryBack: () -> Unit,
    onOpenHistoryMedia: (ClipboardHistoryEntry) -> Unit,
    onCopyHistoryMedia: (ClipboardHistoryEntry) -> Unit,
    onShareHistoryMedia: (ClipboardHistoryEntry) -> Unit,
    onHistoryEnabledChanged: (Boolean) -> Unit,
    onRewriteFilenameChanged: (Boolean) -> Unit,
    onCompressVideoChanged: (Boolean) -> Unit,
    onLinkCleaningEnabledChanged: (Boolean) -> Unit,
    onExpandShortLinksChanged: (Boolean) -> Unit,
    onAddQuickSettingsTile: () -> Unit,
    onDismissQuickSettingsPrompt: () -> Unit
) {
    BackHandler(enabled = selectedTab == 1) { onTabSelected(0) }
    BackHandler(enabled = selectedHistory != null && selectedTab == 0, onBack = onHistoryBack)
    when {
        selectedTab == 1 -> Page(title = "Settings", onBack = { onTabSelected(0) }) {
            SettingsPage(
                rewriteFilename = rewriteFilename,
                compressVideo = compressVideo,
                historyEnabled = historyEnabled,
                linkCleaningEnabled = linkCleaningEnabled,
                expandShortLinks = expandShortLinks,
                onRewriteFilenameChanged = onRewriteFilenameChanged,
                onCompressVideoChanged = onCompressVideoChanged,
                onHistoryEnabledChanged = onHistoryEnabledChanged,
                onLinkCleaningEnabledChanged = onLinkCleaningEnabledChanged,
                onExpandShortLinksChanged = onExpandShortLinksChanged
            )
        }
        selectedHistory != null -> Page(
            title = selectedHistory.sourceName,
            subtitle = formatTime(selectedHistory.capturedAt),
            onBack = onHistoryBack,
            actions = {
                if (historyAccess == HistoryAccess.Ready) {
                    IconButton(onClick = { onOpenHistoryMedia(selectedHistory) },
                        shapes = IconButtonDefaults.shapes(), enabled = !historyActionPending) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Open result")
                    }
                }
            }
        ) {
            HistoryDetailPage(
                entry = selectedHistory,
                access = historyAccess,
                transferPending = historyActionPending,
                onCopy = { onCopyHistoryMedia(selectedHistory) },
                onShare = { onShareHistoryMedia(selectedHistory) },
                onChooseMedia = onChooseMedia
            )
        }
        else -> Page(
            title = "CleanCopy",
            actions = {
                IconButton(onClick = { onTabSelected(1) }, shapes = IconButtonDefaults.shapes()) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                }
            }
        ) {
            HomePage(
                history = history,
                historyEnabled = historyEnabled,
                rewriteFilename = rewriteFilename,
                compressVideo = compressVideo,
                linkCleaningEnabled = linkCleaningEnabled,
                expandShortLinks = expandShortLinks,
                quickSettingsPromptDismissed = quickSettingsPromptDismissed,
                onCleanCurrentClipboard = onCleanCurrentClipboard,
                onChooseMedia = onChooseMedia,
                onTakePhoto = onTakePhoto,
                onEnterLink = onEnterLink,
                onRewriteFilenameChanged = onRewriteFilenameChanged,
                onCompressVideoChanged = onCompressVideoChanged,
                onExpandShortLinksChanged = onExpandShortLinksChanged,
                onAddQuickSettingsTile = onAddQuickSettingsTile,
                onDismissQuickSettingsPrompt = onDismissQuickSettingsPrompt,
                onHistorySelected = onHistorySelected
            )
        }
    }
}

/** A screen with a standard app bar and a centred, width-limited body. */
@Composable
private fun Page(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit
) {
    val background = MaterialTheme.colorScheme.surfaceContainer
    val colors = TopAppBarDefaults.topAppBarColors(containerColor = background)
    val heading: @Composable () -> Unit = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    val back: @Composable () -> Unit = {
        if (onBack != null) IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
        }
    }
    Scaffold(
        containerColor = background,
        topBar = {
            if (subtitle == null) TopAppBar(title = heading, navigationIcon = back, actions = actions, colors = colors)
            else TopAppBar(title = heading, subtitle = { Text(subtitle) }, navigationIcon = back, actions = actions,
                colors = colors)
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 640.dp).fillMaxSize()) { content() }
        }
    }
}

@Composable
private fun HistoryDetailPage(
    entry: ClipboardHistoryEntry,
    access: HistoryAccess,
    transferPending: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onChooseMedia: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        if (entry.kind != MediaKind.LINK) {
            when (access) {
                HistoryAccess.Checking -> MediaProgress(null)
                HistoryAccess.Ready -> Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceBright,
                    shape = MaterialTheme.shapes.extraLarge) {
                    CleanMediaPreview(Uri.parse(entry.clipboardUri), entry.kind, entry.sourceName,
                        Modifier.fillMaxWidth().height(240.dp))
                }
                HistoryAccess.Expired, HistoryAccess.Unavailable -> GroupRow(
                    index = 0,
                    count = 1,
                    headline = if (access == HistoryAccess.Expired) "Export expired" else "File unavailable",
                    trailing = {
                        FilledTonalButton(onClick = onChooseMedia, shapes = ButtonDefaults.shapes()) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Choose files")
                        }
                    }
                )
            }
        }
        if (access == HistoryAccess.Ready) {
            // Few apps accept a pasted video, so history only offers to share one.
            val canCopy = entry.kind == MediaKind.LINK || (entry.kind == MediaKind.IMAGE && ClipboardHelper.canCopyMedia)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton("Share", onShare, Modifier.weight(1f), Icons.Outlined.Share,
                    primary = true, enabled = !transferPending)
                if (canCopy) ActionButton("Copy", onCopy, Modifier.weight(1f), Icons.Outlined.ContentCopy,
                    enabled = !transferPending)
            }
            if (transferPending) MediaProgress(null)
        }
        if (entry.kind == MediaKind.LINK) {
            MetadataGroup("Cleaned links", entry.after)
            MetadataGroup("Original links", entry.before)
        } else {
            MetadataGroup("Remaining metadata", entry.after)
            if (entry.before.isNotEmpty()) MetadataGroup("Original metadata", entry.before)
            else Text("No original metadata recorded", Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MetadataGroup(title: String, fields: List<MetadataField>) {
    if (fields.isEmpty()) return
    SectionHeader(title)
    fields.forEachIndexed { index, field -> GroupRow(index, fields.size, headline = field.value, overline = field.label) }
}

@Composable
private fun SettingsPage(
    rewriteFilename: Boolean,
    compressVideo: Boolean,
    historyEnabled: Boolean,
    linkCleaningEnabled: Boolean,
    expandShortLinks: Boolean,
    onRewriteFilenameChanged: (Boolean) -> Unit,
    onCompressVideoChanged: (Boolean) -> Unit,
    onHistoryEnabledChanged: (Boolean) -> Unit,
    onLinkCleaningEnabledChanged: (Boolean) -> Unit,
    onExpandShortLinksChanged: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        SectionHeader("Output")
        OutputOptions(2, rewriteFilename, compressVideo, onRewriteFilenameChanged, onCompressVideoChanged)

        SectionHeader("History")
        SettingSwitch(0, 1, Icons.Outlined.History, "Save cleaning history",
            "Keep recent results and metadata on this profile", historyEnabled, onHistoryEnabledChanged)

        SectionHeader("Links")
        val linkRows = if (linkCleaningEnabled) 2 else 1
        SettingSwitch(0, linkRows, Icons.Outlined.Link, "Clean links", "Remove tracking parameters",
            linkCleaningEnabled, onLinkCleaningEnabledChanged)
        if (linkCleaningEnabled) {
            ShortLinkOption(1, linkRows, expandShortLinks, onExpandShortLinksChanged)
        }

        Text("CleanCopy ${BuildConfig.VERSION_NAME}", Modifier.padding(start = 16.dp, top = 16.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The two media options, as the first rows of a group of [count]. */
@Composable
internal fun OutputOptions(
    count: Int,
    rewriteFilename: Boolean,
    compressVideo: Boolean,
    onRewriteFilenameChanged: (Boolean) -> Unit,
    onCompressVideoChanged: (Boolean) -> Unit
) {
    SettingSwitch(0, count, Icons.Outlined.DriveFileRenameOutline, "Rename files", "Numbers replace the original names",
        rewriteFilename, onRewriteFilenameChanged)
    SettingSwitch(1, count, Icons.Outlined.Movie, "Compress videos", "Smaller files, up to 720p",
        compressVideo, onCompressVideoChanged)
}

@Composable
internal fun ShortLinkOption(index: Int, count: Int, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    SettingSwitch(index, count, Icons.AutoMirrored.Outlined.OpenInNew, "Expand short links",
        "Finds the full address online", checked, onCheckedChange)
}

@Composable
private fun SettingSwitch(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    supporting: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    SegmentedListItem(
        onClick = { onCheckedChange(!checked) },
        shapes = groupShapes(index, count),
        colors = groupColors(),
        modifier = Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
        leadingContent = { ShapeIcon(icon) },
        supportingContent = { Text(supporting) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = null, thumbContent = {
                Icon(if (checked) Icons.Outlined.Check else Icons.Outlined.Close, contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize))
            })
        }
    ) {
        Text(title)
    }
}

private fun formatTime(timestamp: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestamp))
