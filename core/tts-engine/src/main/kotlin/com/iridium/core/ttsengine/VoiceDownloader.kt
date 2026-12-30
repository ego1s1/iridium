package com.iridium.core.ttsengine

import com.iridium.core.common.IoDispatcher
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.DigestOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream

/** Progress of a voice model download. */
sealed interface VoiceDownloadState {
    /** Nothing downloaded yet, or the model was deleted. */
    data object Idle : VoiceDownloadState

    /** Archive bytes arriving. [fraction] is in `0f..1f`. */
    data class Downloading(val fraction: Float) : VoiceDownloadState

    /** Archive verified and being unpacked. */
    data object Extracting : VoiceDownloadState

    /** Model unpacked, verified, and installed. */
    data object Ready : VoiceDownloadState

    /** Download or install failed. Any partial files were removed. */
    data class Failed(val reason: String) : VoiceDownloadState
}

/**
 * Downloads the Kokoro English int8 voice pack at runtime, verifies its
 * SHA-256, unpacks it, and installs it through [VoiceModelStore].
 *
 * The archive is streamed over plain `HttpURLConnection` to a temp file,
 * hashed in the same pass, and only installed after the checksum and the
 * required-files check both pass. All blocking IO runs inside
 * `withContext(ioDispatcher)`.
 */
class VoiceDownloader(
    private val store: VoiceModelStore,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    private val _state = MutableStateFlow<VoiceDownloadState>(
        if (store.isInstalled(KOKORO_EN_VOICE_ID)) {
            VoiceDownloadState.Ready
        } else {
            VoiceDownloadState.Idle
        },
    )

    /** Download/install progress for the Kokoro English pack. */
    val state: StateFlow<VoiceDownloadState> = _state.asStateFlow()

    private val downloadMutex = Mutex()

    /**
     * Downloads, verifies, and installs the Kokoro English int8 pack.
     * A no-op when the pack is already installed. Any failure removes the
     * temp files and emits [VoiceDownloadState.Failed].
     */
    @Suppress("TooGenericExceptionCaught")
    suspend fun downloadKokoroEn() {
        withContext(ioDispatcher) {
            downloadMutex.withLock {
                if (_state.value == VoiceDownloadState.Ready && store.isInstalled(KOKORO_EN_VOICE_ID)) {
                    return@withLock
                }
                val tempArchive = tempArchiveFile()
                val stagingDir = stagingDir()
                try {
                    cleanTempFiles()
                    store.rootDir.mkdirs()
                    _state.value = VoiceDownloadState.Downloading(0f)
                    val sha256 = downloadArchive(tempArchive) { fraction ->
                        _state.value = VoiceDownloadState.Downloading(fraction)
                    }
                    if (!sha256.equals(KOKORO_EN_SHA256, ignoreCase = true)) {
                        throw IOException("Voice model checksum mismatch")
                    }
                    _state.value = VoiceDownloadState.Extracting
                    val modelDir = extractArchive(tempArchive, stagingDir)
                    install(modelDir, stagingDir)
                    tempArchive.delete()
                    _state.value = VoiceDownloadState.Ready
                } catch (e: CancellationException) {
                    cleanTempFiles()
                    throw e
                } catch (e: Exception) {
                    cleanTempFiles()
                    val reason = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                    _state.value = VoiceDownloadState.Failed(reason)
                }
            }
        }
    }

    /**
     * Removes the installed Kokoro English pack and resets state to Idle.
     * Blocking file IO, so callers must not invoke it on the main thread.
     */
    fun deleteKokoroEn() {
        store.delete(KOKORO_EN_VOICE_ID)
        cleanTempFiles()
        _state.value = VoiceDownloadState.Idle
    }

    private fun downloadArchive(dest: File, onProgress: (Float) -> Unit): String {
        val connection = (URL(KOKORO_EN_DOWNLOAD_URL).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val responseCode = connection.responseCode
            if (responseCode !in HTTP_OK_MIN..HTTP_OK_MAX) {
                throw IOException("Voice model download failed (HTTP $responseCode)")
            }
            val totalBytes = KOKORO_EN_DOWNLOAD_SIZE_BYTES.takeIf { it > 0L }
                ?: connection.contentLengthLong.takeIf { it > 0L }
                ?: 0L
            val digest = MessageDigest.getInstance("SHA-256")
            connection.inputStream.buffered().use { input ->
                DigestOutputStream(FileOutputStream(dest), digest).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE_BYTES)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            val fraction = (downloaded.toFloat() / totalBytes).coerceIn(0f, 1f)
                            onProgress(fraction)
                        }
                    }
                    if (totalBytes > 0L && downloaded != totalBytes) {
                        throw IOException(
                            "Voice model download incomplete ($downloaded of $totalBytes bytes)",
                        )
                    }
                }
            }
            return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
        } finally {
            connection.disconnect()
        }
    }

    private fun extractArchive(archive: File, stagingDir: File): File {
        stagingDir.mkdirs()
        archive.inputStream().buffered().use { input ->
            extractTarBz2(input, stagingDir)
        }
        val nestedDir = File(stagingDir, MODEL_DIR_NAME)
        val modelDir = when {
            nestedDir.isDirectory -> nestedDir
            hasRequiredFiles(stagingDir) -> stagingDir
            else -> throw IOException("Voice archive has an unexpected layout")
        }
        if (!hasRequiredFiles(modelDir)) {
            throw IOException("Voice model is incomplete after extraction")
        }
        return modelDir
    }

    private fun install(modelDir: File, stagingDir: File) {
        val targetDir = store.installDir(KOKORO_EN_VOICE_ID)
        targetDir.parentFile?.mkdirs()
        if (targetDir.exists() && !targetDir.deleteRecursively()) {
            throw IOException("Could not replace the previous voice model")
        }
        if (!modelDir.renameTo(targetDir)) {
            throw IOException("Could not install the voice model")
        }
        if (modelDir != stagingDir) {
            stagingDir.deleteRecursively()
        }
    }

    private fun tempArchiveFile(): File = File(store.rootDir, ".tmp-$KOKORO_EN_VOICE_ID.tar.bz2")

    private fun stagingDir(): File = File(store.rootDir, ".tmp-$KOKORO_EN_VOICE_ID")

    private fun cleanTempFiles() {
        tempArchiveFile().delete()
        stagingDir().deleteRecursively()
    }

    companion object {
        /** Voice pack id for the Kokoro English int8 pack. */
        const val KOKORO_EN_VOICE_ID = "kokoro-en-int8"

        /** Release asset holding the Kokoro English int8 model archive. */
        const val KOKORO_EN_DOWNLOAD_URL =
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-int8-en-v0_19.tar.bz2"

        /** SHA-256 of the pinned archive. Must match the voice pack registry. */
        const val KOKORO_EN_SHA256 =
            "c9f0dd393615805b0bab050c340834d5e684e732aec91c0e860cd30e982c08bd"

        /** Byte size of the pinned archive. */
        const val KOKORO_EN_DOWNLOAD_SIZE_BYTES = 103_248_205L

        /** Top-level directory inside the pinned archive. */
        const val MODEL_DIR_NAME = "kokoro-int8-en-v0_19"

        private const val HTTP_OK_MIN = 200
        private const val HTTP_OK_MAX = 299
        private const val CONNECT_TIMEOUT_MS = 30_000
        private const val READ_TIMEOUT_MS = 60_000
        private const val BUFFER_SIZE_BYTES = 64 * 1024
        private const val USER_AGENT = "iridium-tts"
    }
}

/**
 * Unpacks a `.tar.bz2` stream into [destDir].
 *
 * Every entry is checked against the canonical destination path before any
 * bytes are written, and link entries are refused, so an entry such as
 * `../evil` can never escape [destDir].
 */
internal fun extractTarBz2(input: InputStream, destDir: File) {
    destDir.mkdirs()
    val destCanonical = destDir.canonicalFile
    val tarInput = TarArchiveInputStream(BufferedInputStream(BZip2CompressorInputStream(input)))
    tarInput.use { tar ->
        var entry = tar.nextEntry as? TarArchiveEntry
        while (entry != null) {
            if (entry.isSymbolicLink || entry.isLink) {
                throw IOException("Refusing link entry in voice archive: ${entry.name}")
            }
            val outFile = File(destCanonical, entry.name)
            val outCanonical = outFile.canonicalFile
            val insideDest = outCanonical == destCanonical ||
                outCanonical.path.startsWith(destCanonical.path + File.separator)
            if (!insideDest) {
                throw IOException("Voice archive entry escapes its destination: ${entry.name}")
            }
            if (entry.isDirectory) {
                outFile.mkdirs()
            } else {
                outFile.parentFile?.mkdirs()
                outFile.outputStream().buffered().use { tar.copyTo(it) }
            }
            entry = tar.nextEntry as? TarArchiveEntry
        }
    }
}
