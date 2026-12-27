package net.wastu.cleancopy

import android.content.ClipDescription
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlin.coroutines.coroutineContext

internal fun Context.mediaUri(file: File): Uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)

internal suspend fun InputStream.copyMediaTo(output: OutputStream, onBytes: suspend (Long) -> Unit = {}): Long {
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        coroutineContext.ensureActive()
        val count = read(buffer)
        if (count == -1) break
        output.write(buffer, 0, count)
        total += count
        onBytes(total)
    }
    return total
}

internal fun File.publishAs(destination: File) {
    Files.move(toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
}

class MediaFileProvider : FileProvider() {
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val app = requireNotNull(context)
        if (MediaExports.owns(app, uri) && !MediaExports.isAvailable(app, uri)) {
            throw FileNotFoundException("This export has expired")
        }
        return super.openFile(uri, mode) ?: throw FileNotFoundException("File unavailable")
    }

    /** FileProvider only answers name and size. Some receiving apps also ask the item for its type. */
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val files = super.query(uri, projection, selection, selectionArgs, sortOrder)
        val type = MediaStore.MediaColumns.MIME_TYPE
        if (projection != null && type !in projection) return files
        val wanted = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE, type)
        return files.use { file ->
            val columns = wanted.filter { it == type || file.getColumnIndex(it) >= 0 }
            MatrixCursor(columns.toTypedArray(), 1).apply {
                if (file.moveToFirst()) addRow(columns.map { column ->
                    when (column) {
                        type -> getType(uri)
                        OpenableColumns.SIZE -> file.getLong(file.getColumnIndexOrThrow(column))
                        else -> file.getString(file.getColumnIndexOrThrow(column))
                    }
                })
            }
        }
    }

    override fun getStreamTypes(uri: Uri, mimeTypeFilter: String): Array<String>? =
        getType(uri)?.takeIf { ClipDescription.compareMimeTypes(it, mimeTypeFilter) }?.let { arrayOf(it) }
}

internal object MediaExports {
    private const val DIRECTORY = "exports"
    const val RETENTION_MILLIS = 7 * 24 * 60 * 60 * 1000L

    data class Export(val uri: Uri, val created: Boolean)

    private fun directory(context: Context) = File(context.filesDir, DIRECTORY)

    suspend fun prepare(context: Context, uri: Uri, name: String, previous: Uri? = null): Export = withContext(Dispatchers.IO) {
        if (previous != null && renew(context, previous)) return@withContext Export(previous, false)
        if (owns(context, uri)) {
            check(renew(context, uri)) { "This export has expired" }
            return@withContext Export(uri, false)
        }
        val directory = File(directory(context), UUID.randomUUID().toString())
        check(directory.mkdirs()) { "Couldn’t create an export" }
        try {
            val extension = name.substringAfterLast('.', "").takeIf { it.matches(Regex("[A-Za-z0-9]{1,8}")) }
            val base = OutputNameStore.safeBaseName(name, 0)
            val file = File(directory, if (extension == null) base else "$base.$extension")
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyMediaTo(output) }
            } ?: error("The cleaned file is unavailable")
            check(copied > 0) { "The cleaned file is empty" }
            check(directory.setLastModified(System.currentTimeMillis())) { "Couldn’t keep the export" }
            Export(context.mediaUri(file), true)
        } catch (failure: Throwable) {
            directory.deleteRecursively()
            throw failure
        }
    }

    fun owns(context: Context, uri: Uri): Boolean = exportFile(context, uri) != null

    @Synchronized
    fun isAvailable(context: Context, uri: Uri): Boolean {
        val file = exportFile(context, uri) ?: return false
        return file.isFile && file.length() > 0 && !isExpired(file.parentFile!!, System.currentTimeMillis())
    }

    @Synchronized
    private fun renew(context: Context, uri: Uri): Boolean {
        val file = exportFile(context, uri) ?: return false
        return isAvailable(context, uri) && file.parentFile!!.setLastModified(System.currentTimeMillis())
    }

    @Synchronized
    fun discard(context: Context, export: Export) {
        if (export.created) exportFile(context, export.uri)?.parentFile?.deleteRecursively()
    }

    @Synchronized
    fun prune(context: Context, now: Long = System.currentTimeMillis()) {
        directory(context).listFiles()?.forEach { folder ->
            if (folder.isDirectory && isExpired(folder, now)) folder.deleteRecursively()
        }
    }

    private fun isExpired(folder: File, now: Long): Boolean = now - folder.lastModified() >= RETENTION_MILLIS

    private fun exportFile(context: Context, uri: Uri): File? {
        if (uri.scheme != "content" || uri.authority != "${context.packageName}.fileprovider") return null
        val parts = uri.pathSegments
        if (parts.size != 3 || parts[0] != DIRECTORY) return null
        val (folder, name) = parts.drop(1)
        if (runCatching { UUID.fromString(folder).toString() }.getOrNull() != folder) return null
        if (name.isBlank() || name == "." || name == ".." || '/' in name) return null
        return File(File(directory(context), folder), name)
    }
}
