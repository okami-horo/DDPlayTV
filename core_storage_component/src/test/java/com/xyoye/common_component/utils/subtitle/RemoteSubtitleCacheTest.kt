package com.xyoye.common_component.utils.subtitle

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.io.InputStream

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class RemoteSubtitleCacheTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun sourceAndCompleteFileIdentityDoNotCollide() =
        runBlocking {
            val root = temporary.root
            val first =
                RemoteSubtitleCache.save(
                    root,
                    "library1",
                    "/ShowA/Season01/Episode01.srt",
                    "Episode01.srt"
                ) { "First".byteInputStream() }!!
            val second =
                RemoteSubtitleCache.save(
                    root,
                    "library1",
                    "/ShowB/Season01/Episode01.srt",
                    "Episode01.srt"
                ) { "Second".byteInputStream() }!!
            val other =
                RemoteSubtitleCache.save(
                    root,
                    "library2",
                    "/ShowA/Season01/Episode01.srt",
                    "Episode01.srt"
                ) { "Other".byteInputStream() }!!
            assertEquals(3, setOf(first, second, other).size)
            assertEquals("First", java.io.File(first).readText())
            assertEquals(first, RemoteSubtitleCache.target(root, "library1", "/ShowA/Season01/Episode01.srt", "Episode01.srt").absolutePath)
            assertTrue(first.endsWith(".srt"))
        }

    @Test
    fun failedAndCancelledCopiesPreserveTheCommittedFileAndCloseStreams() =
        runBlocking {
            val root = temporary.root
            val path = RemoteSubtitleCache.save(root, "source", "key", "x.srt") { "Complete".byteInputStream() }!!
            for (cancel in listOf(false, true)) {
                var closed = false
                val stream =
                    object : InputStream() {
                        var reads = 0

                        override fun read(): Int {
                            if (++reads > 4) {
                                if (cancel) throw CancellationException("fixture") else throw IOException("fixture")
                            }
                            return 'X'.code
                        }

                        override fun close() {
                            closed = true
                        }
                    }
                try {
                    assertNull(RemoteSubtitleCache.save(root, "source", "key", "x.srt") { stream })
                    assertFalse(cancel)
                } catch (_: CancellationException) {
                    assertTrue(cancel)
                }
                assertTrue(closed)
                assertEquals("Complete", java.io.File(path).readText())
                assertFalse(
                    java.io
                        .File(path)
                        .parentFile!!
                        .listFiles()!!
                        .any { it.extension == "part" }
                )
            }
        }

    @Test
    fun concurrentCopiesPublishWholeFiles() =
        runBlocking {
            val root = temporary.root
            val first = "A".repeat(100000)
            val second = "B".repeat(100000)
            val a = async { RemoteSubtitleCache.save(root, "source", "key", "x.srt") { first.byteInputStream() } }
            val b = async { RemoteSubtitleCache.save(root, "source", "key", "x.srt") { second.byteInputStream() } }
            assertEquals(a.await(), b.await())
            assertTrue(java.io.File(a.await()!!).readText() in listOf(first, second))
        }

    @Test
    fun legacyDetectionExcludesManualAndNewPaths() {
        val root = temporary.root
        assertEquals("x.srt", RemoteSubtitleCache.legacyName(root, root.resolve("Season01/x.srt").path))
        for (path in listOf("manual.srt", "uri_cache/x.srt", "remote-v2/key/x.srt", "../outside.srt")) {
            assertNull(path, RemoteSubtitleCache.legacyName(root, root.resolve(path).path))
        }
    }
}
