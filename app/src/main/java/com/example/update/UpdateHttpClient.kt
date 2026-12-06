package com.example.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.coroutines.coroutineContext

data class HttpTextResponse(
    val statusCode: Int,
    val body: String
)

interface UpdateTransport {
    suspend fun getText(url: String, acceptHeader: String = "application/json"): HttpTextResponse
    suspend fun downloadFile(
        url: String,
        destinationFile: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    )
}

class SecurityUntrustedUrlException(message: String) : IOException(message)

class GitHubHttpUpdateTransport(
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 30_000
) : UpdateTransport {

    companion object {
        private const val MAX_REDIRECTS = 6
        private const val USER_AGENT = "NatishCourtPiece-Android-Updater"
        private const val DOWNLOAD_BUFFER_BYTES = 32 * 1024
        private const val PROGRESS_EMIT_INTERVAL_MS = 100L
        private const val PROGRESS_EMIT_MIN_BYTES = 64 * 1024L
    }

    override suspend fun getText(url: String, acceptHeader: String): HttpTextResponse =
        withContext(Dispatchers.IO) {
            val connection = openTrustedConnection(url = url, acceptHeader = acceptHeader)
            try {
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                HttpTextResponse(statusCode = code, body = body)
            } finally {
                connection.disconnect()
            }
        }

    override suspend fun downloadFile(
        url: String,
        destinationFile: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        if (!TrustedGitHubUrlValidator.isTrustedApkDownloadUrl(url)) {
            throw SecurityUntrustedUrlException("Blocked download from untrusted source.")
        }

        val parentDir = destinationFile.parentFile
        if (parentDir != null && !parentDir.exists() && !parentDir.mkdirs() && !parentDir.exists()) {
            throw IOException("Unable to create update cache directory.")
        }
        val tempFile = File(parentDir, "${destinationFile.name}.part")
        if (tempFile.exists()) tempFile.delete()

        val connection = openTrustedConnection(
            url = url,
            acceptHeader = "application/vnd.android.package-archive, application/octet-stream"
        )
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("APK download failed with HTTP $code.")
            }

            val totalBytes = connection.contentLengthLong
            onProgress(0L, totalBytes)

            var downloadedBytes = 0L
            var lastEmittedBytes = 0L
            var lastEmitTimeNs = System.nanoTime()
            val minEmitIntervalNs = PROGRESS_EMIT_INTERVAL_MS * 1_000_000L
            val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read

                        val nowNs = System.nanoTime()
                        val isFirstChunk = lastEmittedBytes == 0L
                        val enoughTimeElapsed = (nowNs - lastEmitTimeNs) >= minEmitIntervalNs
                        val enoughBytesRead = (downloadedBytes - lastEmittedBytes) >= PROGRESS_EMIT_MIN_BYTES
                        if (isFirstChunk || (enoughTimeElapsed && enoughBytesRead)) {
                            lastEmittedBytes = downloadedBytes
                            lastEmitTimeNs = nowNs
                            onProgress(downloadedBytes, totalBytes)
                        }
                    }
                    output.flush()
                    output.fd.sync()
                }
            }

            if (downloadedBytes <= 0L) {
                tempFile.delete()
                throw IOException("Downloaded APK file is empty.")
            }
            if (totalBytes > 0L && downloadedBytes != totalBytes) {
                tempFile.delete()
                throw IOException("Incomplete APK download ($downloadedBytes of $totalBytes bytes received).")
            }

            onProgress(downloadedBytes, totalBytes)

            if (destinationFile.exists()) destinationFile.delete()
            if (!tempFile.renameTo(destinationFile)) {
                tempFile.copyTo(destinationFile, overwrite = true)
                tempFile.delete()
            }
            if (!destinationFile.exists() || destinationFile.length() != downloadedBytes) {
                destinationFile.delete()
                throw IOException("Failed to save downloaded APK file.")
            }
        } catch (ce: CancellationException) {
            tempFile.delete()
            destinationFile.delete()
            throw ce
        } catch (t: Throwable) {
            tempFile.delete()
            destinationFile.delete()
            throw t
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun openTrustedConnection(url: String, acceptHeader: String): HttpURLConnection {
        var currentUrl = url
        repeat(MAX_REDIRECTS + 1) {
            coroutineContext.ensureActive()
            if (!TrustedGitHubUrlValidator.isTrustedGitHubUrl(currentUrl)) {
                throw SecurityUntrustedUrlException("Blocked connection to untrusted host.")
            }

            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", acceptHeader)
                setRequestProperty("Accept-Encoding", "identity")
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = connection.getHeaderField("Location").orEmpty().trim()
                connection.disconnect()
                if (location.isBlank()) {
                    throw IOException("Redirect response missing Location header.")
                }
                val resolved = URI(currentUrl).resolve(location).toString()
                if (!TrustedGitHubUrlValidator.isTrustedGitHubUrl(resolved)) {
                    throw SecurityUntrustedUrlException("Blocked redirect to untrusted external host.")
                }
                currentUrl = resolved
            } else {
                return connection
            }
        }
        throw IOException("Too many redirects while contacting GitHub.")
    }
}
