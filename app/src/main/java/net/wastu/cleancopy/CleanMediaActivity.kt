package net.wastu.cleancopy

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PriorityHigh
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
open class CleanMediaActivity : ComponentActivity() {
    private val model by lazy { ViewModelProvider(this)[CleaningViewModel::class.java] }
    private var clipboardRead: Job? = null
    private val readsClipboard get() =
        this is CleanClipboardActivity && !intent.hasExtra(CleanClipboardActivity.EXTRA_INPUT_TEXT)
    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) finish() else model.start(uris)
    }
    private val document = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data.takeIf { result.resultCode == Activity.RESULT_OK }
        val uri = data?.data
        if (uri != null) {
            val grants = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            if (grants != 0) runCatching { contentResolver.takePersistableUriPermission(uri, grants) }
        }
        model.completeDocumentRequest(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        model.restore(savedInstanceState?.getBundle(STATE_CLEANING))
        setContent {
            CleanCopyTheme {
                BackHandler { close() }
                val notice = model.notice
                LaunchedEffect(notice) {
                    if (notice != null) {
                        Toast.makeText(this@CleanMediaActivity, notice, Toast.LENGTH_LONG).show()
                        model.notice = null
                    }
                }
                if (!model.started) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center) {
                        if (readsClipboard) ContainedLoadingIndicator()
                    }
                } else if (model.editing != null) {
                    model.editing?.let {
                        ImageEditor(it, saving = model.saving, onDone = model::finishEdit, onCancel = model::cancelEdit)
                    }
                } else model.result?.let { data ->
                    CleanResultModal(
                        result = data,
                        onDismiss = ::close,
                        onCopyToClipboard = ::copyText,
                        mediaItems = model.media.map {
                            CleanResultMediaItem(it.uri, it.displayName, it.kind, it.details, it.compatible, it.editable)
                        },
                        initialPage = model.resultPage,
                        onEdit = model::startEdit,
                        onCopyMedia = if (data.kind != MediaKind.LINK && ClipboardHelper.canCopyMedia) ::copyMedia else null,
                        onSaveMedia = if (data.kind != MediaKind.LINK) ::saveMedia else null,
                        saveAllAvailable = Build.VERSION.SDK_INT >= 29,
                        onShareMedia = if (data.kind != MediaKind.LINK) ::shareMedia else null,
                        onShare = if (data.kind == MediaKind.LINK) ::shareText else null,
                        onOpenInBrowser = if (data.kind == MediaKind.LINK && LinkSanitizer.firstLink(data.cleanedText.orEmpty()) != null) ::openBrowser else null,
                        busy = model.transferInProgress,
                        saving = model.saving,
                        converting = model.converting,
                        progress = model.progress.takeUnless { model.indeterminate },
                        onConvert = { index -> model.media.getOrNull(index)?.let(model::convertVideo) },
                        onCancelConversion = model::cancelConversion,
                        issues = model.issues,
                        retrying = model.processing,
                        onRetry = model::retryFailed
                    )
                } ?: ProcessingSheet(
                    status = model.status,
                    progress = model.progress.takeUnless { model.indeterminate },
                    error = model.error,
                    issues = model.issues,
                    onCancel = ::close,
                    onRetry = if (readsClipboard || model.hasInput) ::retry else null,
                    onChooseFiles = if (this@CleanMediaActivity !is CleanClipboardActivity || readsClipboard) ::chooseNewFiles else null
                )
            }
        }
        if (model.started || model.pickerRequested) return
        if (this is ShareReceiverActivity) {
            val uris = ClipboardHelper.extractIncomingUris(intent)
            if (uris.isNotEmpty()) {
                val mimeHint = ClipboardHelper.specificMediaMimeType(intent.type) ?: intent.clipData?.mediaMimeHint()
                model.start(uris, mimeHint = mimeHint)
            } else {
                val sharedText = ClipboardHelper.extractIncomingText(intent)
                if (sharedText.isNotBlank()) model.start(inputText = sharedText)
                else model.showInputError("No readable file or link in this share")
            }
            return
        }
        val text = intent.getStringExtra(CleanClipboardActivity.EXTRA_INPUT_TEXT)
        val explicitUris = intent.clipData?.mediaUris().orEmpty()
        val debugUri = if (BuildConfig.DEBUG) intent.getStringExtra(EXTRA_DEBUG_PATH)?.let { Uri.fromFile(File(it)) } else null
        when {
            text != null -> model.start(inputText = text)
            explicitUris.isNotEmpty() -> model.start(explicitUris, cameraCapture = intent.getBooleanExtra(EXTRA_CAMERA_CAPTURE, false))
            debugUri != null -> model.start(listOf(debugUri))
            readsClipboard -> Unit // Read only after focus.
            else -> {
                model.pickerRequested = true
                runCatching { picker.launch(arrayOf("image/*", "video/*")) }.onFailure {
                    Toast.makeText(this, "File picker unavailable in this profile", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBundle(STATE_CLEANING, model.saveState())
        super.onSaveInstanceState(outState)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !model.started && readsClipboard) readClipboard()
    }

    private fun retry() {
        if (readsClipboard && !model.hasMediaInput) readClipboard(retry = true)
        else model.retry()
    }

    private fun readClipboard(retry: Boolean = false) {
        if ((model.started && !retry) || clipboardRead?.isActive == true || !canReadClipboard()) return
        clipboardRead = lifecycleScope.launch {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            var clip = runCatching { clipboard.primaryClip }.getOrNull()
            for (attempt in 1..10) {
                if (clip != null) break
                delay(150)
                if (!canReadClipboard()) return@launch
                clip = runCatching { clipboard.primaryClip }.getOrNull()
            }
            handleClipboard(clip, retry)
        }
    }

    private fun canReadClipboard() = !isFinishing && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

    private fun handleClipboard(clip: ClipData?, retry: Boolean) {
        val uris = clip?.mediaUris().orEmpty()
        val text = clip?.let { data ->
            (0 until data.itemCount).mapNotNull { index ->
                val item = data.getItemAt(index)
                item.text?.toString() ?: item.uri?.takeIf { it.scheme in setOf("http", "https") }?.toString()
                    ?: item.intent?.let(ClipboardHelper::extractIncomingText)
            }.joinToString("\n")
        }.orEmpty()
        when {
            uris.isNotEmpty() -> {
                val mimeHint = clip?.mediaMimeHint()
                if (retry) model.retry(uris, inputText = null, mimeHint = mimeHint) else model.start(uris, mimeHint = mimeHint)
            }
            LinkSanitizer.containsLink(text) ->
                if (retry) model.retry(emptyList(), text, mimeHint = null) else model.start(inputText = text)
            else -> model.showInputError("No link, photo or video on the clipboard")
        }
    }

    private fun selection(index: Int, all: Boolean) = if (all) model.media else listOfNotNull(model.media.getOrNull(index))

    private fun copyMedia(index: Int, all: Boolean) {
        val items = selection(index, all)
        lifecycleScope.launch {
            publish(items, "Couldn’t copy the file") { uris ->
                check(ClipboardHelper.copyMedia(this@CleanMediaActivity, uris, mimeType = items.singleOrNull()?.mimeType))
                model.notice = if (items.any { it.kind == MediaKind.VIDEO }) "Video copied" else "Media copied"
            }
        }
    }

    private fun copyText() {
        val copied = ClipboardHelper.copyText(this, model.result?.cleanedText.orEmpty())
        if (copied) {
            model.linkResult?.let { recordCleanedLinks(this, it) }
            model.notice = "Copied"
        } else model.notice = "Couldn’t copy the link"
    }

    private fun shareMedia(index: Int, all: Boolean) {
        val items = selection(index, all)
        lifecycleScope.launch {
            publish(items, "Couldn’t share the file") { uris ->
                val outgoing = withContext(Dispatchers.IO) {
                    ClipboardHelper.shareMediaIntent(this@CleanMediaActivity, uris, items.map { it.mimeType })
                }
                startActivity(Intent.createChooser(outgoing, null))
            }
        }
    }

    private suspend fun publish(items: List<PreparedMedia>, error: String, send: suspend (List<Uri>) -> Unit) {
        if (items.isEmpty() || model.transferInProgress) return
        try {
            model.publish(items, send)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            model.notice = error
        }
    }

    private fun saveMedia(index: Int, all: Boolean) {
        if (Build.VERSION.SDK_INT >= 29) {
            model.save(selection(index, all))
            return
        }
        val item = model.media.getOrNull(index) ?: return
        model.requestDocumentSave(item)
        runCatching { document.launch(createMediaDocument(item)) }.onFailure {
            model.completeDocumentRequest(null)
            model.notice = "File picker unavailable in this profile"
        }
    }

    private fun shareText() {
        runCatching {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, model.result?.cleanedText.orEmpty())
            }, "Share clean links"))
        }.onFailure { model.notice = "No app is available to share this text" }
    }

    private fun openBrowser() {
        val url = LinkSanitizer.firstLink(model.result?.cleanedText.orEmpty()) ?: return
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { model.notice = "No browser is available to open this link" }
    }

    private fun close() {
        if (model.transferInProgress) return
        model.discard()
        finish()
    }

    private fun chooseNewFiles() {
        startActivity(Intent(this, CleanMediaActivity::class.java))
        close()
    }

    companion object {
        const val EXTRA_DEBUG_PATH = "net.wastu.cleancopy.extra.CLEAN_DEBUG_PATH"
        internal const val EXTRA_CAMERA_CAPTURE = "net.wastu.cleancopy.extra.CAMERA_CAPTURE"
        private const val STATE_CLEANING = "cleaning_session"
    }
}

internal fun createMediaDocument(item: PreparedMedia): Intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
    .addCategory(Intent.CATEGORY_OPENABLE)
    .setType(item.mimeType)
    .putExtra(Intent.EXTRA_TITLE, item.displayName)

private fun ClipData.mediaUris(): List<Uri> = buildList {
    repeat(itemCount) { index ->
        val item = getItemAt(index)
        item.uri?.takeIf { it.scheme == "content" }?.let(::add)
        item.intent?.let { addAll(ClipboardHelper.extractIncomingUris(it)) }
    }
}.distinct()

private fun ClipData.mediaMimeHint(): String? = (0 until description.mimeTypeCount)
    .mapNotNull { ClipboardHelper.specificMediaMimeType(description.getMimeType(it)) }
    .distinct().singleOrNull()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProcessingSheet(
    status: String,
    progress: Float?,
    error: String?,
    issues: List<MediaIssue>,
    onCancel: () -> Unit,
    onRetry: (() -> Unit)?,
    onChooseFiles: (() -> Unit)?
) {
    ModalBottomSheet(onDismissRequest = onCancel, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // What happened, then why, then what to do next.
            val title = when {
                error == null -> status
                issues.isEmpty() -> "Nothing was cleaned"
                else -> error
            }
            if (error != null) ShapeIcon(Icons.Outlined.PriorityHigh, MaterialShapes.SoftBurst,
                MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, size = 48.dp)
            else if (progress == null) ContainedLoadingIndicator()
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            if (error == null) {
                if (progress != null) MediaProgress(progress)
            } else if (issues.isNotEmpty()) {
                MediaIssueList(issues)
            } else {
                Text(error, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (error != null && onRetry != null) ActionButton("Try again", onRetry, Modifier.fillMaxWidth(),
                    Icons.Outlined.Refresh, primary = true)
                if (error != null && onChooseFiles != null) ActionButton("Choose files", onChooseFiles,
                    Modifier.fillMaxWidth(), Icons.Outlined.FolderOpen)
                TextButton(onClick = onCancel, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth()) {
                    Text("Cancel")
                }
            }
        }
    }
}
