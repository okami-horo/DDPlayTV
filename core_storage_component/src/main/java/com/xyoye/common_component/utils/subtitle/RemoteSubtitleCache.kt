package com.xyoye.common_component.utils.subtitle

import android.os.Build
import android.system.ErrnoException
import android.system.Os
import com.xyoye.common_component.extension.formatFileName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** A complete source identity and a single atomic publication protect concurrent readers. */
object RemoteSubtitleCache {
    private val locks = Array(32) { Mutex() }
    private const val MAX_BYTES = 16 * 1024 * 1024

    fun target(
        root: File,
        source: String,
        identity: String,
        name: String
    ): File {
        val key =
            MessageDigest
                .getInstance("SHA-256")
                .digest("${source.length}:$source$identity".toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        return File(File(File(root, "remote-v2"), key), name.formatFileName().ifBlank { "subtitle" })
    }

    suspend fun save(
        root: File,
        source: String,
        identity: String,
        name: String,
        validate: (File) -> Boolean = {
            true
        },
        open: suspend () -> InputStream?
    ): String? =
        withContext(Dispatchers.IO) {
            val target = target(root, source, identity, name)
            locks[(target.path.hashCode() and Int.MAX_VALUE) % locks.size].withLock {
                var temporary: File? = null
                try {
                    val input = open() ?: return@withLock null
                    input.use {
                        val directory = requireNotNull(target.parentFile)
                        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create subtitle cache")
                        val candidate = File.createTempFile("subtitle-", ".part", directory)
                        temporary = candidate
                        candidate.outputStream().use { output ->
                            val buffer = ByteArray(8192)
                            var size = 0
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                if (size > MAX_BYTES - read) throw IOException("Subtitle exceeds size limit")
                                size += read
                                output.write(buffer, 0, read)
                            }
                            if (size == 0) throw IOException("Empty subtitle")
                            output.fd.sync()
                        }
                        currentCoroutineContext().ensureActive()
                        if (!validate(candidate)) throw IOException("Invalid subtitle content")
                        currentCoroutineContext().ensureActive()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            Files.move(
                                candidate.toPath(),
                                target.toPath(),
                                StandardCopyOption.ATOMIC_MOVE,
                                StandardCopyOption.REPLACE_EXISTING
                            )
                        } else {
                            try {
                                Os.rename(candidate.path, target.path)
                            } catch (error: ErrnoException) {
                                throw IOException("Cannot publish subtitle cache", error)
                            }
                        }
                    }
                    target.absolutePath
                } catch (error: IOException) {
                    android.util.Log.w("RemoteSubtitleCache", "Subtitle cache failed", error)
                    null
                } finally {
                    temporary?.delete()
                }
            }
        }

    /** Only old application-generated two-component paths need provenance recovery. */
    fun legacyName(
        root: File,
        path: String
    ): String? {
        val file = File(path).canonicalFile
        val relative = file.relativeToOrNull(root.canonicalFile) ?: return null
        val parts = relative.invariantSeparatorsPath.split('/')
        return file.name.takeIf { parts.size == 2 && parts[0] !in setOf("..", "remote-v2", "uri_cache") }
    }
}
