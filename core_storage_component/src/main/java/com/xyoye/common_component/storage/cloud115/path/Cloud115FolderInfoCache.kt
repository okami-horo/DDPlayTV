package com.xyoye.common_component.storage.cloud115.path

import com.xyoye.common_component.network.repository.Cloud115Repository
import java.util.concurrent.ConcurrentHashMap

internal class Cloud115FolderInfoCache(
    private val repository: Cloud115Repository
) {
    private val breadcrumbIdCache = ConcurrentHashMap<String, List<String>>()

    suspend fun resolveBreadcrumbIds(folderId: String): List<String> {
        val folder = folderId.trim()
        require(folder.isNotBlank()) { "Missing 115 Cloud folder id" }
        if (folder == ROOT_CID) {
            return emptyList()
        }

        breadcrumbIdCache[folder]?.let { return it }

        val breadcrumb = fetchBreadcrumbIds(folder)
        for (index in breadcrumb.indices) {
            val id = breadcrumb[index]
            breadcrumbIdCache.putIfAbsent(id, breadcrumb.subList(0, index + 1).toList())
        }

        return breadcrumb
    }

    private suspend fun fetchBreadcrumbIds(folderId: String): List<String> {
        val response = repository.stat(cid = folderId).getOrThrow()
        val paths = checkNotNull(response.paths) { "Missing paths in 115 Cloud folder response" }
        check(paths.isNotEmpty()) { "Empty paths in 115 Cloud folder response" }
        val ids =
            paths
                .map { checkNotNull(it.fileId) { "Missing id in 115 Cloud folder path" }.toString() }
                .filter { it != ROOT_CID }

        return if (ids.lastOrNull() == folderId) ids else ids + folderId
    }

    companion object {
        private const val ROOT_CID: String = "0"
    }
}
