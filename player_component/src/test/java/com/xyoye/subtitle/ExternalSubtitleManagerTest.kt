package com.xyoye.subtitle

import com.xyoye.common_component.enums.SubtitleRendererBackend
import com.xyoye.data_component.enums.SurfaceType
import com.xyoye.player.subtitle.backend.SubtitleRenderEnvironment
import com.xyoye.player.subtitle.backend.SubtitleRenderer
import com.xyoye.player.subtitle.backend.SubtitleRendererRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ExternalSubtitleManagerTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        SubtitleRendererRegistry.unregister(SubtitleRendererRegistry.current())
        Dispatchers.resetMain()
    }

    @Test
    fun ordinaryTextSubtitle_doesNotReportUnsupportedLibassFormat() =
        runBlocking {
            SubtitleRendererRegistry.register(RecordingRenderer())
            val file =
                temporaryFolder.newFile("subtitle.srt").apply {
                    writeText("1\n00:00:00,000 --> 00:00:03,000\nHello\n\n")
                }
            var unsupportedCount = 0
            val manager = ExternalSubtitleManager { _, _ -> unsupportedCount++ }

            assertTrue(manager.loadSubtitle(file.absolutePath))
            assertEquals(0, unsupportedCount)
            assertTrue(manager.getSubtitle(1000) != null)
        }

    @Test
    fun release_clearsTheRendererThatLoadedTheTrack() =
        runBlocking {
            val original = RecordingRenderer()
            val replacement = RecordingRenderer()
            SubtitleRendererRegistry.register(original)
            val manager = ExternalSubtitleManager()
            assertTrue(manager.loadSubtitle(temporaryFolder.newFile("subtitle.ass").absolutePath))
            SubtitleRendererRegistry.register(replacement)

            manager.release()

            assertEquals(1, original.clearCount)
            assertEquals(0, replacement.clearCount)
        }

    @Test
    fun failedReplacement_retainsTheCommittedText() =
        runBlocking {
            val file =
                temporaryFolder.newFile("old.srt").apply {
                    writeText("1\n00:00:01,000 --> 00:00:05,000\nPrevious\n\n2\n00:00:20,000 --> 00:00:22,000\nLast\n\n")
                }
            val manager = ExternalSubtitleManager()
            assertTrue(manager.loadSubtitle(file.absolutePath))
            assertFalse(manager.loadSubtitle(file.parentFile.resolve("missing.srt").absolutePath))
            assertEquals(listOf("Previous"), manager.getSubtitle(2000)?.text?.map { it.text })
        }

    @Test
    fun malformedSccAndMissingFields_areControlledFailures() =
        runBlocking {
            val manager = ExternalSubtitleManager()
            for ((index, text) in listOf(
                "Scenarist_SCC V1.0\n\n00:00:01:00\tZZZZ\n",
                "Scenarist_SCC V1.0\n\n00:00:01:00\n"
            ).withIndex()) {
                val file = temporaryFolder.newFile("broken$index.scc").apply { writeText(text) }
                assertFalse(manager.loadSubtitle(file.absolutePath))
            }
        }

    @Test
    fun emptyCompatibilityDocumentsFailWithoutReplacingTheCommittedText() =
        runBlocking {
            val original =
                temporaryFolder.newFile("committed.srt").apply {
                    writeText("1\n00:00:00,000 --> 00:00:10,000\nCommitted\n\n")
                }
            val manager = ExternalSubtitleManager()
            assertTrue(manager.loadSubtitle(original.path))
            for ((name, content) in listOf(
                "empty.scc" to "",
                "bom.scc" to "\uFEFF",
                "header.scc" to "Scenarist_SCC V1.0\n",
                "empty.stl" to ""
            )) {
                val file = temporaryFolder.newFile(name).apply { writeText(content) }
                assertFalse(manager.loadSubtitle(file.path))
                assertEquals(listOf("Committed"), manager.getSubtitle(1000)?.text?.map { it.text })
            }
        }

    @Test
    fun cancelledNativeReplacementRetainsThePreviousOwner() =
        runBlocking {
            val renderer = RecordingRenderer()
            SubtitleRendererRegistry.register(renderer)
            val manager = ExternalSubtitleManager()
            val old = temporaryFolder.newFile("old.ass")
            assertTrue(manager.loadSubtitle(old.absolutePath))
            val started = CompletableDeferred<Unit>()
            val pending = CompletableDeferred<Boolean>()
            renderer.load = {
                started.complete(Unit)
                pending.await()
            }
            val request = async { manager.loadSubtitle(temporaryFolder.newFile("slow.ass").absolutePath) }
            started.await()
            request.cancelAndJoin()
            manager.release()
            assertEquals(1, renderer.clearCount)
        }

    @Test
    fun nativeReplacementTransfersOwnershipWithoutClearingTheNewTrack() =
        runBlocking {
            val renderer = RecordingRenderer()
            SubtitleRendererRegistry.register(renderer)
            val manager = ExternalSubtitleManager()
            assertTrue(manager.loadSubtitle(temporaryFolder.newFile("first.ass").absolutePath))
            assertTrue(manager.loadSubtitle(temporaryFolder.newFile("second.ass").absolutePath))
            assertEquals(0, renderer.clearCount)
            manager.release()
            assertEquals(1, renderer.clearCount)
        }

    @Test
    fun singleLongAndLastCaptions_remainVisibleUntilTheirEndIncludingSeekBackwards() =
        runBlocking {
            val file =
                temporaryFolder.newFile("intervals.srt").apply {
                    writeText(
                        "1\n00:00:01,000 --> 00:00:40,000\nLong\n\n2\n00:00:20,000 --> 00:00:22,000\nOverlap\n\n3\n00:00:45,000 --> 00:00:50,000\nLast\n\n"
                    )
                }
            val manager = ExternalSubtitleManager()
            assertTrue(manager.loadSubtitle(file.absolutePath))

            fun texts(time: Long) = manager.getSubtitle(time)?.text?.map { it.text }
            assertEquals(listOf("Long"), texts(999))
            assertEquals(listOf("Long"), texts(19000))
            assertEquals(listOf("Long", "Overlap"), texts(21000))
            assertEquals(listOf("Last"), texts(48000))
            assertEquals(emptyList<String>(), texts(50001))
            assertEquals(listOf("Long"), texts(40000))
            assertEquals(emptyList<String>(), texts(-20))
            val single =
                temporaryFolder.newFile("single.srt").apply {
                    writeText("1\n00:00:01,000 --> 00:00:30,000\nSingle\n\n")
                }
            assertTrue(manager.loadSubtitle(single.absolutePath))
            assertEquals(listOf("Single"), texts(20000))
            assertEquals(emptyList<String>(), texts(30001))
        }

    @Test
    fun indexedLookupSupportsAFullLengthSubtitleSetAndRandomSeeks() =
        runBlocking {
            fun time(ms: Long): String = "%02d:%02d:%02d,%03d".format(ms / 3600000, ms / 60000 % 60, ms / 1000 % 60, ms % 1000)
            val file =
                temporaryFolder.newFile("long-film.srt").apply {
                    bufferedWriter().use { output ->
                        repeat(
                            10000
                        ) { index ->
                            output.write(
                                "${index + 1}\n${time(index * 1000L)} --> ${time(index * 1000L + 600)}\nLine $index\n\n"
                            )
                        }
                    }
                }
            val manager = ExternalSubtitleManager()
            assertTrue(manager.loadSubtitle(file.path))
            val started = System.nanoTime()
            repeat(1000) { query ->
                val index = query * 7919 % 10000
                assertEquals(listOf("Line $index"), manager.getSubtitle(index * 1000L + 300)?.text?.map { it.text })
            }
            println("1000 random lookups / 10000 captions: ${(System.nanoTime() - started) / 1000000}ms")
        }

    private class RecordingRenderer : SubtitleRenderer {
        override val backend = SubtitleRendererBackend.LIBASS
        var clearCount = 0
        var load: suspend (String) -> Boolean = { true }

        override fun bind(environment: SubtitleRenderEnvironment) = Unit

        override fun release() = Unit

        override fun render(subtitle: MixedSubtitle) = false

        override fun onSurfaceTypeChanged(surfaceType: SurfaceType) = Unit

        override fun supportsExternalTrack(extension: String) = extension == "ass"

        override suspend fun loadExternalSubtitle(path: String) = load(path)

        override fun clearExternalSubtitle() {
            clearCount++
        }
    }
}
