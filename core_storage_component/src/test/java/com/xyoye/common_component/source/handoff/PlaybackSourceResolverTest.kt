package com.xyoye.common_component.source.handoff

import com.tencent.mmkv.MMKV
import com.xyoye.common_component.network.request.NetworkException
import com.xyoye.common_component.playback.handoff.PlayHistoryDescriptor
import com.xyoye.common_component.playback.handoff.PlaybackDescriptor
import com.xyoye.common_component.playback.handoff.PlaybackFileReference
import com.xyoye.common_component.playback.handoff.PlaybackPreparationFailure
import com.xyoye.common_component.playback.handoff.SeriesPlaybackDescriptor
import com.xyoye.common_component.playback.handoff.SeriesQueueEntry
import com.xyoye.common_component.playback.handoff.SeriesQueueFile
import com.xyoye.common_component.playback.handoff.SeriesVersionSpec
import com.xyoye.common_component.playback.handoff.StoredLibraryFileDescriptor
import com.xyoye.common_component.source.factory.StorageVideoSourceFactory
import com.xyoye.common_component.source.media.StorageVideoSource
import com.xyoye.common_component.storage.Storage
import com.xyoye.common_component.storage.credential.CredentialUnavailableException
import com.xyoye.common_component.storage.file.StorageFile
import com.xyoye.common_component.storage.file.helper.SmbPlayServer
import com.xyoye.common_component.storage.file.impl.SmbStorageFile
import com.xyoye.common_component.storage.impl.ScreencastStorage
import com.xyoye.common_component.storage.impl.SmbConnection
import com.xyoye.common_component.storage.impl.SmbFileInfo
import com.xyoye.common_component.storage.impl.SmbStorage
import com.xyoye.common_component.storage.impl.WebDavStorage
import com.xyoye.common_component.storage.transport.PlaybackTransportFactory
import com.xyoye.data_component.bean.PlaybackProfile
import com.xyoye.data_component.bean.PlaybackProfileSource
import com.xyoye.data_component.data.screeencast.ScreencastData
import com.xyoye.data_component.data.screeencast.ScreencastVideoData
import com.xyoye.data_component.entity.MediaAsset
import com.xyoye.data_component.entity.MediaLibraryEntity
import com.xyoye.data_component.entity.PlayHistoryEntity
import com.xyoye.data_component.enums.MediaType
import com.xyoye.data_component.enums.PlayerType
import com.xyoye.data_component.enums.StorageSort
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, shadows = [PlaybackSourceResolverTest.DefaultPreferences::class])
class PlaybackSourceResolverTest {
    @get:Rule val temporary = TemporaryFolder()
    private val profile = PlaybackProfile(PlayerType.TYPE_EXO_PLAYER, PlaybackProfileSource.GLOBAL)
    private var library = MediaLibraryEntity(id = 19, displayName = "SMB", url = "fixture", mediaType = MediaType.SMB_SERVER)
    private var history: PlayHistoryEntity? = null
    private val backfills = mutableListOf<PlayHistoryEntity>()
    private val connections = mutableListOf<Connection>()
    private val sources = mutableListOf<StorageVideoSource>()
    private var load: suspend (Int) -> MediaLibraryEntity? = { library }
    private var create: (MediaLibraryEntity) -> Storage? = { smb(it) }
    private var extras: suspend (StorageFile) -> StorageVideoSourceFactory.SourceExtras = {
        StorageVideoSourceFactory.SourceExtras(httpHeaders = it.storage.getNetworkHeaders(it))
    }
    private var afterAssembly: (StorageVideoSource) -> Unit = {}
    private var smbFailure: Exception? = null
    private var catalogSource: suspend (Int) -> com.xyoye.data_component.entity.CatalogSourceState? = { null }
    private val assets = mutableMapOf<Long, MediaAsset>()
    private val transportFactory = PlaybackTransportFactory({ create(it) }, ioDispatcher = Dispatchers.Unconfined)
    private val resolver get() =
        PlaybackSourceResolver(
            { load(it) },
            { history?.takeIf { row -> row.id == it } },
            { key, id -> history?.takeIf { it.uniqueKey == key && it.storageId == id } },
            {
                backfills.add(it)
                history = it
            },
            { create(it) },
            { it },
            { file, _, cleanup ->
                StorageVideoSourceFactory
                    .createOwned(
                        file,
                        profile,
                        listOf(file),
                        acquire = { selected, selectedProfile -> transportFactory.acquire(selected.storage, selected, selectedProfile) },
                        prepareExtras = { extras(it) },
                        releaseResolution = cleanup
                    )?.also {
                        sources.add(it)
                        afterAssembly(it)
                    }
            },
            Dispatchers.Unconfined,
            catalogSource = { catalogSource(it) },
            loadAsset = { assets[it] }
        )

    @After fun cleanup() {
        sources.forEach { it.releasePlaybackResources() }
        DefaultPreferences.playerType = PlayerType.TYPE_EXO_PLAYER.value
    }

    @Test fun newPlaybackProfilesReadTheGlobalKernelAndNormalizeRetiredValues() {
        val expectedTypes =
            mapOf(
                2 to PlayerType.TYPE_EXO_PLAYER,
                4 to PlayerType.TYPE_MPV_PLAYER,
                3 to PlayerType.TYPE_EXO_PLAYER,
                -1 to PlayerType.TYPE_EXO_PLAYER
            )
        for ((value, expected) in expectedTypes) {
            DefaultPreferences.playerType = value
            val resolved = StorageVideoSourceFactory.resolvePlaybackProfile()
            assertEquals(expected, resolved.playerType)
            assertEquals(PlaybackProfileSource.GLOBAL, resolved.source)
        }
        DefaultPreferences.playerType = 4
        val prepared = StorageVideoSourceFactory.resolvePlaybackProfile()
        DefaultPreferences.playerType = 2
        assertEquals(PlayerType.TYPE_MPV_PLAYER, prepared.playerType)
        assertEquals(PlayerType.TYPE_EXO_PLAYER, StorageVideoSourceFactory.resolvePlaybackProfile().playerType)
    }

    @Test fun playbackCapturesCatalogVersionAndDropsMetadataWhenConfigurationChangesDuringResolution() =
        runBlocking {
            val source =
                com.xyoye.data_component.entity
                    .CatalogSourceState(library.id, 3, 7)
            catalogSource = { source }
            val resolved = success(smbDescriptor())
            assertEquals(source, resolved.metadataFile?.source)
            assertEquals("videos", resolved.metadataFile?.parentPath)
            var reads = 0
            catalogSource = { if (reads++ == 0) source else source.copy(revision = 8) }
            val changed = success(smbDescriptor())
            assertNull(changed.metadataFile)
            assertEquals("episode1.mkv", read(changed.source.getVideoUrl()))
        }

    @Test fun retiredPcDescriptorsAndHistoryCannotOpenAnyConnection() =
        runBlocking {
            library = library.copy(mediaType = MediaType.REMOTE_STORAGE)
            create = { error("Retired source must not create a connection") }
            val descriptor = StoredLibraryFileDescriptor(library.id, library.mediaType, PlaybackFileReference("legacy", "/old.mkv"))
            assertEquals(PlaybackPreparationFailure.UnsupportedSource, failure(descriptor))
            history =
                PlayHistoryEntity(
                    id = 5,
                    videoName = "old",
                    url = "http://old.test/video",
                    mediaType = library.mediaType,
                    uniqueKey = "legacy",
                    storageId = library.id,
                    videoPosition = 5432
                )
            assertEquals(PlaybackPreparationFailure.UnsupportedSource, failure(PlayHistoryDescriptor(5, "legacy", library.id)))
            assertEquals(5432L, history!!.videoPosition)
            assertTrue(backfills.isEmpty())
        }

    @Test fun capturesBoundedQueueWithSelectedItemAndFrozenSort() {
        val browser = smb(library)
        browser.directory = SmbStorageFile(browser, "videos", "", isDirectory = true)
        browser.directoryFiles = (1..250).map { SmbStorageFile(browser, "videos", "episode$it.mkv", it.toLong(), false) }
        val selected = browser.directoryFiles[230]
        val descriptor = PlaybackReferenceFactory.fromFile(selected, StorageSort.SIZE, true, false) as StoredLibraryFileDescriptor
        browser.directoryFiles = emptyList()
        browser.directory = null
        assertEquals(200, descriptor.queueContext!!.fallbackItems.size)
        assertTrue(descriptor.queueContext!!.fallbackItems.any { it.uniqueKey == selected.uniqueKey() })
        assertFalse(descriptor.queueContext!!.sortAscending)
        assertTrue(descriptor.queueContext!!.hideHiddenFiles)
        assertEquals("videos/", descriptor.queueContext!!.directory!!.storagePath)
        assertTrue(
            descriptor.queueContext!!
                .fallbackItems
                .first()
                .storagePath
                .endsWith("episode250.mkv")
        )
        browser.close()
    }

    @Test fun actualSmbResolverReopensStableQueueAfterPreviousLeaseCloses() =
        runBlocking {
            val browser = smb(library)
            browser.directory = browser.pathFile("videos/", true)
            browser.directoryFiles = browser.openDirectory(browser.directory!!, false)
            val descriptor = PlaybackReferenceFactory.fromFile(browser.directoryFiles.first(), StorageSort.NAME, true, false)
            val first = success(descriptor)
            browser.directoryFiles = emptyList()
            browser.close()
            assertEquals("episode1.mkv", read(first.source.getVideoUrl()))
            assertEquals(2, first.queue.size)
            val nextDescriptor = first.queue.first()
            first.source.releasePlaybackResources()
            val next = success(nextDescriptor)
            assertEquals("episode2.mkv", read(next.source.getVideoUrl()))
            assertEquals(listOf(1, 1, 1, 1, 0), connections.map { it.closes })
            next.source.releasePlaybackResources()
            assertTrue(connections.all { it.closes == 1 })
        }

    @Test fun failedCandidateAssemblyKeepsExistingProductionSmbLeaseAlive() =
        runBlocking {
            val descriptor = smbDescriptor()
            val active = success(descriptor)
            extras = { throw IOException("secret upstream address") }
            assertEquals(PlaybackPreparationFailure.NetworkUnavailable, failure(descriptor))
            assertEquals("episode1.mkv", read(active.source.getVideoUrl()))
            assertEquals(listOf(1, 0, 1, 1), connections.map { it.closes })
        }

    @Test fun cancellationDuringExtrasClosesCandidateButNotActiveLease() =
        runBlocking {
            val descriptor = smbDescriptor()
            val active = success(descriptor)
            val started = CompletableDeferred<Unit>()
            extras = {
                started.complete(Unit)
                awaitCancellation()
            }
            val job =
                launch {
                    resolver.resolve(descriptor)
                    fail("Cancelled preparation delivered")
                }
            started.await()
            job.cancelAndJoin()
            assertEquals("episode1.mkv", read(active.source.getVideoUrl()))
            assertEquals(listOf(1, 0, 1, 1), connections.map { it.closes })
        }

    @Test fun cancellationAtSourceDeliveryRetiresSourceAndQueryExactlyOnce() =
        runBlocking {
            lateinit var job: Job
            afterAssembly = { job.cancel() }
            job =
                launch(start = CoroutineStart.LAZY) {
                    resolver.resolve(smbDescriptor())
                    fail("Cancelled source delivered")
                }
            job.start()
            job.join()
            assertEquals(1, sources.size)
            assertEquals(listOf(1, 1), connections.map { it.closes })
            sources.single().releasePlaybackResources()
            assertEquals(listOf(1, 1), connections.map { it.closes })
        }

    @Test fun castCapturesSenderHeadersRelatedItemsAndRemoteProgress() =
        runBlocking {
            create = { ScreencastStorage(it, { _, _ -> null }, {}) }
            val videos = mutableListOf(ScreencastVideoData("first", "one", position = 1234), ScreencastVideoData("second", "two"))
            val headers = mutableMapOf("X-Token" to "cast-secret")
            val input = ScreencastData(1234, videos, "one", headers).apply { ip = "192.0.2.11" }
            val descriptor = PlaybackReferenceFactory.fromScreencast(input)
            input.ip = "192.0.2.12"
            videos.clear()
            headers.clear()
            val result = success(descriptor)
            assertTrue(result.source.getVideoUrl().contains("192.0.2.11:1234"))
            assertEquals("cast-secret", result.source.getHttpHeader()!!["X-Token"])
            assertEquals(1234L, result.source.getCurrentPosition())
            assertEquals(2, result.queue.size)
            assertEquals("two", success(result.queue[1]).identity.uniqueKey)
        }

    @Test fun historyBackfillsLegacyIdentityAndPathWithoutLosingProgress() =
        runBlocking {
            history =
                PlayHistoryEntity(
                    id = 4,
                    videoName = "legacy",
                    url = "smb://fixture/videos/episode1.mkv",
                    mediaType = library.mediaType,
                    storageId = library.id,
                    videoPosition = 5432,
                    danmuPath = "saved.xml",
                    subtitlePath = "saved.ass"
                )
            val result = success(PlayHistoryDescriptor(4, ""))
            assertEquals(5432L, result.source.getCurrentPosition())
            assertEquals(result.identity.uniqueKey, backfills.single().uniqueKey)
            assertEquals("videos/episode1.mkv", backfills.single().storagePath)
            assertEquals("saved.xml", backfills.single().danmuPath)
            assertEquals("saved.ass", backfills.single().subtitlePath)
            assertEquals(library.id, backfills.single().storageId)
            assertEquals(PlaybackPreparationFailure.FileMissing, failure(PlayHistoryDescriptor(4, "replaced-row")))
            assertEquals(PlaybackPreparationFailure.FileMissing, failure(PlayHistoryDescriptor(5, "")))
        }

    @Test fun missingLibraryChangedIdentityAndTypedFailuresNeverAllocatePlayback() =
        runBlocking {
            val descriptor = smbDescriptor()
            load = { null }
            assertEquals(PlaybackPreparationFailure.LibraryMissing, failure(descriptor))
            load = { library }
            assertEquals(
                PlaybackPreparationFailure.FileMissing,
                failure(descriptor.copy(file = descriptor.file.copy(uniqueKey = "changed")))
            )
            val cases =
                listOf(
                    CredentialUnavailableException() to PlaybackPreparationFailure.CredentialUnavailable,
                    SecurityException("private path") to PlaybackPreparationFailure.PermissionDenied,
                    NetworkException(401, "private token", null) to PlaybackPreparationFailure.AuthenticationRequired,
                    IOException("private address") to PlaybackPreparationFailure.NetworkUnavailable
                )
            for ((exception, expected) in cases) {
                load = { throw exception }
                assertEquals(expected, failure(descriptor))
            }
            assertTrue(sources.isEmpty())
            assertTrue(connections.all { it.closes == 1 })
        }

    @Test fun wrappedCancellationIsPropagatedInsteadOfReportedAsNetworkFailure() =
        runBlocking {
            load = { throw NetworkException(2000, "cancelled", CancellationException()) }
            try {
                resolver.resolve(smbDescriptor())
                fail("Cancellation was swallowed")
            } catch (_: CancellationException) {
            }
        }

    @Test fun protocolFailureInFreshSmbLookupIsNotReportedAsMissingFile() =
        runBlocking {
            smbFailure = IOException("private endpoint")
            assertEquals(PlaybackPreparationFailure.NetworkUnavailable, failure(smbDescriptor()))
            assertEquals(listOf(1), connections.map { it.closes })
            assertTrue(sources.isEmpty())
        }

    @Test fun actualWebDavLookupReportsAuthenticationAndMissingFileSeparately() =
        runBlocking {
            var status = NanoHTTPD.Response.Status.UNAUTHORIZED
            val server =
                object : NanoHTTPD("127.0.0.1", 0) {
                    override fun serve(session: IHTTPSession): Response {
                        session.parseBody(mutableMapOf())
                        return newFixedLengthResponse(status, "text/plain", "fixture")
                    }
                }
            server.start()
            try {
                library =
                    MediaLibraryEntity(
                        id = 25,
                        displayName = "DAV",
                        url = "http://127.0.0.1:${server.listeningPort}",
                        mediaType = MediaType.WEBDAV_SERVER
                    )
                create = { WebDavStorage(it) }
                val descriptor = StoredLibraryFileDescriptor(library.id, library.mediaType, PlaybackFileReference("key", "/video.mkv"))
                assertEquals(PlaybackPreparationFailure.AuthenticationRequired, failure(descriptor))
                status = NanoHTTPD.Response.Status.NOT_FOUND
                assertEquals(PlaybackPreparationFailure.FileMissing, failure(descriptor))
                assertTrue(sources.isEmpty())
            } finally {
                server.stop()
            }
        }

    @Test fun missingDirectoryUsesCapturedFallbackOrderAndIgnoresBrowserChanges() =
        runBlocking {
            val browser = smb(library)
            browser.directoryFiles =
                listOf(
                    SmbStorageFile(browser, "videos", "episode1.mkv", 1, false),
                    SmbStorageFile(browser, "videos", "episode2.mkv", 2, false)
                )
            val descriptor = PlaybackReferenceFactory.fromFile(browser.directoryFiles[0], StorageSort.SIZE, true, false)
            browser.directoryFiles = emptyList()
            browser.close()
            val result = success(descriptor)
            assertEquals(
                listOf("videos/episode2.mkv", "videos/episode1.mkv"),
                result.queue.map {
                    (it as StoredLibraryFileDescriptor).file.storagePath
                }
            )
        }

    @Test fun seriesPrefersTheCurrentSourceAndRestoresProgressFromTheActualFileOnly() =
        runBlocking {
            val current = seriesFile(1, "episode1.mkv")
            val alternate = seriesFile(2, "episode1.mkv", library.id + 1)
            val next = seriesFile(3, "episode2.mkv")
            val descriptor =
                SeriesPlaybackDescriptor(
                    77,
                    listOf(
                        SeriesQueueEntry(1, 1, "S1E1", listOf(current, alternate)),
                        SeriesQueueEntry(2, 1, "S2E1", listOf(next))
                    ),
                    0,
                    library.id
                )
            history =
                PlayHistoryEntity(
                    id = 1,
                    videoName = "first",
                    url = "private",
                    mediaType = library.mediaType,
                    uniqueKey = current.file.uniqueKey,
                    storageId = current.libraryId,
                    videoPosition = 8123
                )
            val resolved = success(descriptor)
            assertEquals(current, (resolved.descriptor as SeriesPlaybackDescriptor).selectedFile)
            assertEquals("S1E1", resolved.identity.displayTitle)
            assertEquals(8123, resolved.source.getCurrentPosition())
            assertEquals(2, resolved.queue.size)
            assertEquals(2, connections.size)
            val second = success(resolved.queue[1])
            assertEquals(next, (second.descriptor as SeriesPlaybackDescriptor).selectedFile)
            assertEquals(0, second.source.getCurrentPosition())
            assertEquals("S2E1", second.identity.displayTitle)
        }

    @Test fun nativePreloadSkipsTheChosenFilesResumeBeforeAnySmbLookup() =
        runBlocking {
            val other = seriesFile(1, "episode1.mkv")
            val selected = seriesFile(2, "episode2.mkv").copy(version = SeriesVersionSpec("1080p"))
            val descriptor =
                SeriesPlaybackDescriptor(
                    77,
                    listOf(SeriesQueueEntry(1, 2, "E2", listOf(other, selected))),
                    0,
                    library.id,
                    preferredVersion = selected.version
                )
            history =
                PlayHistoryEntity(
                    videoName = "second",
                    url = "private",
                    mediaType = library.mediaType,
                    uniqueKey = selected.file.uniqueKey,
                    storageId = selected.libraryId,
                    videoPosition = 2800
                )
            assertNull(resolver.resolveNativeSeries(descriptor))
            assertTrue(connections.isEmpty())
            assertTrue(sources.isEmpty())
            val controlled = success(descriptor)
            assertEquals(2800L, controlled.source.getCurrentPosition())
            assertEquals(2, controlled.playableVersionCount)
            assertEquals(2, connections.size)

            assets[selected.assetId] = assets.getValue(selected.assetId).copy(available = false)
            val preload = (resolver.resolveNativeSeries(descriptor) as PlaybackResolutionResult.Success).playback
            assertEquals(other, (preload.descriptor as SeriesPlaybackDescriptor).selectedFile)
            assertEquals(1, preload.playableVersionCount)
        }

    @Test fun absentPreferredSourceRequiresAChoiceBeforeOpeningAnyConnection() =
        runBlocking {
            val one = seriesFile(1, "episode1.mkv", library.id + 1)
            val entry = SeriesQueueEntry(1, 1, "Episode", listOf(one))
            val descriptor = SeriesPlaybackDescriptor(77, listOf(entry), 0, library.id)
            val result = failure(descriptor) as PlaybackPreparationFailure.VersionSelectionRequired
            assertEquals(listOf(one), result.options)
            assertTrue(connections.isEmpty())
            assertTrue(sources.isEmpty())
        }

    @Test fun sameLibraryVersionsPlayTheFirstNaturalFilenameWithoutAsking() =
        runBlocking {
            val ten = seriesFile(1, "episode10.mkv")
            val two = seriesFile(2, "episode2.mkv")
            val descriptor =
                SeriesPlaybackDescriptor(77, listOf(SeriesQueueEntry(1, 1, "Episode", listOf(ten, two))), 0, library.id)
            assertEquals(two, (success(descriptor).descriptor as SeriesPlaybackDescriptor).selectedFile)
            assertEquals(1, sources.size)
        }

    @Test fun consecutiveEpisodesMatchKnownSpecsAndFallbackDoesNotChangeThePreference() =
        runBlocking {
            val preferred = SeriesVersionSpec("1080p", "h265", "mkv")
            val exact = seriesFile(5, "b.mkv").copy(version = preferred)
            val otherContainer = seriesFile(3, "a.mp4").copy(version = preferred.copy(container = "mp4"))
            val otherCodec = seriesFile(2, "a.mkv").copy(version = preferred.copy(codec = "h264"))
            val fallback = seriesFile(8, "episode2.mkv").copy(version = SeriesVersionSpec("2160p"))
            val descriptor =
                SeriesPlaybackDescriptor(
                    77,
                    listOf(
                        SeriesQueueEntry(1, 1, "E1", listOf(otherCodec, otherContainer, exact)),
                        SeriesQueueEntry(1, 2, "E2", listOf(fallback))
                    ),
                    0,
                    library.id,
                    preferredVersion = preferred
                )
            val first = success(descriptor)
            assertEquals(exact, (first.descriptor as SeriesPlaybackDescriptor).selectedFile)
            val second = success(first.queue[1]).descriptor as SeriesPlaybackDescriptor
            assertEquals(fallback, second.selectedFile)
            assertEquals(preferred, second.preferredVersion)

            assets[exact.assetId] = assets.getValue(exact.assetId).copy(available = false)
            val back = success(second.queue().first()).descriptor as SeriesPlaybackDescriptor
            assertEquals(otherContainer, back.selectedFile)
        }

    @Test fun overlappingCombinedVersionNeedsConfirmationOnlyWhenItIsTheOnlyChoice() =
        runBlocking {
            val combined = seriesFile(1, "episode1-2.mkv")
            val separate = seriesFile(2, "episode2.mkv")
            val entries = listOf(SeriesQueueEntry(1, 1, "E1", listOf(combined)), SeriesQueueEntry(1, 2, "E2", listOf(combined, separate)))
            val next = SeriesPlaybackDescriptor(77, entries, 1, library.id)
            assertEquals(separate, (success(next).descriptor as SeriesPlaybackDescriptor).selectedFile)
            val onlyCombined = next.copy(entries = listOf(entries.first(), entries.last().copy(files = listOf(combined))))
            assertEquals(listOf(combined), (failure(onlyCombined) as PlaybackPreparationFailure.VersionSelectionRequired).options)
        }

    @Test fun explicitStaleFilesAreNeverSilentlyReplacedAndChoicesExcludeStaleAlternatives() =
        runBlocking {
            val one = seriesFile(1, "episode1.mkv")
            val two = seriesFile(2, "episode2.mkv", library.id + 1)
            val descriptor = SeriesPlaybackDescriptor(77, listOf(SeriesQueueEntry(1, 1, "Episode", listOf(one, two))), 0, library.id, one)
            assets[one.assetId] = assets.getValue(one.assetId).copy(revision = 2)
            assertEquals(PlaybackPreparationFailure.FileMissing, failure(descriptor))
            val prompt = failure(descriptor.copy(selectedFile = null)) as PlaybackPreparationFailure.VersionSelectionRequired
            assertEquals(listOf(two), prompt.options)
            catalogSource = {
                com.xyoye.data_component.entity
                    .CatalogSourceState(it, 2)
            }
            assertEquals(PlaybackPreparationFailure.FileMissing, failure(descriptor.copy(selectedFile = null)))
            assertTrue(connections.isEmpty())
        }

    @Test fun fileReplacementDuringPreparationReleasesTheLookupAndKeepsTheOldPlaybackUntouched() =
        runBlocking {
            val one = seriesFile(1, "episode1.mkv")
            val descriptor = SeriesPlaybackDescriptor(77, listOf(SeriesQueueEntry(1, 1, "Episode", listOf(one))), 0, library.id, one)
            create = { smb(it).also { assets[one.assetId] = assets.getValue(one.assetId).copy(available = false) } }
            assertEquals(PlaybackPreparationFailure.FileMissing, failure(descriptor))
            assertTrue(sources.isEmpty())
            assertEquals(listOf(1), connections.map { it.closes })
        }

    @Test fun catalogReplacementDuringTransportAcquisitionClosesThePreparedSource() =
        runBlocking {
            val one = seriesFile(1, "episode1.mkv")
            val descriptor = SeriesPlaybackDescriptor(77, listOf(SeriesQueueEntry(1, 1, "Episode", listOf(one))), 0, library.id, one)
            afterAssembly = { assets[one.assetId] = assets.getValue(one.assetId).copy(available = false) }
            assertEquals(PlaybackPreparationFailure.FileMissing, failure(descriptor))
            assertEquals(1, sources.size)
            assertTrue(connections.all { it.closes == 1 })
        }

    private fun seriesFile(
        id: Long,
        name: String,
        libraryId: Int = library.id
    ): SeriesQueueFile {
        load = { library.copy(id = it) }
        catalogSource = {
            com.xyoye.data_component.entity
                .CatalogSourceState(it)
        }
        val browser = SmbStorage(library.copy(id = libraryId), Connection())
        val reference = PlaybackReferenceFactory.reference(SmbStorageFile(browser, "videos", name, 12, false))
        assets[id] =
            MediaAsset(
                id,
                libraryId,
                1,
                reference.storagePath,
                reference.uniqueKey,
                reference.storagePath,
                fileName = name,
                parentPath = "videos",
                discoveredAt = 1
            )
        return SeriesQueueFile(id, 1, libraryId, 1, library.mediaType, reference, "Source $libraryId")
    }

    private suspend fun success(descriptor: PlaybackDescriptor): ResolvedPlayback {
        val result = resolver.resolve(descriptor, profile)
        assertTrue(
            "Expected success, got ${(result as? PlaybackResolutionResult.Failure)?.failure}",
            result is PlaybackResolutionResult.Success
        )
        return (result as PlaybackResolutionResult.Success).playback
    }

    private suspend fun failure(descriptor: PlaybackDescriptor): PlaybackPreparationFailure =
        (resolver.resolve(descriptor, profile) as PlaybackResolutionResult.Failure).failure

    private fun smbDescriptor(): StoredLibraryFileDescriptor {
        val browser = SmbStorage(library, Connection())
        val file = SmbStorageFile(browser, "videos", "episode1.mkv", 12, false)
        return StoredLibraryFileDescriptor(library.id, library.mediaType, PlaybackReferenceFactory.reference(file))
    }

    private fun smb(entity: MediaLibraryEntity): SmbStorage {
        val connection = Connection(smbFailure).also { connections.add(it) }
        return SmbStorage(entity, connection, { storage, file -> SmbPlayServer(storage, file, 0) })
    }

    private fun read(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 3000
        connection.readTimeout = 3000
        return try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private class Connection(
        private val statFailure: Exception? = null
    ) : SmbConnection {
        var closes = 0

        override fun shares(): List<String> = listOf("videos")

        override fun selectShare(name: String) {
            check(closes == 0)
        }

        override fun stat(path: String): SmbFileInfo {
            statFailure?.let { throw it }
            return SmbFileInfo(path.toByteArray().size.toLong(), path.isEmpty())
        }

        override fun list(path: String): List<String> = listOf("episode1.mkv", "episode2.mkv", ".hidden.mkv")

        override fun open(path: String): InputStream {
            check(closes == 0)
            return ByteArrayInputStream(path.toByteArray())
        }

        override fun close() {
            closes++
        }
    }

    /** Native MMKV persistence has a separate device gate. */
    @Implements(value = MMKV::class, isInAndroidSdk = false)
    class DefaultPreferences {
        @Implementation fun getBoolean(
            key: String,
            defaultValue: Boolean
        ): Boolean = defaultValue

        @Implementation fun getInt(
            key: String,
            defaultValue: Int
        ): Int = if (key == "key_use_player_type") playerType else defaultValue

        @Implementation fun decodeString(key: String): String? = null

        @Implementation fun decodeString(
            key: String,
            defaultValue: String?
        ): String? = defaultValue

        @Implementation fun decodeBool(
            key: String,
            defaultValue: Boolean
        ): Boolean = defaultValue

        @Implementation fun decodeInt(
            key: String,
            defaultValue: Int
        ): Int = if (key == "key_use_player_type") playerType else defaultValue

        companion object {
            var playerType = PlayerType.TYPE_EXO_PLAYER.value

            @JvmStatic @Implementation
            fun defaultMMKV(): MMKV = Shadow.newInstanceOf(MMKV::class.java)

            @JvmStatic @Implementation
            fun mmkvWithID(id: String): MMKV = Shadow.newInstanceOf(MMKV::class.java)
        }
    }
}
