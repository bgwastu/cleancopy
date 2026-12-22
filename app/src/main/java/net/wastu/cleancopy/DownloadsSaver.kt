package net.wastu.cleancopy

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore

object DownloadsSaver {
    /** Call from a worker dispatcher. Earlier Android versions use the system document picker. */
    suspend fun saveToDownloads(context: Context, sourceUri: Uri, displayName: String, mimeType: String): Result<Uri> = runCatching {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) error("Use the file picker on this Android version")
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val destination = resolver.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
            ?: error("Could not create a download")
        try {
            writeDocument(context, sourceUri, destination)
            val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            check(resolver.update(destination, published, null, null) > 0) { "Could not finish saving the download" }
            destination
        } catch (failure: Exception) {
            runCatching { resolver.delete(destination, null, null) }
            throw failure
        }
    }

    suspend fun writeDocument(context: Context, source: Uri, destination: Uri) {
        val resolver = context.contentResolver
        val copied = resolver.openInputStream(source)?.use { input ->
            resolver.openOutputStream(destination, "wt")?.use { output -> input.copyMediaTo(output) }
                ?: error("Couldn’t open the destination")
        } ?: error("The cleaned file is unavailable")
        check(copied > 0) { "The cleaned file is empty" }
    }
}
