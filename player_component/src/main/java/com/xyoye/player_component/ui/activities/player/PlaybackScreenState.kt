package com.xyoye.player_component.ui.activities.player

import android.net.Uri
import com.xyoye.common_component.playback.handoff.PlaybackPreparationFailure
import com.xyoye.common_component.playback.handoff.PlaybackSessionVersion
import com.xyoye.common_component.playback.handoff.SeriesPlaybackDescriptor
import com.xyoye.common_component.playback.handoff.SeriesQueueFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Presentation-only preparation/error state; source ownership remains in ActivePlaybackSession. */
internal data class PlaybackScreenState(
    val preparing: Boolean = false,
    val hasPlayback: Boolean = false,
    val failure: PlaybackPreparationFailure? = null,
    val versionChoice: QueueVersionChoice? = null
)

internal data class QueueVersionChoice(
    val failure: PlaybackPreparationFailure.VersionSelectionRequired,
    val expected: PlaybackSessionVersion,
    val index: Int,
    val currentFile: SeriesQueueFile?,
    val positions: Map<Long, Long>
)

internal suspend fun loadVersionScreen(
    target: SeriesPlaybackDescriptor,
    expected: PlaybackSessionVersion,
    index: Int,
    currentFile: SeriesQueueFile?,
    loadOptions: suspend () -> List<SeriesQueueFile>,
    loadPosition: suspend (SeriesQueueFile) -> Long?
): PlaybackScreenState {
    val playing = PlaybackScreenState(hasPlayback = true)
    return try {
        val options = loadOptions()
        if (options.isEmpty()) return playing.copy(failure = PlaybackPreparationFailure.FileMissing)
        if (options.size == 1 && options.single() == currentFile) return playing
        val positions =
            options
                .mapNotNull { file ->
                    loadPosition(file)?.takeIf { it > 0 }?.let { file.assetId to it }
                }.toMap()
        val selection = PlaybackPreparationFailure.VersionSelectionRequired(target, options)
        playing.copy(failure = selection, versionChoice = QueueVersionChoice(selection, expected, index, currentFile, positions))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        currentCoroutineContext().ensureActive()
        playing.copy(failure = PlaybackPreparationFailure.Unknown(failure.javaClass.simpleName))
    }
}

internal fun versionFileLabels(options: List<SeriesQueueFile>): Map<SeriesQueueFile, String> {
    val names = options.associateWith { it.file.displayTitle ?: it.file.storagePath.substringAfterLast('/') }
    val counts = options.groupingBy { it.libraryId to names.getValue(it) }.eachCount()
    val labels =
        names.mapValues { (file, name) ->
            if (counts.getValue(file.libraryId to name) == 1) return@mapValues name
            val path = file.file.storagePath
            val parent =
                if (path.startsWith("content://")) {
                    Uri
                        .parse(path)
                        .lastPathSegment
                        ?.takeIf { it.endsWith("/$name") }
                        ?.substringBeforeLast('/')
                } else {
                    path.substringBeforeLast('/', "")
                }
            if (parent.isNullOrBlank()) "文件 #${file.assetId} · $name" else "$parent · $name"
        }
    val duplicates = options.groupingBy { it.libraryId to labels.getValue(it) }.eachCount()
    return labels.mapValues { (file, label) ->
        if (duplicates.getValue(file.libraryId to label) > 1) "文件 #${file.assetId} · $label" else label
    }
}
