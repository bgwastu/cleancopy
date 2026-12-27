package net.wastu.cleancopy

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.app.StatusBarManager
import android.graphics.drawable.Icon
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.wastu.cleancopy.clipboard.CleanCopyDefaultTileService

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)
    private var quickSettingsPromptDismissed by mutableStateOf(false)
    private var historyActionPending by mutableStateOf(false)
    private val openedFromTileSettings by lazy {
        intent.action == "android.service.quicksettings.action.QS_TILE_PREFERENCES" ||
            intent.getBooleanExtra(EXTRA_TILE_SETTINGS, false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        quickSettingsPromptDismissed = QuickSettingsPromptStore.isDismissed(this)
        setContent {
             var selectedTab by rememberSaveable {
                 mutableIntStateOf(if (openedFromTileSettings) 1 else 0)
             }
            var rewriteFilename by remember(resumeTick) {
                mutableStateOf(FilenameRewriteStore.isEnabled(this@MainActivity))
            }
            var compressVideo by remember(resumeTick) {
                mutableStateOf(VideoCompressionStore.isEnabled(this@MainActivity))
            }
             var selectedHistoryId by rememberSaveable {
                 mutableStateOf(intent.getLongExtra(EXTRA_HISTORY_ID, -1L).takeIf { it >= 0L })
             }
            var historyEnabled by remember(resumeTick) {
                mutableStateOf(ClipboardHistoryStore.isEnabled(this@MainActivity))
            }
            var linkCleaningEnabled by remember(resumeTick) {
                mutableStateOf(LinkCleanupStore.isEnabled(this@MainActivity))
            }
            var expandShortLinks by remember(resumeTick) {
                mutableStateOf(ShortLinkExpansionStore.isEnabled(this@MainActivity))
            }
            var history by remember(resumeTick) {
                mutableStateOf(ClipboardHistoryStore.entries(this@MainActivity))
            }
            val selectedHistory = history.firstOrNull { it.id == selectedHistoryId }
            val historyAccess by produceState(HistoryAccess.Checking, selectedHistory?.clipboardUri, resumeTick) {
                value = HistoryAccess.Checking
                val entry = selectedHistory ?: return@produceState
                value = if (entry.kind == MediaKind.LINK) HistoryAccess.Ready else withContext(Dispatchers.IO) {
                    val uri = Uri.parse(entry.clipboardUri)
                    when {
                        ClipboardHelper.isReadable(this@MainActivity, uri) -> HistoryAccess.Ready
                        MediaExports.owns(this@MainActivity, uri) -> HistoryAccess.Expired
                        else -> HistoryAccess.Unavailable
                    }
                }
            }
            var showLinkInput by rememberSaveable { mutableStateOf(false) }

            CleanCopyTheme {
                CleanCopyApp(
                    selectedTab = selectedTab,
                    history = history,
                    historyEnabled = historyEnabled,
                    rewriteFilename = rewriteFilename,
                    compressVideo = compressVideo,
                    selectedHistory = selectedHistory,
                    historyAccess = historyAccess,
                    historyActionPending = historyActionPending,
                    linkCleaningEnabled = linkCleaningEnabled,
                    expandShortLinks = expandShortLinks,
                    quickSettingsPromptDismissed = quickSettingsPromptDismissed,
                    onTabSelected = { selectedTab = it },
                    onCleanCurrentClipboard = ::openCleanCurrentClipboard,
                    onChooseMedia = ::openCleanMedia,
                    onTakePhoto = ::openCamera,
                    onEnterLink = { showLinkInput = true },
                    onHistorySelected = { selectedHistoryId = it.id },
                    onHistoryBack = { selectedHistoryId = null },
                    onOpenHistoryMedia = { openHistoryMedia(it) },
                    onCopyHistoryMedia = { copyHistoryMedia(it) },
                    onShareHistoryMedia = { shareHistoryMedia(it) },
                    onHistoryEnabledChanged = {
                        historyEnabled = it
                        ClipboardHistoryStore.setEnabled(this@MainActivity, it)
                        history = ClipboardHistoryStore.entries(this@MainActivity)
                        selectedHistoryId = null
                    },
                    onRewriteFilenameChanged = {
                        rewriteFilename = it
                        FilenameRewriteStore.setEnabled(this@MainActivity, it)
                    },
                    onCompressVideoChanged = {
                        compressVideo = it
                        VideoCompressionStore.setEnabled(this@MainActivity, it)
                    },
                    onLinkCleaningEnabledChanged = {
                        linkCleaningEnabled = it
                        LinkCleanupStore.setEnabled(this@MainActivity, it)
                        if (it) (application as CleanCopyApplication).refreshLinkRules()
                    },
                    onExpandShortLinksChanged = {
                        expandShortLinks = it
                        ShortLinkExpansionStore.setEnabled(this@MainActivity, it)
                    },
                    onAddQuickSettingsTile = ::addQuickSettingsTile,
                    onDismissQuickSettingsPrompt = ::dismissQuickSettingsPrompt
                )

                if (showLinkInput) {
                    CleanLinkSheet(
                        onDismiss = { showLinkInput = false },
                        onCleanUrl = ::openCleanCustomUrl
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    private fun openCleanCustomUrl(url: String) {
        startActivity(
            Intent(this, CleanClipboardActivity::class.java)
                .putExtra(CleanClipboardActivity.EXTRA_INPUT_TEXT, url)
        )
    }

    private fun openCleanMedia() {
        startActivity(Intent(this, CleanMediaActivity::class.java))
    }

    private fun openCamera() {
        startActivity(Intent(this, TileSourceActivity::class.java).putExtra(TileSourceActivity.EXTRA_CAMERA, true))
    }

    private fun openCleanCurrentClipboard() {
        startActivity(Intent(this, CleanClipboardActivity::class.java))
    }

    private fun dismissQuickSettingsPrompt() {
        QuickSettingsPromptStore.dismiss(this)
        quickSettingsPromptDismissed = true
    }

    private fun addQuickSettingsTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            runCatching { startActivity(Intent("android.settings.QUICK_SETTINGS_SETTINGS")) }
            Toast.makeText(this, "In Quick Settings, tap Edit and add CleanCopy", Toast.LENGTH_LONG).show()
            return
        }
        runCatching {
            getSystemService(StatusBarManager::class.java).requestAddTileService(
                ComponentName(this, CleanCopyDefaultTileService::class.java),
                getString(R.string.tile_cleancopy),
                Icon.createWithResource(this, R.drawable.ic_clean_copy_mark),
                mainExecutor
            ) { result ->
                when (result) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED,
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> dismissQuickSettingsPrompt()
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> Unit
                    StatusBarManager.TILE_ADD_REQUEST_ERROR_NOT_CURRENT_USER -> {
                        Toast.makeText(this, "Add the tile from the active Android user’s CleanCopy app", Toast.LENGTH_LONG).show()
                    }
                    else -> Toast.makeText(this, "Could not open the Quick Settings request", Toast.LENGTH_SHORT).show()
                }
            }
        }.onFailure {
            Toast.makeText(this, "Could not open the Quick Settings request", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val EXTRA_TILE_SETTINGS = "net.wastu.cleancopy.extra.TILE_SETTINGS"
        const val EXTRA_HISTORY_ID = "net.wastu.cleancopy.extra.HISTORY_ID"
    }

    private fun openHistoryMedia(entry: ClipboardHistoryEntry) {
        if (entry.kind == MediaKind.LINK) {
            val link = LinkSanitizer.firstLink(entry.clipboardUri) ?: return
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                .onFailure { Toast.makeText(this, "No browser available", Toast.LENGTH_SHORT).show() }
        } else withHistoryMedia(entry) { uri, mime ->
            startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
        }
    }

    private fun copyHistoryMedia(entry: ClipboardHistoryEntry) {
        if (entry.kind == MediaKind.LINK) {
            val copied = ClipboardHelper.copyText(this, entry.clipboardUri, entry.sourceName)
            Toast.makeText(this, if (copied) "Copied" else "Couldn’t copy the link", Toast.LENGTH_SHORT).show()
        } else withHistoryMedia(entry) { uri, mime ->
            check(ClipboardHelper.copyMedia(this, listOf(uri), entry.sourceName, mime))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareHistoryMedia(entry: ClipboardHistoryEntry) {
        if (entry.kind == MediaKind.LINK) {
            runCatching {
                val outgoing = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, entry.clipboardUri)
                }
                startActivity(Intent.createChooser(outgoing, null))
            }.onFailure { Toast.makeText(this, "Couldn’t share the link", Toast.LENGTH_SHORT).show() }
        } else withHistoryMedia(entry) { uri, mime ->
            val outgoing = withContext(Dispatchers.IO) { ClipboardHelper.shareMediaIntent(this@MainActivity, listOf(uri), listOf(mime)) }
            startActivity(Intent.createChooser(outgoing, null))
        }
    }

    private fun withHistoryMedia(entry: ClipboardHistoryEntry, action: suspend (Uri, String) -> Unit) {
        if (historyActionPending) return
        historyActionPending = true
        lifecycleScope.launch {
            val original = Uri.parse(entry.clipboardUri)
            var export: MediaExports.Export? = null
            var transferred = false
            try {
                val (uri, mime) = withContext(Dispatchers.IO) {
                    val provider = "$packageName.fileprovider"
                    val selected = if (original.scheme == "file" || original.authority == provider) {
                        MediaExports.prepare(this@MainActivity, original, entry.sourceName).also { export = it }.uri
                    } else {
                        check(ClipboardHelper.isReadable(this@MainActivity, original))
                        original
                    }
                    selected to ClipboardHelper.mediaMimeType(this@MainActivity, selected)
                }
                action(uri, mime)
                transferred = true
                if (uri != original) {
                    ClipboardHistoryStore.replaceUri(this@MainActivity, original.toString(), uri.toString())
                    resumeTick++
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Toast.makeText(this@MainActivity, "Couldn’t open this file", Toast.LENGTH_SHORT).show()
                resumeTick++
            } finally {
                if (!transferred) withContext(NonCancellable + Dispatchers.IO) {
                    export?.let { MediaExports.discard(this@MainActivity, it) }
                }
                historyActionPending = false
            }
        }
    }
}
