package net.wastu.cleancopy

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException

/** Stores imports and completed results so a restored activity can resume without an input grant. */
internal class MediaSession(private val context: Context, id: String) {
    val directory = File(root(context), id).apply {
        check(isDirectory || mkdirs()) { "Couldn’t open the media session" }
        setLastModified(System.currentTimeMillis())
    }

    data class Import(val file: File, val name: String)

    fun loadImport(index: Int): Import? = runCatching {
        val folder = inputFolder(index)
        val record = JSONObject(File(folder, "input.json").readText())
        Import(fileIn(folder, record.getString("file")), record.getString("name"))
    }.getOrNull()

    suspend fun stage(
        index: Int,
        source: Uri,
        name: String,
        mimeHint: String?,
        onBytes: suspend (Long, Long?) -> Unit
    ): Import {
        val stream = try {
            context.contentResolver.openInputStream(source) ?: throw FileNotFoundException()
        } catch (failure: FileNotFoundException) {
            throw IllegalStateException("Source unavailable", failure)
        } catch (failure: SecurityException) {
            throw IllegalStateException("Source unavailable", failure)
        }
        return stream.use { input ->
            val descriptor = MediaTypeDetector.detect(context, source, name, mimeHint)
            val extension = when (descriptor.sourceMimeType) {
                "image/heic", "image/heif" -> "heic"
                "video/quicktime" -> "mov"
                "video/webm" -> "webm"
                "video/3gpp" -> "3gp"
                else -> descriptor.outputExtension
            }
            val size = sourceSize(source)
            val folder = inputFolder(index).apply { check(isDirectory || mkdirs()) { "Couldn’t open the media session" } }
            val temporary = File(folder, "input.part")
            val file = File(folder, "original.$extension")
            try {
                var reported = 0L
                val copied = temporary.outputStream().use { output ->
                    input.copyMediaTo(output) { bytes ->
                        if (bytes - reported >= 256 * 1024) {
                            reported = bytes
                            onBytes(bytes, size)
                        }
                    }
                }
                check(copied > 0) { "Empty file" }
                temporary.publishAs(file)
                writeRecord(folder, "input.json", JSONObject().put("file", file.name).put("name", name))
                Import(file, name)
            } finally {
                temporary.delete()
            }
        }
    }

    fun loadResult(index: Int): PreparedMedia? = runCatching {
        val folder = File(directory, "item_$index")
        val record = JSONObject(File(folder, "result.json").readText())
        val file = fileIn(folder, record.getString("file"))
        val kind = MediaKind.valueOf(record.getString("kind"))
        PreparedMedia(
            index, context.mediaUri(file), file.name, record.getString("mime"), kind,
            readInspection(record.getJSONObject("before"), kind), readInspection(record.getJSONObject("after"), kind),
            record.getInt("removed"), record.getJSONArray("notes").let { notes -> List(notes.length(), notes::getString) },
            record.optBoolean("compatible"), record.optInt("revision")
        ).let { it.copy(uri = resultUri(file, it.revision)) }
    }.getOrNull()

    /** The provider ignores the query. It only makes an edited file look new to previews and exports. */
    private fun resultUri(file: File, revision: Int): Uri = context.mediaUri(file).let {
        if (revision == 0) it else it.buildUpon().appendQueryParameter("rev", revision.toString()).build()
    }

    fun recordResult(
        index: Int,
        output: SanitizedMedia,
        before: MediaInspection,
        compatible: Boolean = false,
        revision: Int = 0
    ): PreparedMedia {
        val uri = resultUri(output.file, revision)
        val after = ClipboardMetadataReader.inspect(context, uri)
        val record = JSONObject()
            .put("file", output.file.name)
            .put("kind", output.kind.name)
            .put("mime", output.mimeType)
            .put("before", writeInspection(before))
            .put("after", writeInspection(after))
            .put("removed", output.metadataSectionsRemoved)
            .put("notes", JSONArray(output.notes))
            .put("compatible", compatible)
            .put("revision", revision)
        writeRecord(requireNotNull(output.file.parentFile), "result.json", record)
        inputFolder(index).deleteRecursively()
        return PreparedMedia(index, uri, output.file.name, output.mimeType, output.kind, before, after,
            output.metadataSectionsRemoved, output.notes, compatible, revision)
    }

    private fun inputFolder(index: Int) = File(directory, "input_$index")

    private fun fileIn(folder: File, name: String): File = File(folder, name).also {
        check(it.parentFile == folder && it.isFile && it.length() > 0) { "File unavailable" }
    }

    private fun sourceSize(uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0).takeIf { it > 0 } else null
        }
    }.getOrNull()

    private fun writeRecord(folder: File, name: String, record: JSONObject) {
        val temporary = File(folder, "$name.part")
        try {
            temporary.writeText(record.toString())
            temporary.publishAs(File(folder, name))
        } finally {
            temporary.delete()
        }
    }

    private fun writeInspection(inspection: MediaInspection) = JSONObject()
        .put("name", inspection.displayName)
        .put("warning", inspection.warning)
        .put("fields", JSONArray(inspection.fields.map { JSONObject().put("label", it.label).put("value", it.value) }))

    private fun readInspection(record: JSONObject, kind: MediaKind): MediaInspection {
        val fields = record.getJSONArray("fields")
        return MediaInspection(record.getString("name"), kind, List(fields.length()) { index ->
            val field = fields.getJSONObject(index)
            MetadataField(field.getString("label"), field.getString("value"))
        }, record.optString("warning").takeIf(String::isNotBlank))
    }

    companion object {
        private const val ABANDONED_MILLIS = 24 * 60 * 60 * 1000L

        private fun root(context: Context) = File(context.cacheDir, "media-sessions")

        fun prune(context: Context, now: Long = System.currentTimeMillis()) {
            root(context).listFiles()?.forEach { session ->
                if (now - session.lastModified() >= ABANDONED_MILLIS) session.deleteRecursively()
            }
        }
    }
}
