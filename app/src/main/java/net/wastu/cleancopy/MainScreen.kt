@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package net.wastu.cleancopy

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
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
                    FilledTonalIconButton(onClick = { onOpenHistoryMedia(selectedHistory) },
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
                FilledTonalIconButton(onClick = { onTabSelected(1) }, shapes = IconButtonDefaults.shapes()) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                }
            }
        ) {
            HomePage(
                history = history,
                quickSettingsPromptDismissed = quickSettingsPromptDismissed,
                onCleanCurrentClipboard = onCleanCurrentClipboard,
                onChooseMedia = onChooseMedia,
                onEnterLink = onEnterLink,
                onAddQuickSettingsTile = onAddQuickSettingsTile,
                onDismissQuickSettingsPrompt = onDismissQuickSettingsPrompt,
                onHistorySelected = onHistorySelected
            )
        }
    }
}

/** A screen with a collapsing Expressive app bar and a centred, width-limited body. */
@Composable
private fun Page(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val background = MaterialTheme.colorScheme.surfaceContainer
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = background,
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                subtitle = subtitle?.let { { Text(it) } },
                navigationIcon = {
                    if (onBack != null) FilledTonalIconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = background, scrolledContainerColor = background),
                scrollBehavior = scroll
            )
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 640.dp).fillMaxSize()) { content() }
        }
    }
}

@Composable
private fun HomePage(
    history: List<ClipboardHistoryEntry>,
    quickSettingsPromptDismissed: Boolean,
    onCleanCurrentClipboard: () -> Unit,
    onChooseMedia: () -> Unit,
    onEnterLink: () -> Unit,
    onAddQuickSettingsTile: () -> Unit,
    onDismissQuickSettingsPrompt: () -> Unit,
    onHistorySelected: (ClipboardHistoryEntry) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(
                    label = "Clean clipboard",
                    onClick = onCleanCurrentClipboard,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Outlined.ContentPaste,
                    primary = true,
                    height = ButtonDefaults.LargeContainerHeight
                )
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourceTile(Icons.Outlined.Image, "Photos & videos", onChooseMedia, Modifier.weight(1f).fillMaxHeight())
                    SourceTile(Icons.Outlined.Link, "Enter link", onEnterLink, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }

        if (!quickSettingsPromptDismissed) {
            item {
                Box(Modifier.padding(top = 16.dp)) {
                    QuickSettingsPrompt(onAdd = onAddQuickSettingsTile, onDismiss = onDismissQuickSettingsPrompt)
                }
            }
        }

        if (history.isNotEmpty()) {
            item { SectionHeader("History") }
            itemsIndexed(history, key = { _, entry -> entry.clipboardUri }) { index, entry ->
                HistoryRow(entry, index, history.size, onClick = { onHistorySelected(entry) })
            }
        }
    }
}

/** A large tonal tile: icon above label, so long labels and large text still fit side by side. */
@Composable
private fun SourceTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(shape = MaterialTheme.shapes.extraLarge, pressedShape = MaterialTheme.shapes.medium),
        modifier = modifier.heightIn(min = 112.dp),
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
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
private fun HistoryRow(entry: ClipboardHistoryEntry, index: Int, count: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val status = when {
        !entry.processed -> "Not processed"
        entry.kind != MediaKind.LINK && entry.after.isNotEmpty() -> "Metadata remains"
        else -> null
    }
    SegmentedListItem(
        onClick = onClick,
        shapes = groupShapes(index, count),
        colors = groupColors(),
        leadingContent = {
            when (entry.kind) {
                MediaKind.IMAGE -> ShapeIcon(Icons.Outlined.Image, MaterialShapes.Square,
                    colors.primaryContainer, colors.onPrimaryContainer)
                MediaKind.VIDEO -> ShapeIcon(Icons.Outlined.Movie, MaterialShapes.Cookie9Sided,
                    colors.tertiaryContainer, colors.onTertiaryContainer)
                MediaKind.LINK -> ShapeIcon(Icons.Outlined.Link, MaterialShapes.Circle,
                    colors.secondaryContainer, colors.onSecondaryContainer)
            }
        },
        supportingContent = {
            Column {
                if (status != null) Text(status, color = colors.primary)
                Text(formatTime(entry.capturedAt))
            }
        }
    ) {
        Text(entry.sourceName, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                if (canCopy) ActionButton("Copy", onCopy, Modifier.weight(1f), Icons.Outlined.ContentCopy,
                    primary = true, enabled = !transferPending)
                ActionButton("Share", onShare, Modifier.weight(1f), Icons.Outlined.Share,
                    primary = !canCopy, enabled = !transferPending)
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
        SettingSwitch(0, 2, Icons.Outlined.DriveFileRenameOutline, "Sanitize filename", "Use numbered filenames",
            rewriteFilename, onRewriteFilenameChanged)
        SettingSwitch(1, 2, Icons.Outlined.Movie, "Compress videos", "H.264/AAC up to 720p",
            compressVideo, onCompressVideoChanged)

        SectionHeader("History")
        SettingSwitch(0, 1, Icons.Outlined.History, "Save cleaning history",
            "Keep recent results and metadata on this profile", historyEnabled, onHistoryEnabledChanged)

        SectionHeader("Links")
        val linkRows = if (linkCleaningEnabled) 2 else 1
        SettingSwitch(0, linkRows, Icons.Outlined.Link, "Clean links", "Remove tracking parameters",
            linkCleaningEnabled, onLinkCleaningEnabledChanged)
        if (linkCleaningEnabled) {
            SettingSwitch(1, linkRows, Icons.AutoMirrored.Outlined.OpenInNew, "Expand short links",
                "Uses a network connection", expandShortLinks, onExpandShortLinksChanged)
        }

        Text("CleanCopy ${BuildConfig.VERSION_NAME}", Modifier.padding(start = 16.dp, top = 16.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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
