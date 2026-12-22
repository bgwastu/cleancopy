package net.wastu.cleancopy

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.concurrent.ExecutionException
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

internal class LinkDeadline(
    durationMillis: Long = 8_000,
    private val clock: () -> Long = System::nanoTime
) {
    private val expires = clock() + TimeUnit.MILLISECONDS.toNanos(durationMillis)

    fun remainingMillis(): Int {
        val remaining = expires - clock()
        if (remaining <= 0) throw SocketTimeoutException("Short-link expansion timed out")
        return TimeUnit.NANOSECONDS.toMillis(remaining).coerceIn(1, Int.MAX_VALUE.toLong()).toInt()
    }
}

internal data class ShortLinkResponse(
    val code: Int,
    val location: String?,
    val refresh: String?,
    val contentType: String?,
    val body: String?
)

internal interface ShortLinkHttp {
    fun get(url: String, userAgent: String, timeoutMs: Int, maxBytes: Int): ShortLinkResponse
}

internal object HttpShortLinkClient : ShortLinkHttp {
    // DNS and response-header reads can block beyond a socket's read timeout.
    private val requests = ThreadPoolExecutor(0, 4, 30L, TimeUnit.SECONDS, SynchronousQueue()) { work ->
        Thread(work, "CleanCopy short link").apply { isDaemon = true }
    }

    override fun get(url: String, userAgent: String, timeoutMs: Int, maxBytes: Int): ShortLinkResponse {
        val deadline = LinkDeadline(timeoutMs.toLong())
        val request = requests.submit<ShortLinkResponse> { request(url, userAgent, deadline, maxBytes) }
        return try {
            request.get(deadline.remainingMillis().toLong(), TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            throw SocketTimeoutException("Short-link expansion timed out")
        } catch (failure: ExecutionException) {
            throw failure.cause ?: failure
        } finally {
            if (!request.isDone) request.cancel(true)
        }
    }

    private fun request(url: String, userAgent: String, deadline: LinkDeadline, maxBytes: Int): ShortLinkResponse {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = deadline.remainingMillis()
            connection.readTimeout = deadline.remainingMillis()
            connection.instanceFollowRedirects = false
            connection.requestMethod = "GET"
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", userAgent)
            connection.setRequestProperty(
                "Accept",
                "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
            )
            connection.setRequestProperty("Accept-Language", "id-ID,id;q=0.9,en;q=0.8")

            val code = connection.responseCode
            val contentType = connection.contentType
            val body = if (code in 200..299 &&
                (contentType == null || contentType.contains("html", ignoreCase = true))
            ) {
                connection.inputStream.use { it.readAtMost(maxBytes, deadline) }
            } else {
                null
            }

            return ShortLinkResponse(
                code = code,
                location = connection.getHeaderField("Location"),
                refresh = connection.getHeaderField("Refresh"),
                contentType = contentType,
                body = body
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun InputStream.readAtMost(limit: Int, deadline: LinkDeadline): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (total < limit) {
            deadline.remainingMillis()
            val read = read(buffer, 0, minOf(buffer.size, limit - total))
            if (read < 0) break
            output.write(buffer, 0, read)
            total += read
        }
        return output.toString(Charsets.UTF_8.name())
    }
}
