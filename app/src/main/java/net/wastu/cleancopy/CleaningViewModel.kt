package net.wastu.cleancopy

import android.app.Application
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

data class PreparedMedia(
    val index: Int,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val kind: MediaKind,
    val before: MediaInspection,
    val after: MediaInspection,
    val removedSections: Int,
    val notes: List<String> = emptyList(),
    val compatible: Boolean = false,
    val revision: Int = 0
) {
    /** GIFs would lose their animation. */
    val editable: Boolean get() = kind == MediaKind.IMAGE && mimeType != "image/gif"

    val details: List<String> get() = mediaCleanupDetails(before, after, displayName, true) + notes +
        if (removedSections > 0) listOf("$removedSections metadata ${if (removedSections == 1) "section" else "sections"} removed") else emptyList()
}

data class MediaIssue(val index: Int, val name: String, val message: String)

/** One retained processing session for picker, clipboard and incoming shares. */
class CleaningViewModel(application: Application) : AndroidViewModel(application) {
    private val context get() = getApplication<Application>()
    var started by mutableStateOf(false)
        private set
    var pickerRequested = false
    var result by mutableStateOf<CleanResultData?>(null)
        private set
    var media by mutableStateOf<List<PreparedMedia>>(emptyList())
        private set
    var status by mutableStateOf("Preparing…")
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    var indeterminate by mutableStateOf(true)
        private set
    var processing by mutableStateOf(false)
        private set
    var issues by mutableStateOf<List<MediaIssue>>(emptyList())
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    var publishing by mutableStateOf(false)
        private set
    var converting by mutableStateOf(false)
        private set
    var notice by mutableStateOf<String?>(null)
    internal var editing by mutableStateOf<ImageEditSession?>(null)
        private set
    /** The page the result sheet reopens on after editing. */
    var resultPage = 0
        private set
    var linkResult: LinkBatchResult? = null
        private set
    private var job: Job? = null
    private var conversion: Job? = null
    private var session: MediaSession? = null
    private var sessionId: String? = null
    private var sources = emptyList<Uri>()
    private var text: String? = null
    private var mediaMimeHint: String? = null
    private val exports = mutableMapOf<Uri, Uri>()
    private var documentIndex: Int? = null
    private var documentUri: Uri? = null
    private var cameraSource: Uri? = null
    private var discardRequested = false
    val hasInput get() = sources.isNotEmpty() || text != null
    val hasMediaInput get() = sources.isNotEmpty()
    val transferInProgress get() = saving || publishing || converting

    fun start(uris: List<Uri> = emptyList(), inputText: String? = null, mimeHint: String? = null, cameraCapture: Boolean = false) {
        if (started) return
        sources = uris
        text = inputText
        mediaMimeHint = mimeHint
        if (cameraCapture) cameraSource = uris.singleOrNull()
        if (uris.isNotEmpty()) sessionId = UUID.randomUUID().toString()
        launchCleaning()
    }

    private fun launchCleaning() {
        if (job?.isActive == true || transferInProgress) return
        started = true
        processing = true
        error = null
        progress = 0f
        indeterminate = true
        job = viewModelScope.launch {
            try {
                val inputText = text
                if (inputText != null) cleanText(inputText) else cleanMedia()
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                error = failure.message ?: "Couldn’t clean this item"
            } finally {
                processing = false
                if (!discardRequested) finishDocumentSave()
            }
        }
    }

    fun retry(uris: List<Uri> = sources, inputText: String? = text, mimeHint: String? = mediaMimeHint) {
        if (job?.isActive == true || transferInProgress) return
        if (uris == sources && inputText == text && mimeHint == mediaMimeHint) {
            if (hasInput) launchCleaning()
            return
        }
        val previous = session?.directory
        if (previous != null) viewModelScope.launch(Dispatchers.IO) { previous.deleteRecursively() }
        session = null
        sessionId = null
        started = false
        media = emptyList()
        issues = emptyList()
        result = null
        start(uris, inputText, mimeHint)
    }

    fun retryFailed() = retry()

    fun showInputError(message: String) {
        sources = emptyList()
        text = null
        started = true
        error = message
    }

    private suspend fun cleanText(input: String) {
        status = "Cleaning links…"
        val (cleaningEnabled, batch) = runInterruptible(Dispatchers.IO) {
            require(LinkSanitizer.containsLink(input)) { "No link found in this text" }
            val cleaningEnabled = LinkCleanupStore.isEnabled(context)
            if (cleaningEnabled) (context as? CleanCopyApplication)?.refreshLinkRules()
            val expandEnabled = cleaningEnabled && ShortLinkExpansionStore.isEnabled(context)
            val cleaned = if (cleaningEnabled) LinkSanitizer.cleanText(
                input,
                LinkRuleStore.providers(context),
                removeReferrals = true,
                resolver = if (expandEnabled) NetworkRedirectResolver::resolve else null
            )
            else LinkBatchResult(input, emptyList())
            cleaningEnabled to cleaned
        }
        linkResult = batch
        val removed = batch.links.sumOf { it.removedParameters.size }
        val changed = batch.links.count { it.changed }
        val expanded = batch.links.count { it.expandedFrom != null }
        val errors = batch.links.mapNotNull { it.error }.distinct()
        val disabled = !cleaningEnabled
        val expansionDetails = batch.links.mapNotNull { it.expandedFrom }.distinct().map { original ->
            val host = runCatching { java.net.URI(original).host }.getOrNull()?.takeIf { it.isNotBlank() } ?: original
            "Expanded $host"
        }
        val removedDetails = expansionDetails +
            batch.links.flatMap { it.removedParameters }.distinct().map { "Removed $it" }
        result = CleanResultData(
            title = when {
                disabled -> "Link cleaning is off"
                errors.isNotEmpty() -> "Link partially checked"
                changed > 0 -> "Links cleaned"
                else -> "Links checked"
            },
            subtitle = when {
                disabled -> "Enable in Settings"
                errors.isNotEmpty() && changed == 0 -> ""
                changed > 0 -> buildString {
                    if (removed > 0) {
                        append("$removed ${if (removed == 1) "parameter" else "parameters"} removed")
                    }
                    if (expanded > 0) {
                        if (isNotEmpty()) append(" · ")
                        append("$expanded expanded")
                    }
                }
                else -> "No known trackers found"
            },
            kind = MediaKind.LINK,
            cleanedText = batch.text,
            originalText = input,
            sourceName = input.take(60),
            removedCount = removed,
            removedDetails = removedDetails,
            wasAlreadyClean = changed == 0 && errors.isEmpty() && !disabled,
            warning = errors.joinToString("\n").takeIf { it.isNotBlank() }
        )
    }

    private suspend fun cleanMedia() {
        require(sources.isNotEmpty()) { "No image or video was found" }
        val batch = session ?: MediaSession(context, checkNotNull(sessionId)).also { session = it }
        val prepared = withContext(Dispatchers.IO) {
            sources.indices.mapNotNull { batch.loadResult(it) }.associateByTo(mutableMapOf()) { it.index }
        }
        val pending = sources.indices.filterNot(prepared::containsKey)
        val failed = mutableListOf<MediaIssue>()
        val imports = linkedMapOf<Int, MediaSession.Import>()
        pending.forEachIndexed { position, index ->
            status = if (pending.size == 1) "Opening file…" else "Opening ${position + 1} of ${pending.size}…"
            indeterminate = true
            val source = sources[index]
            val name = withContext(Dispatchers.IO) {
                batch.loadImport(index)?.name ?: ClipboardMetadataReader.displayName(context, source)
            }
            try {
                imports[index] = withContext(Dispatchers.IO) {
                    batch.loadImport(index) ?: batch.stage(index, source, name, mediaMimeHint) { bytes, size ->
                        if (size != null) withContext(Dispatchers.Main.immediate) {
                            indeterminate = false
                            progress = 0.4f * (position + (bytes.toFloat() / size).coerceAtMost(1f)) / pending.size
                        }
                    }
                }
                if (cameraSource == source) {
                    withContext(Dispatchers.IO) { runCatching { context.contentResolver.delete(source, null, null) } }
                    cameraSource = null
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                failed += MediaIssue(index, name, issueMessage(failure))
            }
        }
        indeterminate = false
        val compress = VideoCompressionStore.isEnabled(context)
        imports.entries.forEachIndexed { position, (index, input) ->
            status = if (imports.size == 1) "Cleaning…" else "Cleaning ${position + 1} of ${imports.size}…"
            try {
                val source = context.mediaUri(input.file)
                val before = withContext(Dispatchers.IO) {
                    ClipboardMetadataReader.inspect(context, source).copy(displayName = input.name)
                }
                val name = if (FilenameRewriteStore.isEnabled(context)) index.toString() else OutputNameStore.safeBaseName(input.name, index)
                val output = MediaSanitizer.sanitize(context, source, batch.directory, index, name, compress) { localProgress ->
                    withContext(Dispatchers.Main.immediate) { progress = 0.4f + 0.6f * (position + localProgress) / imports.size }
                }
                prepared[index] = withContext(Dispatchers.IO) {
                    batch.recordResult(index, output, before, compress && output.kind == MediaKind.VIDEO)
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                failed += MediaIssue(index, input.name, issueMessage(failure))
            }
        }
        media = prepared.values.sortedBy(PreparedMedia::index)
        issues = failed.sortedBy(MediaIssue::index)
        updateMediaResult()
    }

    private fun issueMessage(failure: Exception): String = when (failure) {
        is IOException -> "Couldn’t read or store the file"
        is SecurityException -> "Source unavailable"
        else -> failure.message?.take(160) ?: "Couldn’t clean the file"
    }

    private fun updateMediaResult() {
        val first = media.firstOrNull()
        if (first == null) {
            result = null
            error = if (sources.size == 1) "Couldn’t clean the file" else "Couldn’t clean the files"
            return
        }
        val warnings = media.flatMap { item -> listOfNotNull(item.before.warning, item.after.warning,
            "Some metadata remains in ${item.displayName}".takeIf { item.after.fields.isNotEmpty() }) }.distinct()
        result = CleanResultData(
            title = (if (media.size == 1) "Clean copy ready" else "Clean copies ready") +
                if (warnings.isEmpty()) "" else " with warnings",
            subtitle = if (media.size == 1) first.displayName else "${media.size} files ready",
            kind = first.kind, primaryUri = first.uri, sourceName = first.displayName,
            removedCount = media.sumOf { (it.before.fields.size - it.after.fields.size).coerceAtLeast(0) },
            warning = warnings.joinToString("\n").takeIf(String::isNotBlank)
        )
    }

    suspend fun publish(items: List<PreparedMedia>, send: suspend (List<Uri>) -> Unit) {
        check(items.isNotEmpty() && !transferInProgress)
        publishing = true
        val prepared = mutableListOf<MediaExports.Export>()
        var sent = false
        try {
            withContext(Dispatchers.IO) {
                MediaExports.prune(context)
                for (item in items) {
                    prepared += MediaExports.prepare(context, item.uri, item.displayName, exports[item.uri])
                }
            }
            val uris = prepared.map(MediaExports.Export::uri)
            send(uris)
            sent = true
            items.zip(uris).forEach { (item, uri) -> exports[item.uri] = uri }
            recordOutputs(items.zip(uris))
        } finally {
            if (!sent) withContext(NonCancellable + Dispatchers.IO) {
                prepared.forEach { MediaExports.discard(context, it) }
            }
            publishing = false
        }
    }

    private fun recordOutputs(outputs: List<Pair<PreparedMedia, Uri>>) {
        val now = System.currentTimeMillis()
        outputs.forEachIndexed { index, (item, uri) ->
            ClipboardHistoryStore.record(context, ClipboardHistoryEntry(now + index, uri.toString(), item.displayName,
                item.kind, now, item.before.fields, item.after.fields))
        }
    }

    fun save(items: List<PreparedMedia>) {
        if (transferInProgress || items.isEmpty()) return
        saving = true
        viewModelScope.launch {
            val saved = mutableListOf<Pair<PreparedMedia, Uri>>()
            try {
                for (item in items) {
                    withContext(Dispatchers.IO) {
                        DownloadsSaver.saveToDownloads(context, item.uri, item.displayName, item.mimeType)
                            .onSuccess { saved += item to it }.onFailure { if (it is CancellationException) throw it }
                    }
                }
                notice = when (saved.size) {
                    0 -> "Couldn’t save to Downloads"
                    items.size -> if (items.size == 1) "Saved to Downloads" else "${items.size} files saved to Downloads"
                    else -> "${saved.size} of ${items.size} files saved to Downloads"
                }
            } finally {
                recordOutputs(saved)
                saving = false
            }
        }
    }

    fun convertVideo(item: PreparedMedia) {
        if (transferInProgress || processing || item.kind != MediaKind.VIDEO) return
        val batch = session ?: return
        converting = true
        progress = 0f
        indeterminate = true
        conversion = viewModelScope.launch {
            try {
                val file = File(batch.directory, "item_${item.index}/${item.displayName.substringBeforeLast('.')}-h264.mp4")
                val output = VideoCompressor.sanitize(context, item.uri, file, onProgress = {
                    indeterminate = false
                    progress = it
                }, compress = false)
                val converted = withContext(Dispatchers.IO) {
                    batch.recordResult(item.index, output, item.before, compatible = true)
                }
                media = media.map { if (it.index == item.index) converted else it }
                updateMediaResult()
                notice = "H.264 copy ready"
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                notice = "Couldn’t make an H.264 copy"
            } finally {
                converting = false
            }
        }
    }

    fun cancelConversion() { conversion?.cancel() }

    fun startEdit(page: Int) {
        val item = media.getOrNull(page) ?: return
        if (!item.editable || transferInProgress || processing) return
        resultPage = page
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                val animated = item.mimeType == "image/webp" && context.contentResolver.openInputStream(item.uri)
                    ?.use { input -> ByteArray(64).also { input.read(it) }.toString(Charsets.ISO_8859_1).contains("ANIM") } == true
                // Very large photos are edited at 4096 px on the long side to fit in memory.
                if (animated) null else decodeCleanPreview(context, item.uri, maxSize = 4096)
            }
            if (bitmap == null) notice = "This image can’t be edited" else editing = ImageEditSession(item, bitmap)
        }
    }

    fun cancelEdit() {
        if (!saving) editing = null
    }

    fun finishEdit() {
        val edit = editing ?: return
        val batch = session ?: return
        if (saving) return
        if (!edit.changed) {
            editing = null
            return
        }
        saving = true
        viewModelScope.launch {
            val item = edit.item
            try {
                val edited = withContext(Dispatchers.IO) {
                    val file = File(batch.directory, "item_${item.index}/${item.displayName}")
                    edit.writeTo(file, item.mimeType)
                    val output = SanitizedMedia(file, item.mimeType, MediaKind.IMAGE, item.removedSections,
                        (item.notes + "Edited in CleanCopy").distinct())
                    batch.recordResult(item.index, output, item.before, item.compatible, item.revision + 1)
                }
                media = media.map { if (it.index == item.index) edited else it }
                updateMediaResult()
                editing = null
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                notice = "Couldn’t save the edit"
            } catch (_: OutOfMemoryError) {
                notice = "Not enough memory to save the edit"
            } finally {
                saving = false
            }
        }
    }

    fun requestDocumentSave(item: PreparedMedia) {
        documentIndex = item.index
    }

    fun completeDocumentRequest(uri: Uri?) {
        documentUri = uri
        if (uri == null) documentIndex = null
        finishDocumentSave()
    }

    private fun finishDocumentSave() {
        if (processing || transferInProgress) return
        val uri = documentUri ?: return
        val item = media.firstOrNull { it.index == documentIndex }
        if (item == null) {
            documentIndex = null
            documentUri = null
            notice = "The cleaned file is unavailable"
            return
        }
        saving = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { DownloadsSaver.writeDocument(context, item.uri, uri) }
                recordOutputs(listOf(item to uri))
                notice = "File saved"
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                notice = "Couldn’t save the file"
            } finally {
                documentIndex = null
                documentUri = null
                saving = false
            }
        }
    }

    fun saveState(): Bundle = Bundle().apply {
        putBoolean("picker", pickerRequested)
        putString("session", sessionId)
        putStringArrayList("sources", ArrayList(sources.map(Uri::toString)))
        putString("mime", mediaMimeHint)
        putInt("document_index", documentIndex ?: -1)
        putString("document_uri", documentUri?.toString())
        putString("camera", cameraSource?.toString())
    }

    fun restore(state: Bundle?) {
        if (started || pickerRequested || state == null) return
        pickerRequested = state.getBoolean("picker")
        val id = state.getString("session") ?: return
        if (runCatching { UUID.fromString(id).toString() }.getOrNull() != id) return
        val uris = state.getStringArrayList("sources").orEmpty().map(Uri::parse)
        if (uris.isEmpty()) return
        sources = uris
        sessionId = id
        mediaMimeHint = state.getString("mime")
        documentIndex = state.getInt("document_index", -1).takeIf { it >= 0 }
        documentUri = state.getString("document_uri")?.let(Uri::parse)
        cameraSource = state.getString("camera")?.let(Uri::parse)
        launchCleaning()
    }

    fun discard() {
        if (discardRequested) return
        discardRequested = true
        val work = job
        val directory = session?.directory
        val capture = cameraSource
        val cleanup = {
            directory?.deleteRecursively()
            if (capture != null) runCatching { context.contentResolver.delete(capture, null, null) }
        }
        if (work != null && !work.isCompleted) {
            work.invokeOnCompletion { cleanup() }
            work.cancel()
        } else cleanup()
    }

    override fun onCleared() {
        discard()
    }
}
