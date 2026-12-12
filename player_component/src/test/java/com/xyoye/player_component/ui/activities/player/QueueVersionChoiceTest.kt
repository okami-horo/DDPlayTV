package com.xyoye.player_component.ui.activities.player

import android.database.sqlite.SQLiteException
import com.xyoye.common_component.playback.handoff.PlaybackFileReference
import com.xyoye.common_component.playback.handoff.PlaybackPreparationFailure
import com.xyoye.common_component.playback.handoff.PlaybackSessionVersion
import com.xyoye.common_component.playback.handoff.SeriesPlaybackDescriptor
import com.xyoye.common_component.playback.handoff.SeriesQueueEntry
import com.xyoye.common_component.playback.handoff.SeriesQueueFile
import com.xyoye.data_component.enums.MediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class QueueVersionChoiceTest {
    private val expected = PlaybackSessionVersion("session", 1)
    private val first = file(1, "primary%3ATV%2FA%2Fepisode.mkv")
    private val second = file(2, "primary%3ATV%2FB%2Fepisode.mkv")
    private val files = listOf(first, second)
    private val target = SeriesPlaybackDescriptor(42, listOf(SeriesQueueEntry(1, 1, "E1", files)), 0, 7)

    @Test fun failedVersionAndHistoryReadsKeepPlaybackAndAllowRetry() =
        runTest {
            val listFailure = loadVersionScreen(target, expected, 0, first, { throw SQLiteException() }) { 0 }
            val crossLibrary = second.copy(libraryId = 8)
            val historyFailure = loadVersionScreen(target, expected, 0, first, { listOf(crossLibrary) }) { throw SQLiteException() }
            for (screen in listOf(listFailure, historyFailure)) {
                assertTrue(screen.hasPlayback)
                assertFalse(screen.preparing)
                assertNull(screen.versionChoice)
                assertTrue(screen.failure is PlaybackPreparationFailure.Unknown)
            }
            val retry = loadVersionScreen(target, expected, 0, first, { files }) { if (it == second) 2800L else 0L }
            assertEquals(mapOf(2L to 2800L), retry.versionChoice!!.positions)
        }

    @Test fun cancellationOfEitherReadDoesNotPublishAnError() =
        runTest {
            for (cancelList in listOf(true, false)) {
                val cancelled = CancellationException("superseded")
                try {
                    loadVersionScreen(target, expected, 0, first, { if (cancelList) throw cancelled else files }) { throw cancelled }
                    fail("Cancellation was swallowed")
                } catch (error: CancellationException) {
                    assertSame(cancelled, error)
                }
            }
        }

    @Test fun encodedDocumentPathsAndOpaqueIdsDistinguishSameNameVersions() {
        val labels = versionFileLabels(files)
        assertTrue(labels.getValue(first).contains("TV/A"))
        assertTrue(labels.getValue(second).contains("TV/B"))
        val opaque = listOf(file(3, "233"), file(4, "234"))
        val fallback = versionFileLabels(opaque)
        assertEquals(2, fallback.values.distinct().size)
        assertEquals(fallback, versionFileLabels(opaque.reversed()))
        assertTrue(fallback.values.none { "content://" in it })
    }

    private fun file(
        id: Long,
        document: String
    ): SeriesQueueFile {
        val uri = "content://example/tree/primary%3ATV/document/$document"
        val reference = PlaybackFileReference("key$id", uri, displayTitle = "episode.mkv")
        return SeriesQueueFile(id, 1, 7, 1, MediaType.EXTERNAL_STORAGE, reference, "Library")
    }
}
