package com.xyoye.common_component.storage.cloud115.path

import com.xyoye.common_component.network.RetrofitManager
import com.xyoye.common_component.network.RetrofitServiceProvider
import com.xyoye.common_component.network.service.Cloud115Service
import com.xyoye.common_component.storage.StorageFailureRecoveryTest
import com.xyoye.common_component.storage.cloud115.auth.Cloud115AuthStore
import com.xyoye.common_component.storage.impl.Cloud115Storage
import com.xyoye.data_component.data.cloud115.Cloud115FileInfo
import com.xyoye.data_component.data.cloud115.Cloud115FileListResp
import com.xyoye.data_component.data.cloud115.Cloud115FileParentInfo
import com.xyoye.data_component.data.cloud115.Cloud115FileStatResponse
import com.xyoye.data_component.entity.MediaLibraryEntity
import com.xyoye.data_component.enums.MediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.lang.reflect.Proxy
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, shadows = [StorageFailureRecoveryTest.MemoryMmkv::class])
class Cloud115BreadcrumbTest {
    private val library = MediaLibraryEntity(76, "fixture", "115cloud://uid/7", MediaType.CLOUD_115_STORAGE)
    private var parentId: String? = "20"
    private var statFailure: Throwable? = null
    private var paths: List<Cloud115FileParentInfo>? =
        listOf(Cloud115FileParentInfo(10), Cloud115FileParentInfo(20))
    private var statCalls = 0

    @Before fun setup() {
        StorageFailureRecoveryTest.MemoryMmkv.stores.values
            .forEach { it.clear() }
        StorageFailureRecoveryTest.MemoryMmkv.writable = true
        Cloud115AuthStore.writeAuthorized(Cloud115AuthStore.storageKey(library), "fixture-cookie", "7", null, null, null)
        val service =
            Proxy.newProxyInstance(Cloud115Service::class.java.classLoader, arrayOf(Cloud115Service::class.java)) { _, method, args ->
                when (method.name) {
                    "searchFiles" ->
                        Cloud115FileListResp(
                            state = true,
                            data = listOf(Cloud115FileInfo(cid = parentId, fid = "30", n = "Episode01.mkv", pc = "fixture-code"))
                        )
                    "stat" -> {
                        statCalls++
                        val failure = statFailure
                        if (failure == null) {
                            Cloud115FileStatResponse(paths = paths)
                        } else {
                            @Suppress("UNCHECKED_CAST")
                            val continuation = args.last() as Continuation<Any?>
                            continuation.resumeWith(Result.failure(failure))
                            COROUTINE_SUSPENDED
                        }
                    }
                    else -> error("Unexpected service call: ${method.name}")
                }
            }
        val provider =
            Proxy.newProxyInstance(
                RetrofitServiceProvider::class.java.classLoader,
                arrayOf(RetrofitServiceProvider::class.java)
            ) { _, _, _ ->
                service
            } as RetrofitServiceProvider
        RetrofitManager.replaceServiceProvider(provider)
    }

    @After fun reset() = RetrofitManager.resetServiceProvider()

    @Test fun lookupFailurePropagatesAndCanRecover() {
        val storage = Cloud115Storage(library)
        val failure = IOException("stat unavailable")
        statFailure = failure
        assertSame(failure, assertThrows(IOException::class.java) { runBlocking { storage.search("Episode01") } })
        statFailure = null
        assertEquals("/10/20/30", runBlocking { storage.search("Episode01").single().filePath() })
        assertEquals(2, statCalls)
    }

    @Test fun missingPathsAreNotCached() {
        val storage = Cloud115Storage(library)
        paths = null
        assertThrows(IllegalStateException::class.java) { runBlocking { storage.search("Episode01") } }
        paths = listOf(Cloud115FileParentInfo(10), Cloud115FileParentInfo(20))
        assertEquals("/10/20/30", runBlocking { storage.search("Episode01").single().filePath() })
        assertEquals(2, statCalls)
    }

    @Test fun emptyPathsAreNotGuessedAsRoot() {
        paths = emptyList()
        assertThrows(IllegalStateException::class.java) { runBlocking { Cloud115Storage(library).search("Episode01") } }
    }

    @Test fun missingBreadcrumbIdIsRejected() {
        paths = listOf(Cloud115FileParentInfo(null), Cloud115FileParentInfo(20))
        assertThrows(IllegalStateException::class.java) { runBlocking { Cloud115Storage(library).search("Episode01") } }
    }

    @Test fun explicitRootAncestorProducesATopLevelFolder() {
        paths = listOf(Cloud115FileParentInfo(0))
        assertEquals("/20/30", runBlocking { Cloud115Storage(library).search("Episode01").single().filePath() })
    }

    @Test fun rootFilesDoNotRequestFolderInfo() {
        parentId = "0"
        assertEquals("/30", runBlocking { Cloud115Storage(library).search("Episode01").single().filePath() })
        assertEquals(0, statCalls)
    }

    @Test fun missingParentIdDoesNotBecomeRoot() {
        parentId = null
        assertThrows(IllegalArgumentException::class.java) { runBlocking { Cloud115Storage(library).search("Episode01") } }
        assertEquals(0, statCalls)
    }

    @Test fun cancellationIsNotChangedIntoASearchResult() {
        val failure = CancellationException("search cancelled")
        statFailure = failure
        assertSame(
            failure,
            assertThrows(CancellationException::class.java) { runBlocking { Cloud115Storage(library).search("Episode01") } }
        )
    }
}
