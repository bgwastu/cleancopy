package net.wastu.cleancopy

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

enum class HistoryAccess { Checking, Ready, Expired, Unavailable }

@OptIn(ExperimentalMaterial3Api::class)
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
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    when {
                        selectedTab == 1 -> Text("Settings")
                        selectedHistory != null -> Text("History")
                        else -> Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painterResource(R.drawable.ic_clean_copy_mark),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("CleanCopy", fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                navigationIcon = if (selectedTab == 1 || selectedHistory != null) {
                    {
                        IconButton(onClick = { if (selectedTab == 1) onTabSelected(0) else onHistoryBack() }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    }
                } else {
                    {}
                },
                actions = {
                    if (selectedTab == 0 && selectedHistory == null) {
                        IconButton(onClick = { onTabSelected(1) }) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                        }
                    }
                    if (selectedTab == 0 && selectedHistory != null && historyAccess == HistoryAccess.Ready) {
                        IconButton(onClick = { onOpenHistoryMedia(selectedHistory) }, enabled = !historyActionPending) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Open result")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val page = Modifier.widthIn(max = 640.dp)
            if (selectedTab == 0) {
                if (selectedHistory == null) {
                    ClipboardPage(
                        modifier = page,
                        history = history,
                        quickSettingsPromptDismissed = quickSettingsPromptDismissed,
                        onCleanCurrentClipboard = onCleanCurrentClipboard,
                        onChooseMedia = onChooseMedia,
                        onEnterLink = onEnterLink,
                        onAddQuickSettingsTile = onAddQuickSettingsTile,
                        onDismissQuickSettingsPrompt = onDismissQuickSettingsPrompt,
                        onHistorySelected = onHistorySelected
                    )
                } else {
                    HistoryDetailPage(
                        modifier = page,
                        entry = selectedHistory,
                        access = historyAccess,
                        transferPending = historyActionPending,
                        onCopy = { onCopyHistoryMedia(selectedHistory) },
                        onShare = { onShareHistoryMedia(selectedHistory) },
                        onChooseMedia = onChooseMedia
                    )
                }
            } else {
                SettingsPage(
                    modifier = page,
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
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClipboardPage(
    modifier: Modifier,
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
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            val actionShape = MaterialTheme.shapes.large
            val actionPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(
                    onClick = onCleanCurrentClipboard,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = actionShape
                ) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Clean clipboard")
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = if (maxWidth >= 260.dp * LocalDensity.current.fontScale) 2 else 1
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp), maxItemsInEachRow = columns) {
                        FilledTonalButton(
                            onClick = onChooseMedia,
                            modifier = Modifier.weight(1.4f).heightIn(min = 48.dp),
                            shape = actionShape,
                            contentPadding = actionPadding
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Photos & videos")
                        }
                        FilledTonalButton(
                            onClick = onEnterLink,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = actionShape,
                            contentPadding = actionPadding
                        ) {
                            Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Enter link")
                        }
                    }
                }
            }
        }

        if (!quickSettingsPromptDismissed) {
            item { QuickSettingsPrompt(onAdd = onAddQuickSettingsTile, onDismiss = onDismissQuickSettingsPrompt) }
        }

        if (history.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("History", style = MaterialTheme.typography.titleLarge)
                }
            }
            items(history, key = { it.clipboardUri }) { entry ->
                HistoryRow(entry, onClick = { onHistorySelected(entry) })
            }
        }
    }
}

@Composable
private fun QuickSettingsPrompt(
    onAdd: () -> Unit,
    onDismiss: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.ic_clean_copy_mark), contentDescription = null,
                modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Quick Settings tile", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = onAdd, modifier = Modifier.semantics { contentDescription = "Add Quick Settings tile" }) {
                Text("Add")
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Dismiss Quick Settings prompt",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun HistoryDetailPage(
    modifier: Modifier,
    entry: ClipboardHistoryEntry,
    access: HistoryAccess,
    transferPending: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onChooseMedia: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (entry.kind != MediaKind.LINK) {
            when (access) {
                HistoryAccess.Checking -> MediaProgress(null)
                HistoryAccess.Ready -> MediaPreview(entry)
                HistoryAccess.Expired, HistoryAccess.Unavailable -> {
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (access == HistoryAccess.Expired) "Export expired" else "File unavailable",
                                style = MaterialTheme.typography.titleMedium)
                            FilledTonalButton(onClick = onChooseMedia) { Text("Choose files") }
                        }
                    }
                }
            }
        }
        Text(entry.sourceName, style = MaterialTheme.typography.titleLarge)
        Text(
            formatTime(entry.capturedAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (access == HistoryAccess.Ready) {
            ResultActions {
                if (ClipboardHelper.canCopyMedia) ResultAction(Icons.Outlined.ContentCopy, "Copy", onCopy, enabled = !transferPending)
                ResultAction(Icons.Outlined.Share, "Share", onShare, enabled = !transferPending)
            }
            if (transferPending) MediaProgress(null)
        }
        if (entry.kind == MediaKind.LINK) {
            if (entry.after.isNotEmpty()) MetadataBlock("Cleaned links", entry.after)
            if (entry.before.isNotEmpty()) MetadataBlock("Original links", entry.before)
        } else {
            if (entry.after.isNotEmpty()) MetadataBlock("Remaining metadata", entry.after)
            if (entry.before.isNotEmpty()) MetadataBlock("Original metadata", entry.before)
            else Text("No original metadata recorded", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun MediaPreview(entry: ClipboardHistoryEntry) {
    Surface(modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
        CleanMediaPreview(Uri.parse(entry.clipboardUri), entry.kind, entry.sourceName, Modifier.fillMaxWidth().height(220.dp))
    }
}

@Composable
private fun MetadataBlock(
    title: String,
    fields: List<MetadataField>
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            fields.forEachIndexed { index, field ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(field.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(field.value, style = MaterialTheme.typography.bodyMedium)
                }
                if (index != fields.lastIndex) HorizontalDivider()
            }
        }
    }
}

@Composable
private fun HistoryRow(entry: ClipboardHistoryEntry, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = when (entry.kind) {
                    MediaKind.IMAGE -> MaterialTheme.colorScheme.primaryContainer
                    MediaKind.VIDEO -> MaterialTheme.colorScheme.tertiaryContainer
                    MediaKind.LINK -> MaterialTheme.colorScheme.secondaryContainer
                },
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when (entry.kind) {
                            MediaKind.IMAGE -> Icons.Outlined.Image
                            MediaKind.VIDEO -> Icons.Outlined.Movie
                            MediaKind.LINK -> Icons.Outlined.Link
                        },
                        contentDescription = null,
                        tint = when (entry.kind) {
                            MediaKind.IMAGE -> MaterialTheme.colorScheme.onPrimaryContainer
                            MediaKind.VIDEO -> MaterialTheme.colorScheme.onTertiaryContainer
                            MediaKind.LINK -> MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.sourceName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!entry.processed || (entry.kind != MediaKind.LINK && entry.after.isNotEmpty())) {
                    Text(
                        text = if (!entry.processed) "Not processed" else "Metadata remains",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(formatTime(entry.capturedAt), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Icon(
                Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SettingsPage(
    modifier: Modifier,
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
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SettingsSection("Output")
        SettingSwitch(
            icon = Icons.Outlined.DriveFileRenameOutline,
            title = "Sanitize filename",
            supporting = "Use numbered filenames",
            checked = rewriteFilename,
            onCheckedChange = onRewriteFilenameChanged
        )
        SettingSwitch(
            icon = Icons.Outlined.Movie,
            title = "Compress videos",
            supporting = "H.264/AAC up to 720p",
            checked = compressVideo,
            onCheckedChange = onCompressVideoChanged
        )

        SettingsSection("History")
        SettingSwitch(
            icon = Icons.Outlined.History,
            title = "Save cleaning history",
            supporting = "Keep recent results and metadata on this profile",
            checked = historyEnabled,
            onCheckedChange = onHistoryEnabledChanged
        )

        SettingsSection("Links")
        SettingSwitch(
            icon = Icons.Outlined.Link,
            title = "Clean links",
            supporting = "Remove tracking parameters",
            checked = linkCleaningEnabled,
            onCheckedChange = onLinkCleaningEnabledChanged
        )
        if (linkCleaningEnabled) {
            SettingSwitch(
                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                title = "Expand short links",
                supporting = "Uses a network connection",
                checked = expandShortLinks,
                onCheckedChange = onExpandShortLinksChanged
            )
        }

        Text("CleanCopy ${BuildConfig.VERSION_NAME}", Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsSection(title: String) {
    Text(title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SettingSwitch(
    icon: ImageVector,
    title: String,
    supporting: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 56.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

private fun formatTime(timestamp: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(timestamp))
