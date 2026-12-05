package com.xyoye.common_component.metadata

import androidx.room.withTransaction
import com.xyoye.common_component.network.tmdb.TmdbFailure
import com.xyoye.common_component.storage.catalog.CatalogDirectorySnapshot
import com.xyoye.common_component.storage.catalog.CatalogSourceReader
import com.xyoye.data_component.entity.MediaLibraryEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SeriesScanState(
    val seriesId: Long,
    val title: String = "剧集",
    val running: Boolean = true,
    val cancelled: Boolean = false,
    val directories: Int = 0,
    val checked: Int = 0,
    val missing: Int = 0,
    val restored: Int = 0,
    val renamed: Int = 0,
    val newEpisodes: Set<Pair<Int, Int>> = emptySet(),
    val newVersions: Int = 0,
    val pending: Int = 0,
    val uncheckedSources: Map<Int, String> = emptyMap(),
    val failure: String? = null
) {
    val warning get() = uncheckedSources.isNotEmpty() || failure != null

    val summary: String
        get() {
            val progress = "已核对 $checked/$directories 个目录"
            if (cancelled) return "已停止 · $progress"
            if (running) return if (directories == 0) "正在读取目录…" else progress
            if (failure != null) return metadataFailureText(failure)
            if (directories == 0) return "还没有可扫描的目录，请从媒体库找到剧集文件。"
            if (checked == 0) return "未能核对目录 · 检查来源连接、登录或权限后重试"
            return listOfNotNull(
                "新增 ${newEpisodes.size} 集".takeIf { newEpisodes.isNotEmpty() },
                "新增 $newVersions 个版本".takeIf { newVersions > 0 },
                "$restored 个版本恢复".takeIf { restored > 0 },
                "本次确认 $missing 个文件缺失".takeIf { missing > 0 },
                "更新 $renamed 个文件名".takeIf { renamed > 0 },
                "$pending 个文件待识别".takeIf { pending > 0 },
                uncheckedSources.values.singleOrNull()?.let { "$it 未能核对" }
                    ?: "${uncheckedSources.size} 个来源未能核对".takeIf { uncheckedSources.size > 1 }
            ).joinToString(" · ").ifEmpty { "已核对 $checked 个目录，剧集无变化" }
        }
}

internal class SeriesEpisodeScanner(
    private val repository: MetadataRepository,
    private val readDirectory: suspend (MediaLibraryEntity, String) -> CatalogDirectorySnapshot,
    private val sourceLock: suspend (Int) -> Mutex
) {
    private val recognizer = AutomaticMetadataRecognizer(repository)

    suspend fun scan(
        seriesId: Long,
        preferredLibrary: Int?,
        update: ((SeriesScanState) -> SeriesScanState) -> Unit
    ) = coroutineScope {
        val work = repository.dao.work("tv", seriesId) ?: throw StaleMetadataResult()
        val assets = repository.dao.seriesAssets(seriesId)
        val existingIds = assets.mapTo(hashSetOf()) { it.assetId }
        val existingEpisodes =
            repository.dao
                .playbackEpisodes(seriesId)
                .filter { it.assetId in existingIds }
                .mapTo(hashSetOf()) { it.seasonNumber to it.episodeNumber }
        val libraryDao = repository.database.getMediaLibraryDao()
        val targets =
            repository.database.withTransaction {
                assets.groupBy { it.libraryId }.entries.sortedBy { it.key != preferredLibrary }.mapNotNull { (id, items) ->
                    val library = libraryDao.getById(id) ?: return@mapNotNull null
                    val source = repository.dao.source(id) ?: return@mapNotNull null
                    val directories =
                        items
                            .filter {
                                it.contentGeneration == source.contentGeneration &&
                                    CatalogSourceReader.canScanDirectory(library, it.parentPath)
                            }.groupBy {
                                CatalogSourceReader.directoryKey(library.mediaType, it.parentPath)
                            }
                    if (directories.isEmpty()) null else Triple(library, source, directories)
                }
            }
        update { it.copy(title = work.title, directories = targets.sumOf { (_, _, directories) -> directories.size }) }
        for ((library, source, directories) in targets) {
            launch(start = CoroutineStart.UNDISPATCHED) {
                sourceLock(library.id).withLock {
                    val known =
                        repository.dao.seriesAssets(seriesId).filter { it.libraryId == library.id }.groupBy {
                            CatalogSourceReader.directoryKey(library.mediaType, it.parentPath)
                        }
                    for (path in directories.keys) {
                        try {
                            currentCoroutineContext().ensureActive()
                            repository.requireSource(source)
                            val snapshot = readDirectory(library, path)
                            if (CatalogSourceReader.directoryKey(library.mediaType, snapshot.path) != path) {
                                throw TmdbFailure("DIRECTORY_INCOMPLETE")
                            }
                            val (missing, restored, renamed) =
                                repository.reconcileSeriesDirectory(
                                    seriesId,
                                    source,
                                    known[path].orEmpty(),
                                    snapshot
                                )
                            update {
                                it.copy(
                                    checked = it.checked + 1,
                                    missing = it.missing + missing,
                                    restored = it.restored + restored,
                                    renamed =
                                        it.renamed + renamed
                                )
                            }
                            for (file in snapshot.files) {
                                currentCoroutineContext().ensureActive()
                                if (!recognizer.matchesSeries(file.fileName, file.parentPath, work)) continue
                                val asset = repository.indexSeriesCandidate(file, source, seriesId) ?: continue
                                val result =
                                    try {
                                        recognizer.recognize(asset, force = true, sameWork = work, seriesScanSource = source)
                                    } catch (_: TmdbFailure) {
                                        "FAILED"
                                    }
                                if (result == "MATCHED") {
                                    val episodes =
                                        repository.dao
                                            .bindingEpisodes(asset.assetId)
                                            .map { it.seasonNumber to it.episodeNumber }
                                            .filterNot { it in existingEpisodes }
                                    update {
                                        val addsEpisode = episodes.any { episode -> episode !in it.newEpisodes }
                                        it.copy(
                                            newEpisodes = it.newEpisodes + episodes,
                                            newVersions = it.newVersions + if (addsEpisode) 0 else 1
                                        )
                                    }
                                } else if (result != "SKIPPED") {
                                    update { it.copy(pending = it.pending + 1) }
                                }
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            update {
                                it.copy(
                                    uncheckedSources =
                                        it.uncheckedSources + (library.id to library.displayName.ifBlank { "来源 ${library.id}" })
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
