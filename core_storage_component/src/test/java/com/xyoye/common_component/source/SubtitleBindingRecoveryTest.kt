package com.xyoye.common_component.source

import com.xyoye.common_component.network.RetrofitManager
import com.xyoye.common_component.network.RetrofitServiceProvider
import com.xyoye.common_component.network.service.ExtendedService
import com.xyoye.common_component.source.factory.StorageVideoSourceFactory
import com.xyoye.common_component.storage.AbstractStorage
import com.xyoye.common_component.storage.file.AbstractStorageFile
import com.xyoye.common_component.storage.file.StorageFile
import com.xyoye.common_component.storage.impl.ScreencastStorage
import com.xyoye.common_component.utils.PathHelper
import com.xyoye.common_component.utils.subtitle.RemoteSubtitleCache
import com.xyoye.common_component.utils.subtitle.SubtitleDiscoveryTest
import com.xyoye.data_component.data.screeencast.ScreencastData
import com.xyoye.data_component.data.screeencast.ScreencastVideoData
import com.xyoye.data_component.entity.MediaLibraryEntity
import com.xyoye.data_component.entity.PlayHistoryEntity
import com.xyoye.data_component.enums.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import retrofit2.Response
import java.io.File
import java.io.IOException
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(
    manifest = Config.NONE,
    shadows = [SubtitleBindingRecoveryTest.SubtitleDirectory::class, SubtitleDiscoveryTest.SubtitlePreferences::class]
)
class SubtitleBindingRecoveryTest {
    @get:Rule val temporary = TemporaryFolder()

    @Before fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        SubtitleDirectory.directory = temporary.newFolder("subtitles")
    }

    @After fun teardown() {
        Dispatchers.resetMain()
        RetrofitManager.resetServiceProvider()
    }

    @Test fun oldExistingCacheIsRefetchedByItsBindingWithoutAutomaticDiscovery() =
        runBlocking {
            val storage = Source()
            val video = Entry(storage, "/ShowA/Season01/Episode01.mkv")
            val subtitle = Entry(storage, "/ShowA/Season01/Episode01.chs.srt")
            storage.files = listOf(subtitle)
            val old =
                File(SubtitleDirectory.directory, "Season01/Episode01.chs.srt").apply {
                    parentFile!!.mkdirs()
                    writeText("WRONG MOVIE")
                }
            video.playHistory = history(old.path)
            val recovered = StorageVideoSourceFactory.getSubtitlePath(video, storage)!!
            assertNotEquals(old.path, recovered)
            assertEquals("Original source subtitle", File(recovered).readText())
            assertEquals("WRONG MOVIE", old.readText())
            assertEquals(old.path, video.playHistory!!.subtitlePath)
            assertEquals("/ShowA/Season01", storage.opened!!.filePath())
        }

    @Test fun unavailableOrAmbiguousSourcesPreserveHistoryWithoutLoadingTheSuspectFile() =
        runBlocking {
            for (unavailable in listOf(false, true)) {
                val storage = Source().apply { fail = unavailable }
                val video = Entry(storage, "/ShowA/Season01/Episode01.mkv")
                storage.files = listOf(Entry(storage, "/one/Episode01.srt"), Entry(storage, "/two/Episode01.srt"))
                val old =
                    File(SubtitleDirectory.directory, "Season01/Episode01.srt").apply {
                        parentFile!!.mkdirs()
                        writeText("Unverified")
                    }
                video.playHistory = history(old.path)
                assertNull(StorageVideoSourceFactory.getSubtitlePath(video, storage))
                assertEquals(old.path, video.playHistory!!.subtitlePath)
                assertEquals("Unverified", old.readText())
            }
        }

    @Test fun manuallySelectedLocalAndFileUrisRetainTheirIdentity() =
        runBlocking {
            val storage = Source()
            val video = Entry(storage, "/Episode01.mkv")
            val manual = temporary.newFile("manual.srt").apply { writeText("Manually selected subtitle") }
            video.playHistory = history(manual.path)
            assertEquals(manual.path, StorageVideoSourceFactory.getSubtitlePath(video, storage))
            // Android file URIs have POSIX paths; omit the host JVM's Windows drive prefix.
            val uriPath = manual.path.replace('\\', '/').let { if (File.separatorChar == '\\') it.substringAfter(':') else it }
            video.playHistory = history("file://$uriPath")
            assertEquals(uriPath, StorageVideoSourceFactory.getSubtitlePath(video, storage))
            assertNull(storage.opened)
        }

    @Test fun nonSubtitleXmlDoesNotHideTheNextValidCandidate() =
        runBlocking {
            val storage = Source()
            val video = Entry(storage, "/ShowA/Episode01.mkv")
            val xml = Entry(storage, "/ShowA/Episode01.chs.xml")
            val vtt = Entry(storage, "/ShowA/Episode01.cht.vtt")
            storage.files = listOf(xml, vtt)
            storage.contents[xml.filePath()] = "<i><d p=\"1,1\">danmaku</d></i>"
            storage.contents[vtt.filePath()] = "WEBVTT\n\n00:00:00.000 --> 00:00:05.000\nValid subtitle\n"
            storage.openDirectory(storage.getRootFile(), false)
            val cached = storage.automaticSubtitle(video)!!
            assertTrue(cached.endsWith(".vtt"))
            assertEquals(storage.contents[vtt.filePath()], File(cached).readText())
            assertFalse(
                RemoteSubtitleCache
                    .target(
                        SubtitleDirectory.directory,
                        "${storage.library.mediaType}:${storage.library.id}",
                        xml.uniqueKey(),
                        xml.fileName()
                    ).exists()
            )
        }

    @Test fun castSendersWithTransientLibraryIdsDoNotOverwriteEachOthersSubtitle() =
        runBlocking {
            val service =
                Proxy.newProxyInstance(ExtendedService::class.java.classLoader, arrayOf(ExtendedService::class.java)) { _, method, args ->
                    check(method.name == "getResourceResponse")
                    Response.success("Subtitle from ${android.net.Uri.parse(args!![0] as String).host}".toResponseBody())
                }
            val provider =
                Proxy.newProxyInstance(
                    RetrofitServiceProvider::class.java.classLoader,
                    arrayOf(RetrofitServiceProvider::class.java)
                ) { _, _, _ -> service } as RetrofitServiceProvider
            RetrofitManager.replaceServiceProvider(provider)

            suspend fun cached(host: String): String {
                val library =
                    MediaLibraryEntity(
                        displayName = "cast",
                        url = "",
                        mediaType = MediaType.SCREEN_CAST,
                        screencastAddress = host,
                        port = 8888
                    )
                val storage = ScreencastStorage(library, { _, _ -> null }, {})
                val data = ScreencastVideoData("Episode01", "same-video-key", subtitleFileName = "Episode01.srt")
                storage.bindScreencastData(ScreencastData(8888, listOf(data), data.uniqueKey, ip = host))
                return storage.cacheSubtitle(storage.getRootFile()!!)!!
            }
            val first = cached("192.0.2.1")
            val second = cached("192.0.2.2")
            assertNotEquals(first, second)
            assertEquals("Subtitle from 192.0.2.1", File(first).readText())
            assertEquals("Subtitle from 192.0.2.2", File(second).readText())
        }

    private fun history(path: String) =
        PlayHistoryEntity(videoName = "Episode01", url = "unused", mediaType = MediaType.LOCAL_STORAGE, subtitlePath = path)

    private class Source :
        AbstractStorage(
            MediaLibraryEntity(id = 7, displayName = "test", url = "https://test.invalid", mediaType = MediaType.LOCAL_STORAGE)
        ) {
        var files = emptyList<StorageFile>()
        var fail = false
        var opened: StorageFile? = null
        val contents = mutableMapOf<String, String>()

        override suspend fun listFiles(file: StorageFile): List<StorageFile> {
            if (fail) throw IOException("offline")
            opened = file
            return files
        }

        override suspend fun pathFile(
            path: String,
            isDirectory: Boolean
        ) = Entry(this, path, isDirectory)

        override suspend fun getRootFile() = Entry(this, "/", true)

        override suspend fun openFile(file: StorageFile) = (contents[file.filePath()] ?: "Original source subtitle").byteInputStream()

        override suspend fun historyFile(history: PlayHistoryEntity): StorageFile? = null

        override suspend fun cacheSubtitle(file: StorageFile): String? = error("Recovery must not use automatic discovery")

        suspend fun automaticSubtitle(file: StorageFile): String? = super.cacheSubtitle(file)
    }

    private class Entry(
        storage: Source,
        private val path: String,
        private val directory: Boolean = false
    ) : AbstractStorageFile(storage) {
        override fun getRealFile(): Any = path

        override fun filePath() = path

        override fun fileUrl() = path

        override fun fileName() = path.trimEnd('/').substringAfterLast('/')

        override fun fileLength() = 24L

        override fun isDirectory() = directory

        override fun clone(): StorageFile = Entry(storage as Source, path, directory)
    }

    @Implements(value = PathHelper::class, isInAndroidSdk = false)
    class SubtitleDirectory {
        @Implementation fun getSubtitleDirectory(): File = directory

        companion object {
            lateinit var directory: File
        }
    }
}
