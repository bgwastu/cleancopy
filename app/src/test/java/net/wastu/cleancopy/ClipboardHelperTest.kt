package net.wastu.cleancopy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClipboardHelperTest {

    @Test
    fun extensionToMime_mapsCommonExtensionsCorrectly() {
        assertEquals("image/jpeg", ClipboardHelper.extensionToMime("jpg"))
        assertEquals("image/jpeg", ClipboardHelper.extensionToMime("jpeg"))
        assertEquals("image/png", ClipboardHelper.extensionToMime("png"))
        assertEquals("image/webp", ClipboardHelper.extensionToMime("webp"))
        assertEquals("image/gif", ClipboardHelper.extensionToMime("gif"))
        assertEquals("image/heic", ClipboardHelper.extensionToMime("heic"))
        assertEquals("video/mp4", ClipboardHelper.extensionToMime("mp4"))
        assertEquals("video/quicktime", ClipboardHelper.extensionToMime("mov"))
        assertEquals("video/webm", ClipboardHelper.extensionToMime("webm"))
        assertEquals("application/octet-stream", ClipboardHelper.extensionToMime("unknown"))
    }

    @Test
    fun specificMediaMimeTypeAcceptsConcreteImageAndVideoTypes() {
        assertEquals("image/jpeg", ClipboardHelper.specificMediaMimeType("image/jpeg"))
        assertEquals("video/mp4", ClipboardHelper.specificMediaMimeType("Video/MP4"))
    }

    @Test
    fun genericMimeTypesAllowTheMediaTypeToBeInferredFromAnotherSource() {
        assertNull(ClipboardHelper.specificMediaMimeType("application/octet-stream"))
        assertNull(ClipboardHelper.specificMediaMimeType("video/*"))
        assertNull(ClipboardHelper.specificMediaMimeType("*/*"))
    }
}
