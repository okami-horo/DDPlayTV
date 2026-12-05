package com.xyoye.common_component.storage

import android.net.Uri
import com.xyoye.common_component.extension.formatFileName
import com.xyoye.common_component.storage.file.StorageFile
import com.xyoye.common_component.utils.PathHelper
import com.xyoye.common_component.utils.SubtitleXml
import com.xyoye.common_component.utils.danmu.DanmuFinder
import com.xyoye.common_component.utils.getDirPath
import com.xyoye.common_component.utils.getFileNameNoExtension
import com.xyoye.common_component.utils.getParentFolderName
import com.xyoye.common_component.utils.isDanmuFile
import com.xyoye.common_component.utils.subtitle.RemoteSubtitleCache
import com.xyoye.common_component.utils.subtitle.SubtitleFinder
import com.xyoye.data_component.bean.LocalDanmuBean
import com.xyoye.data_component.data.DanmuEpisodeData
import com.xyoye.data_component.entity.MediaLibraryEntity
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException

/**
 * Created by xyoye on 2022/12/29
 */

abstract class AbstractStorage(
    libraryEntity: MediaLibraryEntity
) : Storage {
    // Resolver instances must preserve protocol failures for structured playback errors.
    internal var throwPlaybackErrors: Boolean = false

    protected fun <T> directoryPage(
        items: List<T>?,
        offset: Int,
        limit: Int,
        total: Long? = null
    ): List<T> {
        val page = items.orEmpty()
        val nextOffset = offset.toLong() + page.size
        if (throwPlaybackErrors &&
            (
                items == null &&
                    (offset != 0 || total != 0L) ||
                    total != null &&
                    (nextOffset > total || page.size < limit && nextOffset < total)
            )
        ) {
            throw IOException("DIRECTORY_INCOMPLETE")
        }
        return page
    }

    override var library: MediaLibraryEntity = libraryEntity

    override var directory: StorageFile? = null

    override var directoryFiles: List<StorageFile> = emptyList()

    override var rootUri: Uri = Uri.parse(libraryEntity.url)

    override suspend fun openDirectory(
        file: StorageFile,
        refresh: Boolean
    ): List<StorageFile> {
        val files = listFiles(file)
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        this.directory = file
        this.directoryFiles = files
        return directoryFiles
    }

    override fun close() {
        // do nothing
    }

    /**
     * 在根路径中定位到相对路径或绝对路径
     */
    protected fun resolvePath(path: String): Uri =
        if (path.startsWith(File.separator)) {
            rootUri.buildUpon().path(path).build()
        } else {
            rootUri.buildUpon().appendPath(path).build()
        }

    override fun getNetworkHeaders(): Map<String, String>? = null

    abstract suspend fun listFiles(file: StorageFile): List<StorageFile>

    override suspend fun cacheDanmu(file: StorageFile): LocalDanmuBean? {
        val danmuName = getFileNameNoExtension(file.fileName())
        val danmuFileName = "$danmuName.xml"
        val danmuFile =
            directoryFiles.find {
                it.isFile() && isDanmuFile(it.fileName()) && it.fileName() == danmuFileName
            } ?: return null

        val inputStream = openFile(danmuFile) ?: return null
        val directoryName = getParentFolderName(danmuFile.filePath())
        val episode =
            DanmuEpisodeData(
                animeTitle = directoryName,
                episodeTitle = getFileNameNoExtension(file.fileName()),
            )

        return DanmuFinder.instance.saveStream(episode, inputStream)
    }

    override suspend fun cacheSubtitle(file: StorageFile): String? {
        val candidates =
            directoryFiles
                .filter { it.isFile() }
                .run {
                    SubtitleFinder.candidates(this, file.fileName()) { it.fileName() }
                }
        for (candidate in candidates) {
            cacheSubtitleFile(candidate)?.let { return it }
        }
        return null
    }

    override suspend fun recoverSubtitle(
        file: StorageFile,
        name: String
    ): String? {
        val parent = pathFile(getDirPath(file.filePath(), "/").ifBlank { "/" }, isDirectory = true) ?: return null
        openDirectory(parent, refresh = false)
        val target = directoryFiles.filter { it.isFile() && it.fileName().formatFileName() == name }.singleOrNull() ?: return null
        return cacheSubtitleFile(target)
    }

    protected suspend fun cacheSubtitleFile(file: StorageFile): String? =
        RemoteSubtitleCache.save(
            PathHelper.getSubtitleDirectory(),
            "${library.mediaType}:${library.id}",
            file.uniqueKey(),
            file.fileName(),
            validate = { candidate -> !file.fileName().endsWith(".xml", true) || SubtitleXml.isTtml(candidate.inputStream()) }
        ) { openFile(file) }

    override fun supportSearch(): Boolean = false

    override suspend fun search(keyword: String): List<StorageFile> = emptyList()

    override suspend fun test(): Boolean = true
}
