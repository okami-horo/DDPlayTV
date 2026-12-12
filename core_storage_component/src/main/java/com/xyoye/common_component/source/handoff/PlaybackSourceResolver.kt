package com.xyoye.common_component.source.handoff

import android.net.Uri
import com.xyoye.common_component.database.DatabaseProvider
import com.xyoye.common_component.database.repository.MediaLibraryRepository
import com.xyoye.common_component.network.request.NetworkException
import com.xyoye.common_component.playback.handoff.PlayHistoryDescriptor
import com.xyoye.common_component.playback.handoff.PlaybackDescriptor
import com.xyoye.common_component.playback.handoff.PlaybackFileReference
import com.xyoye.common_component.playback.handoff.PlaybackPreparationFailure
import com.xyoye.common_component.playback.handoff.PlaybackSourceView
import com.xyoye.common_component.playback.handoff.ScreencastDescriptor
import com.xyoye.common_component.playback.handoff.SeriesPlaybackDescriptor
import com.xyoye.common_component.playback.handoff.SeriesQueueFile
import com.xyoye.common_component.playback.handoff.SeriesVersionSpec
import com.xyoye.common_component.playback.handoff.StoredLibraryFileDescriptor
import com.xyoye.common_component.services.PlaybackMetadataFile
import com.xyoye.common_component.source.factory.StorageVideoSourceFactory
import com.xyoye.common_component.source.media.StorageVideoSource
import com.xyoye.common_component.storage.AbstractStorage
import com.xyoye.common_component.storage.Storage
import com.xyoye.common_component.storage.StorageFactory
import com.xyoye.common_component.storage.catalog.CatalogSourceReader
import com.xyoye.common_component.storage.credential.CredentialUnavailableException
import com.xyoye.common_component.storage.credential.MediaLibraryCredentialResolver
import com.xyoye.common_component.storage.file.StorageFile
import com.xyoye.common_component.storage.impl.ScreencastStorage
import com.xyoye.common_component.storage.transport.TransportAcquisitionException
import com.xyoye.common_component.storage.transport.TransportAcquisitionFailure
import com.xyoye.common_component.storage.transport.releaseTransportResources
import com.xyoye.common_component.utils.comparator.FileNameComparator
import com.xyoye.data_component.bean.PlaybackProfile
import com.xyoye.data_component.data.screeencast.ScreencastData
import com.xyoye.data_component.data.screeencast.ScreencastVideoData
import com.xyoye.data_component.entity.CatalogSourceState
import com.xyoye.data_component.entity.MediaAsset
import com.xyoye.data_component.entity.MediaLibraryEntity
import com.xyoye.data_component.entity.PlayHistoryEntity
import com.xyoye.data_component.enums.MediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean

sealed interface PlaybackResolutionResult {
    class Success(
        val playback: ResolvedPlayback
    ) : PlaybackResolutionResult

    class Failure(
        val failure: PlaybackPreparationFailure
    ) : PlaybackResolutionResult
}

/** Source owns all resources. These descriptors and queue entries contain only recoverable inputs. */
class ResolvedPlayback(
    val source: StorageVideoSource,
    val descriptor: PlaybackDescriptor,
    val identity: PlaybackSourceView,
    queue: List<PlaybackDescriptor>,
    val metadataFile: PlaybackMetadataFile? = null,
    val playableVersionCount: Int = 1
) {
    val queue: List<PlaybackDescriptor> = Collections.unmodifiableList(queue.toList())
}

class PlaybackSourceResolver internal constructor(
    private val loadLibrary: suspend (Int) -> MediaLibraryEntity?,
    private val loadHistory: suspend (Int) -> PlayHistoryEntity?,
    private val findHistory: suspend (String, Int) -> PlayHistoryEntity?,
    private val backfillHistory: suspend (PlayHistoryEntity) -> Unit,
    private val createStorage: (MediaLibraryEntity) -> Storage?,
    private val resolveCredentials: (MediaLibraryEntity) -> MediaLibraryEntity,
    private val createSource: suspend (StorageFile, PlaybackProfile?, () -> Unit) -> StorageVideoSource?,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val catalogSource: suspend (Int) -> CatalogSourceState? = { null },
    private val loadAsset: suspend (Long) -> MediaAsset? = { null }
) {
    constructor() : this(
        MediaLibraryRepository::getById,
        { DatabaseProvider.instance.getPlayHistoryDao().getById(it) },
        { key, id -> DatabaseProvider.instance.getPlayHistoryDao().getPlayHistory(key, id) },
        { DatabaseProvider.instance.getPlayHistoryDao().backfillIdentity(it.id, it.uniqueKey, it.storagePath.orEmpty(), it.storageId!!) },
        StorageFactory::createStorage,
        { library ->
            if (library.mediaType in credentialMediaTypes) MediaLibraryCredentialResolver.resolveForPlayback(library) else library
        },
        { file, profile, cleanup ->
            StorageVideoSourceFactory.create(
                file,
                profile ?: StorageVideoSourceFactory.resolvePlaybackProfile(),
                listOf(file),
                cleanup
            )
        },
        catalogSource = MediaLibraryRepository::catalogVersion,
        loadAsset = { DatabaseProvider.instance.getMetadataDao().asset(it) }
    )

    suspend fun resolve(
        descriptor: PlaybackDescriptor,
        profile: PlaybackProfile? = null
    ): PlaybackResolutionResult = checkNotNull(resolve(descriptor, profile, nativePreload = false))

    /** A file with a resume point requires a controlled switch, before any transport is opened. */
    suspend fun resolveNativeSeries(descriptor: SeriesPlaybackDescriptor): PlaybackResolutionResult? =
        resolve(descriptor, null, nativePreload = true)

    private suspend fun resolve(
        descriptor: PlaybackDescriptor,
        profile: PlaybackProfile?,
        nativePreload: Boolean
    ): PlaybackResolutionResult? {
        val ownership = ResolutionOwnership()
        var source: StorageVideoSource? = null
        var delivered = false
        try {
            val result =
                withContext(ioDispatcher) {
                    val resolved = resolveFile(descriptor, ownership, nativePreload) ?: return@withContext null
                    val file = resolved.file
                    if (!file.isFile()) fail(PlaybackPreparationFailure.FileMissing)
                    if (!file.canRead()) fail(PlaybackPreparationFailure.PermissionDenied)
                    if (file.storage.library.mediaType == MediaType.LOCAL_STORAGE) {
                        val local = java.io.File(file.filePath())
                        if (!local.isFile) fail(PlaybackPreparationFailure.FileMissing)
                        if (!local.canRead()) fail(PlaybackPreparationFailure.PermissionDenied)
                    }
                    ensureActive()
                    val created =
                        createSource(file, profile, ownership::close)
                            ?: fail(PlaybackPreparationFailure.FileMissing)
                    source = created
                    ensureActive()
                    val selectedFile = (resolved.descriptor as? SeriesPlaybackDescriptor)?.selectedFile
                    if (selectedFile != null && !validSeriesFile(selectedFile)) fail(PlaybackPreparationFailure.FileMissing)
                    // SMB/FTP factories acquire a second connection. Retire this metadata query now.
                    if (file.storage.library.mediaType in isolatedMediaTypes) ownership.close()
                    val identity =
                        PlaybackSourceView(
                            file.uniqueKey(),
                            file.uniqueKey(),
                            file.storage.library.mediaType,
                            (resolved.descriptor as? SeriesPlaybackDescriptor)?.displayTitle() ?: file.fileName(),
                            file.storage.library.id
                        )
                    PlaybackResolutionResult.Success(
                        ResolvedPlayback(
                            created,
                            resolved.descriptor,
                            identity,
                            resolved.queue,
                            resolved.metadataFile,
                            resolved.playableVersionCount
                        )
                    )
                }
            delivered = result != null
            return result
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            currentCoroutineContext().ensureActive()
            throwWrappedCancellation(failure)
            return PlaybackResolutionResult.Failure(classify(failure))
        } finally {
            if (!delivered) {
                withContext(NonCancellable + ioDispatcher) {
                    source?.releasePlaybackResources()
                    ownership.close()
                }
            }
        }
    }

    private suspend fun resolveFile(
        descriptor: PlaybackDescriptor,
        owner: ResolutionOwnership,
        nativePreload: Boolean
    ): FileResolution? =
        when (descriptor) {
            is StoredLibraryFileDescriptor -> resolveLibrary(descriptor, owner)
            is PlayHistoryDescriptor -> resolveHistory(descriptor, owner)
            is SeriesPlaybackDescriptor -> resolveSeries(descriptor, owner, nativePreload)
            is ScreencastDescriptor -> {
                if (descriptor.senderAddress.isBlank() ||
                    descriptor.port !in 1..65535 ||
                    descriptor.relatedVideos.none { it.uniqueKey == descriptor.playUniqueKey }
                ) {
                    fail(PlaybackPreparationFailure.InvalidDescriptor)
                }
                val library =
                    MediaLibraryEntity(
                        displayName = "投屏",
                        url = "",
                        mediaType = MediaType.SCREEN_CAST,
                        screencastAddress = descriptor.senderAddress,
                        port = descriptor.port
                    )
                val storage = owner.storage(library) as? ScreencastStorage ?: fail(PlaybackPreparationFailure.UnsupportedSource)
                val data =
                    ScreencastData(
                        descriptor.port,
                        descriptor.relatedVideos.map {
                            ScreencastVideoData(
                                it.title,
                                it.uniqueKey,
                                it.episodeId,
                                it.danmuFileName,
                                it.subtitleFileName,
                                it.positionMs,
                                it.durationMs
                            )
                        },
                        descriptor.playUniqueKey,
                        descriptor.httpHeaders.toMap()
                    ).apply { ip = descriptor.senderAddress }
                storage.bindScreencastData(data)
                val file = storage.getRootFile() ?: fail(PlaybackPreparationFailure.FileMissing)
                FileResolution(owner.file(file), descriptor, descriptor.relatedVideos.map { descriptor.copy(playUniqueKey = it.uniqueKey) })
            }
        }

    private suspend fun resolveSeries(
        descriptor: SeriesPlaybackDescriptor,
        owner: ResolutionOwnership,
        nativePreload: Boolean
    ): FileResolution? {
        val options = seriesVersions(descriptor)
        val selected = descriptor.selectedFile
        val file =
            if (selected != null) {
                selected.takeIf { it in options } ?: fail(PlaybackPreparationFailure.FileMissing)
            } else {
                if (options.isEmpty()) fail(PlaybackPreparationFailure.FileMissing)
                val earlier = descriptor.entries.take(descriptor.selectedEpisode)
                options
                    .asSequence()
                    .filter { it.libraryId == descriptor.preferredLibraryId }
                    .filterNot { candidate -> earlier.any { candidate in it.files } }
                    .maxByOrNull { matchVersion(descriptor.preferredVersion, it.version) }
                    ?: fail(PlaybackPreparationFailure.VersionSelectionRequired(descriptor, options))
            }
        val resolved =
            resolveLibrary(StoredLibraryFileDescriptor(file.libraryId, file.mediaType, file.file), owner, nativePreload)
                ?: return null
        // File/catalog replacement during transport preparation must not commit a stale queue choice.
        if (!validSeriesFile(file)) fail(PlaybackPreparationFailure.FileMissing)
        val normalized = descriptor.copy(preferredLibraryId = file.libraryId, selectedFile = file)
        return FileResolution(resolved.file, normalized, normalized.queue(), resolved.metadataFile, options.size)
    }

    suspend fun seriesVersions(descriptor: SeriesPlaybackDescriptor): List<SeriesQueueFile> =
        withContext(ioDispatcher) {
            descriptor.entries[descriptor.selectedEpisode]
                .files
                .filter { validSeriesFile(it) }
                .sortedWith(versionOrder)
        }

    private fun matchVersion(
        preferred: SeriesVersionSpec?,
        candidate: SeriesVersionSpec?
    ): Int {
        if (preferred == null || candidate == null || candidate.resolution != preferred.resolution) return 0
        if (preferred.codec == null || candidate.codec != preferred.codec) return 1
        return if (preferred.container != null && candidate.container == preferred.container) 3 else 2
    }

    private suspend fun validSeriesFile(file: SeriesQueueFile): Boolean {
        if (file.mediaType == MediaType.REMOTE_STORAGE) return false
        val asset = loadAsset(file.assetId) ?: return false
        val library = loadLibrary(file.libraryId) ?: return false
        return asset.available &&
            asset.libraryId == file.libraryId &&
            asset.revision == file.assetRevision &&
            asset.contentGeneration == file.contentGeneration &&
            asset.uniqueKey == file.file.uniqueKey &&
            asset.storagePath == file.file.storagePath &&
            asset.protocolReference == file.file.protocolReference &&
            library.id == file.libraryId &&
            library.mediaType == file.mediaType &&
            catalogSource(file.libraryId)?.contentGeneration == file.contentGeneration
    }

    private suspend fun resolveLibrary(
        descriptor: StoredLibraryFileDescriptor,
        owner: ResolutionOwnership,
        nativePreload: Boolean = false
    ): FileResolution? {
        if (descriptor.mediaType == MediaType.REMOTE_STORAGE) fail(PlaybackPreparationFailure.UnsupportedSource)
        val metadataSource = catalogVersion(descriptor.libraryId)
        val library = loadLibrary(descriptor.libraryId)?.copy() ?: fail(PlaybackPreparationFailure.LibraryMissing)
        if (library.id != descriptor.libraryId || library.mediaType != descriptor.mediaType) {
            fail(PlaybackPreparationFailure.FileMissing)
        }
        val history = findHistory(descriptor.file.uniqueKey, library.id)
        if (nativePreload && (history?.videoPosition ?: 0) > 0) return null
        val storage = owner.storage(library)
        val context = descriptor.queueContext
        val directory =
            context?.directory?.let { reference ->
                storage.pathFile(reference.storagePath, true)?.let(owner::file)?.takeIf { it.uniqueKey() == reference.uniqueKey }
            }
        val listed = directory?.let { storage.openDirectory(it, false).also(owner::files) }
        val listedFile = listed?.firstOrNull { it.uniqueKey() == descriptor.file.uniqueKey }
        val file =
            listedFile ?: storage.pathFile(descriptor.file.storagePath, false)?.let(owner::file)
                ?: fail(PlaybackPreparationFailure.FileMissing)
        requireIdentity(file, descriptor.file)
        file.playHistory = history?.copy()
        val references =
            if (context != null && listed != null) {
                PlaybackReferenceFactory
                    .orderedVideos(listed, context.sort, context.hideHiddenFiles, context.sortAscending)
                    .map(PlaybackReferenceFactory::reference)
            } else {
                context?.fallbackItems.orEmpty()
            }
        val selected = PlaybackReferenceFactory.reference(file)
        val queue =
            references
                .toMutableList()
                .apply {
                    if (none { it.uniqueKey == selected.uniqueKey }) add(selected)
                }.map {
                    descriptor.copy(
                        file = it,
                        queueContext =
                            context
                                ?.takeIf {
                                    directory != null && listedFile != null
                                }?.copy(selectedUniqueKey = it.uniqueKey, fallbackItems = emptyList())
                    )
                }
        return FileResolution(
            file,
            descriptor.copy(file = selected),
            queue,
            metadataInput(
                file,
                metadataSource,
                directory
                    ?.takeIf {
                        listedFile !=
                            null
                    }?.storagePath()
            )
        )
    }

    private suspend fun resolveHistory(
        descriptor: PlayHistoryDescriptor,
        owner: ResolutionOwnership
    ): FileResolution {
        val history = loadHistory(descriptor.historyId)?.copy() ?: fail(PlaybackPreparationFailure.FileMissing)
        if (history.mediaType == MediaType.REMOTE_STORAGE) fail(PlaybackPreparationFailure.UnsupportedSource)
        if (history.uniqueKey != descriptor.expectedUniqueKey ||
            (descriptor.expectedLibraryId != null && history.storageId != descriptor.expectedLibraryId)
        ) {
            fail(PlaybackPreparationFailure.FileMissing)
        }
        val libraryId =
            history.storageId ?: when (history.mediaType) {
                MediaType.LOCAL_STORAGE -> MediaLibraryEntity.LOCAL.id
                else -> fail(PlaybackPreparationFailure.LibraryMissing)
            }
        val metadataSource = catalogVersion(libraryId)
        val library = loadLibrary(libraryId)?.copy() ?: fail(PlaybackPreparationFailure.LibraryMissing)
        if (library.id != libraryId || library.mediaType != history.mediaType) fail(PlaybackPreparationFailure.FileMissing)
        val storage = owner.storage(library)
        val recoveredHistory = history.copy(storageId = libraryId, storagePath = history.storagePath ?: legacyPath(history))
        val file = storage.historyFile(recoveredHistory)?.let(owner::file) ?: fail(PlaybackPreparationFailure.FileMissing)
        if (history.uniqueKey.isNotBlank()) {
            requireIdentity(
                file,
                PlaybackFileReference(
                    history.uniqueKey,
                    history.storagePath.orEmpty()
                )
            )
        }
        restoreHistory(file, history, libraryId)
        val normalized = descriptor.copy(expectedUniqueKey = file.uniqueKey(), expectedLibraryId = libraryId)
        return FileResolution(file, normalized, listOf(normalized), metadataInput(file, metadataSource, null))
    }

    private suspend fun catalogVersion(id: Int): CatalogSourceState? =
        try {
            catalogSource(id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }

    private suspend fun metadataInput(
        file: StorageFile,
        source: CatalogSourceState?,
        parent: String?
    ): PlaybackMetadataFile? {
        if (source == null || catalogVersion(source.libraryId) != source) return null
        val actualParent =
            parent ?: if (file.storage.library.mediaType == MediaType.EXTERNAL_STORAGE) {
                null
            } else {
                CatalogSourceReader.parentPath(file).takeIf { it.isNotBlank() }
            }
        return PlaybackMetadataFile(source, file.storage.library.mediaType, PlaybackReferenceFactory.reference(file), actualParent)
    }

    private suspend fun restoreHistory(
        file: StorageFile,
        history: PlayHistoryEntity,
        libraryId: Int
    ) {
        val restored = history.copy(uniqueKey = file.uniqueKey(), storagePath = file.storagePath(), storageId = libraryId)
        file.playHistory = restored
        if (history.uniqueKey != restored.uniqueKey || history.storagePath != restored.storagePath || history.storageId != libraryId) {
            backfillHistory(restored)
        }
    }

    private fun requireIdentity(
        file: StorageFile,
        reference: PlaybackFileReference
    ) {
        requireIdentity(file, reference.uniqueKey)
    }

    private fun requireIdentity(
        file: StorageFile,
        expected: String
    ) {
        if (file.uniqueKey() != expected) fail(PlaybackPreparationFailure.FileMissing)
    }

    private inner class ResolutionOwnership {
        private val closed = AtomicBoolean(false)
        private var storage: Storage? = null
        private val files = Collections.newSetFromMap(java.util.IdentityHashMap<StorageFile, Boolean>())

        fun storage(library: MediaLibraryEntity): Storage {
            val credentials =
                try {
                    resolveCredentials(library)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    fail(PlaybackPreparationFailure.CredentialUnavailable)
                }
            return (createStorage(credentials) ?: fail(PlaybackPreparationFailure.UnsupportedSource)).also {
                storage = it
                (it as? AbstractStorage)?.throwPlaybackErrors = true
            }
        }

        fun file(file: StorageFile): StorageFile = file.also { files.add(it) }

        fun files(values: List<StorageFile>) {
            files.addAll(values)
        }

        fun close() {
            if (closed.compareAndSet(false, true)) {
                releaseTransportResources(
                    "resolution",
                    files.map { file -> { file.close() } } +
                        listOf({
                            storage?.close()
                            Unit
                        })
                )
            }
        }
    }

    private class FileResolution(
        val file: StorageFile,
        val descriptor: PlaybackDescriptor,
        val queue: List<PlaybackDescriptor>,
        val metadataFile: PlaybackMetadataFile? = null,
        val playableVersionCount: Int = 1
    )

    private class ResolutionFailure(
        val failure: PlaybackPreparationFailure
    ) : Exception()

    private companion object {
        val versionOrder =
            FileNameComparator<SeriesQueueFile>(
                { it.file.displayTitle ?: it.file.storagePath.substringAfterLast('/') },
                { false }
            ).thenBy { it.file.storagePath }.thenBy { it.file.uniqueKey }.thenBy { it.assetId }

        val isolatedMediaTypes = setOf(MediaType.SMB_SERVER, MediaType.FTP_SERVER)
        val credentialMediaTypes =
            isolatedMediaTypes +
                setOf(
                    MediaType.WEBDAV_SERVER,
                    MediaType.SCREEN_CAST,
                    MediaType.ALSIT_STORAGE
                )

        fun fail(failure: PlaybackPreparationFailure): Nothing = throw ResolutionFailure(failure)

        fun legacyPath(history: PlayHistoryEntity): String =
            when (history.mediaType) {
                MediaType.EXTERNAL_STORAGE -> history.url
                else -> Uri.parse(history.url).path ?: history.url
            }

        fun throwWrappedCancellation(failure: Throwable) {
            var current: Throwable? = failure
            val seen = Collections.newSetFromMap(java.util.IdentityHashMap<Throwable, Boolean>())
            while (current != null && seen.add(current)) {
                if (current is CancellationException) throw current
                current = current.cause
            }
        }

        fun classify(failure: Exception): PlaybackPreparationFailure =
            when (failure) {
                is ResolutionFailure -> failure.failure
                is TransportAcquisitionException ->
                    when (failure.reason) {
                        TransportAcquisitionFailure.UpstreamUnavailable -> PlaybackPreparationFailure.FileMissing
                        TransportAcquisitionFailure.UnsupportedTransport -> PlaybackPreparationFailure.UnsupportedSource
                        TransportAcquisitionFailure.Superseded -> PlaybackPreparationFailure.RequestSuperseded
                        TransportAcquisitionFailure.ProtocolConnectionFailed -> PlaybackPreparationFailure.NetworkUnavailable
                        else -> PlaybackPreparationFailure.Unknown(failure.reason.name)
                    }
                is CredentialUnavailableException -> PlaybackPreparationFailure.CredentialUnavailable
                is javax.security.auth.login.LoginException -> PlaybackPreparationFailure.AuthenticationRequired
                is com.hierynomus.mssmb2.SMBApiException ->
                    when (failure.statusCode) {
                        0xC000006DL, 0xC000006AL, 0xC0000064L -> PlaybackPreparationFailure.AuthenticationRequired
                        0xC0000022L -> PlaybackPreparationFailure.PermissionDenied
                        0xC0000034L, 0xC000003AL -> PlaybackPreparationFailure.FileMissing
                        else -> PlaybackPreparationFailure.NetworkUnavailable
                    }
                is com.xyoye.sardine.impl.SardineException ->
                    when (failure.statusCode) {
                        401 -> PlaybackPreparationFailure.AuthenticationRequired
                        403 -> PlaybackPreparationFailure.PermissionDenied
                        404 -> PlaybackPreparationFailure.FileMissing
                        else -> PlaybackPreparationFailure.NetworkUnavailable
                    }
                is SecurityException -> PlaybackPreparationFailure.PermissionDenied
                is FileNotFoundException -> PlaybackPreparationFailure.FileMissing
                is NetworkException ->
                    when (failure.code) {
                        401, -101 -> PlaybackPreparationFailure.AuthenticationRequired
                        403 -> PlaybackPreparationFailure.PermissionDenied
                        404 -> PlaybackPreparationFailure.FileMissing
                        else -> PlaybackPreparationFailure.NetworkUnavailable
                    }
                is IOException -> PlaybackPreparationFailure.NetworkUnavailable
                else -> PlaybackPreparationFailure.Unknown(failure.javaClass.simpleName)
            }
    }
}
