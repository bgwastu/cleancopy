package net.wastu.cleancopy

import android.content.Context
import android.net.Uri
import java.util.Locale

enum class MediaKind {
    IMAGE,
    VIDEO,
    LINK
}

data class MediaDescriptor(
    val kind: MediaKind,
    val mimeType: String,
    val outputExtension: String,
    val requiresMp4Normalization: Boolean = false,
    val sourceMimeType: String = mimeType
)

object MediaTypeDetector {
    fun detect(context: Context, uri: Uri, name: String? = null, mimeHint: String? = null): MediaDescriptor {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            ?.let(ClipboardHelper::specificMediaMimeType)
            ?: mimeFromName(name ?: ClipboardMetadataReader.displayName(context, uri))
            ?: mimeFromName(uri.lastPathSegment)
            ?: ClipboardHelper.specificMediaMimeType(mimeHint)
            ?: error("The selected item has no recognizable media type")

        return when {
            mime == "image/jpeg" || mime == "image/jpg" ->
                MediaDescriptor(MediaKind.IMAGE, "image/jpeg", "jpg")
            mime == "image/png" ->
                MediaDescriptor(MediaKind.IMAGE, mime, "png")
            mime == "image/webp" ->
                MediaDescriptor(MediaKind.IMAGE, mime, "webp")
            mime == "image/gif" ->
                MediaDescriptor(MediaKind.IMAGE, mime, "gif")
            mime == "image/heic" || mime == "image/heif" ->
                MediaDescriptor(MediaKind.IMAGE, "image/jpeg", "jpg", sourceMimeType = mime)
            mime == "video/mp4" || mime == "video/x-m4v" || mime == "video/3gpp" ->
                MediaDescriptor(MediaKind.VIDEO, "video/mp4", "mp4", sourceMimeType = mime)
            mime == "video/quicktime" ->
                MediaDescriptor(MediaKind.VIDEO, "video/mp4", "mp4", requiresMp4Normalization = true, sourceMimeType = mime)
            mime == "video/webm" ->
                MediaDescriptor(MediaKind.VIDEO, "video/mp4", "mp4", requiresMp4Normalization = true, sourceMimeType = mime)
            else -> error("Unsupported media format: $mime")
        }
    }

    private fun mimeFromName(name: String?): String? = ClipboardHelper.specificMediaMimeType(
        ClipboardHelper.extensionToMime(name?.substringAfterLast('.', ""))
    )
}
