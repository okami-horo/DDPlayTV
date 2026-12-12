package com.xyoye.common_component.source.media

import com.xyoye.common_component.source.base.BaseVideoSource
import com.xyoye.common_component.storage.file.StorageFile
import com.xyoye.common_component.storage.transport.PlaybackTransportLease
import com.xyoye.common_component.storage.transport.releaseTransportResources
import com.xyoye.common_component.utils.getFileName
import com.xyoye.data_component.bean.LocalDanmuBean
import com.xyoye.data_component.bean.PlaybackProfile
import com.xyoye.data_component.enums.MediaType
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Created by xyoye on 2023/1/2.
 */

class StorageVideoSource(
    private val playUrl: String,
    private val file: StorageFile,
    videoSources: List<StorageFile>,
    private var danmu: LocalDanmuBean?,
    private var subtitlePath: String?,
    private var audioPath: String?,
    private val playbackProfile: PlaybackProfile,
    private val transportLease: PlaybackTransportLease,
    private val httpHeaders: Map<String, String>? = file.storage.getNetworkHeaders(file)?.toMap(),
    private val releaseResolution: () -> Unit = {}
) : BaseVideoSource(
        videoSources.indexOfFirst { it.uniqueKey() == file.uniqueKey() },
        videoSources
    ) {
    private val released = AtomicBoolean(false)
    private val sourceTitles = videoSources.map { getFileName(it.fileName()) }
    private var queueMetadata: QueueMetadata? = null

    private data class QueueMetadata(
        val index: Int,
        val titles: List<String>,
        val previousIndex: Int?,
        val nextIndex: Int?,
        val directory: Boolean,
        val hasCurrentVersions: Boolean
    )

    /** Read-only controller projection; the active session owns queue selection and acquisition. */
    fun setQueueMetadata(
        index: Int,
        titles: List<String>,
        previousIndex: Int?,
        nextIndex: Int?,
        directory: Boolean,
        hasCurrentVersions: Boolean
    ) {
        require(index in titles.indices)
        queueMetadata = QueueMetadata(index, titles.toList(), previousIndex, nextIndex, directory, hasCurrentVersions)
    }

    override fun getGroupIndex(): Int = queueMetadata?.index ?: super.getGroupIndex()

    override fun getGroupSize(): Int = queueMetadata?.titles?.size ?: super.getGroupSize()

    override fun nextSourceIndex(): Int? {
        val metadata = queueMetadata ?: return super.nextSourceIndex()
        return metadata.nextIndex
    }

    override fun previousSourceIndex(): Int? {
        val metadata = queueMetadata ?: return super.previousSourceIndex()
        return metadata.previousIndex
    }

    override fun hasNextSource(): Boolean = nextSourceIndex() != null

    override fun hasPreviousSource(): Boolean = previousSourceIndex() != null

    override fun automaticNextSourceIndex(): Int? = if (isDirectoryQueue()) null else nextSourceIndex()

    override fun canChooseCurrentVersion(): Boolean = queueMetadata?.hasCurrentVersions == true

    override fun isDirectoryQueue(): Boolean = queueMetadata?.directory == true

    /** Call after backend detachment; this Source is the sole lease owner. */
    fun releasePlaybackResources() {
        if (released.compareAndSet(false, true)) {
            releaseTransportResources(
                transportLease.leaseId,
                listOf(
                    { transportLease.release() },
                    releaseResolution
                )
            )
        }
    }

    override fun getDanmu(): LocalDanmuBean? = danmu

    override fun setDanmu(danmu: LocalDanmuBean?) {
        this.danmu = danmu
    }

    override fun getSubtitlePath(): String? = subtitlePath

    override fun setSubtitlePath(path: String?) {
        subtitlePath = path
    }

    override fun getAudioPath(): String? = audioPath

    override fun setAudioPath(path: String?) {
        audioPath = path
    }

    override fun indexTitle(index: Int): String {
        queueMetadata?.let { return it.titles[index] }
        return sourceTitles[index]
    }

    override fun getVideoUrl(): String = playUrl

    override fun getVideoTitle(): String = file.fileName()

    override fun getCurrentPosition(): Long = file.playHistory?.videoPosition ?: 0

    override fun getMediaType(): MediaType = file.storage.library.mediaType

    override fun getUniqueKey(): String = file.uniqueKey()

    override fun getHttpHeader(): Map<String, String>? = httpHeaders

    override fun getStorageId(): Int = file.storage.library.id

    override fun getStoragePath(): String = file.storagePath()

    fun getStorageFile(): StorageFile = file

    fun getPlaybackProfile(): PlaybackProfile = playbackProfile
}
