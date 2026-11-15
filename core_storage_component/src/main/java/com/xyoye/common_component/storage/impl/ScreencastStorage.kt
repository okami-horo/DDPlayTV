package com.xyoye.common_component.storage.impl

import android.net.Uri
import com.xyoye.common_component.database.DatabaseProvider
import com.xyoye.common_component.network.repository.ResourceRepository
import com.xyoye.common_component.network.repository.ScreencastRepository
import com.xyoye.common_component.storage.AbstractStorage
import com.xyoye.common_component.storage.file.StorageFile
import com.xyoye.common_component.storage.file.impl.ScreencastStorageFile
import com.xyoye.common_component.storage.helper.ScreencastConstants
import com.xyoye.common_component.storage.transport.PlaybackTransportLease
import com.xyoye.common_component.storage.transport.PlaybackTransportProvider
import com.xyoye.common_component.storage.transport.directPlaybackTransport
import com.xyoye.common_component.utils.ErrorReportHelper
import com.xyoye.common_component.utils.JsonHelper
import com.xyoye.common_component.utils.PathHelper
import com.xyoye.common_component.utils.SubtitleXml
import com.xyoye.common_component.utils.danmu.DanmuFinder
import com.xyoye.common_component.utils.getFileName
import com.xyoye.common_component.utils.getFileNameNoExtension
import com.xyoye.common_component.utils.subtitle.RemoteSubtitleCache
import com.xyoye.data_component.bean.LocalDanmuBean
import com.xyoye.data_component.bean.PlaybackProfile
import com.xyoye.data_component.data.DanmuEpisodeData
import com.xyoye.data_component.data.screeencast.ScreencastData
import com.xyoye.data_component.data.screeencast.ScreencastVideoData
import com.xyoye.data_component.entity.MediaLibraryEntity
import com.xyoye.data_component.entity.PlayHistoryEntity
import fi.iki.elonen.NanoHTTPD
import java.io.InputStream

/**
 * Created by xyoye on 2023/4/12
 */

class ScreencastStorage internal constructor(
    library: MediaLibraryEntity,
    private val loadHistory: suspend (String, Int) -> PlayHistoryEntity?,
    private val saveHistory: suspend (PlayHistoryEntity) -> Unit
) : AbstractStorage(library),
    PlaybackTransportProvider {
    constructor(library: MediaLibraryEntity) : this(
        library,
        { key, id -> DatabaseProvider.instance.getPlayHistoryDao().getPlayHistory(key, id) },
        { DatabaseProvider.instance.getPlayHistoryDao().insert(it) }
    )

    private var screencastData: ScreencastData? = null

    override suspend fun listFiles(file: StorageFile): List<StorageFile> = directoryFiles

    override suspend fun getRootFile(): StorageFile? =
        screencastData?.let { data ->
            directoryFiles.firstOrNull { file ->
                file.uniqueKey() == data.playUniqueKey
            }
        }

    override suspend fun openFile(file: StorageFile): InputStream? = null

    override suspend fun pathFile(
        path: String,
        isDirectory: Boolean
    ): StorageFile? = null

    override suspend fun historyFile(history: PlayHistoryEntity): StorageFile {
        val uri = Uri.parse(history.url)
        val httpHeader = history.httpHeader?.run { JsonHelper.parseJsonMap(this) }

        val videoData =
            ScreencastVideoData(
                history.videoName,
                history.uniqueKey,
                history.episodeId,
                history.danmuPath?.let { getFileName(it) },
                history.subtitlePath?.let { getFileName(it) },
                history.videoPosition,
                history.videoDuration,
            )

        val screencastData =
            ScreencastData(
                uri.port,
                listOf(videoData),
                history.uniqueKey,
                httpHeader,
            ).apply {
                ip = uri.host
            }
        this.screencastData = screencastData
        val file = ScreencastStorageFile(this, screencastData, videoData).also { it.playHistory = history }
        directoryFiles = listOf(file)
        return file
    }

    override suspend fun acquirePlaybackTransport(
        file: StorageFile,
        profile: PlaybackProfile
    ): PlaybackTransportLease = directPlaybackTransport(file.fileUrl())

    override fun getNetworkHeaders(): Map<String, String>? = screencastData?.httpHeader

    override suspend fun cacheDanmu(file: StorageFile): LocalDanmuBean? {
        val videoData = (file as ScreencastStorageFile).getRealFile()
        val danmuFileName = videoData.danmuFileName
        if (danmuFileName.isNullOrEmpty()) {
            return null
        }

        val danmuUrl =
            screencastData?.let { ScreencastConstants.ProviderApi.DANMU.buildUrl(it, videoData) }
                ?: return null
        val stream =
            ResourceRepository.getResourceResponseBody(danmuUrl).getOrNull()?.byteStream()
                ?: return null
        val episode =
            DanmuEpisodeData(
                animeTitle = "screencast",
                episodeId = videoData.episodeId.orEmpty(),
                episodeTitle = getFileNameNoExtension(danmuFileName),
            )
        return DanmuFinder.instance.saveStream(episode, stream)
    }

    override suspend fun cacheSubtitle(file: StorageFile): String? {
        val videoData = (file as ScreencastStorageFile).getRealFile()
        val subtitleFileName = videoData.subtitleFileName
        if (subtitleFileName.isNullOrEmpty()) {
            return null
        }

        val sender = screencastData ?: return null
        val subtitleUrl = ScreencastConstants.ProviderApi.SUBTITLE.buildUrl(sender, videoData)

        try {
            val result = ResourceRepository.getResourceResponse(subtitleUrl)
            val response = result.getOrNull() ?: return null
            if (response.code() != NanoHTTPD.Response.Status.OK.requestStatus) return null
            val responseBody = response.body() ?: return null

            // 下载并使用投屏字幕
            return responseBody.use {
                RemoteSubtitleCache.save(
                    PathHelper.getSubtitleDirectory(),
                    "${library.mediaType}:${library.id}:${sender.ip}:${sender.port}",
                    file.uniqueKey() + ":" + subtitleFileName,
                    subtitleFileName,
                    validate = { candidate -> !subtitleFileName.endsWith(".xml", true) || SubtitleXml.isTtml(candidate.inputStream()) }
                ) { it.byteStream() }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            ErrorReportHelper.postCatchedException(e, "Screencast", "缓存字幕失败: $subtitleFileName")
        }
        return null
    }

    override suspend fun recoverSubtitle(
        file: StorageFile,
        name: String
    ): String? {
        val current = (file as ScreencastStorageFile).getRealFile().subtitleFileName ?: return null
        if (current != name) return null
        return cacheSubtitle(file)
    }

    override suspend fun test(): Boolean {
        val result =
            ScreencastRepository.init(
                "http://${library.screencastAddress}:${library.port}",
                library.password,
            )
        if (result.isFailure) {
            val exception = result.exceptionOrNull()
            ErrorReportHelper.postCatchedExceptionWithContext(
                exception ?: RuntimeException("Unknown screencast init error"),
                "ScreencastStorage",
                "test",
                params =
                    mapOf(
                        "address" to library.screencastAddress,
                        "port" to library.port,
                    ),
                message = "初始化投屏服务失败",
            )
            return false
        }
        return true
    }

    /**
     * 绑定投屏数据
     */
    suspend fun bindScreencastData(data: ScreencastData) {
        screencastData = data
        directoryFiles =
            data.relatedVideos.map {
                ScreencastStorageFile(this, data, it).apply {
                    playHistory = findPlayHistory(it)
                }
            }
    }

    /**
     * 寻找视频的播放记录
     */
    private suspend fun findPlayHistory(videoData: ScreencastVideoData): PlayHistoryEntity? {
        val playHistory = loadHistory(videoData.uniqueKey, library.id)

        // 播放进度优先级，投屏资源进度 > 历史记录进度
        if (videoData.position == 0L && videoData.duration == 0L) {
            return playHistory
        }

        val newHistory =
            playHistory ?: PlayHistoryEntity(
                0,
                "",
                "",
                mediaType = library.mediaType,
                uniqueKey = videoData.uniqueKey,
                storageId = library.id,
            )
        return newHistory
            .copy(
                videoPosition = videoData.position,
                videoDuration = videoData.duration,
            ).also {
                saveHistory(it)
            }
    }
}
