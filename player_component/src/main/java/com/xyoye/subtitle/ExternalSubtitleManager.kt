package com.xyoye.subtitle

import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.media3.common.util.UnstableApi
import com.xyoye.common_component.base.app.BaseApplication
import com.xyoye.common_component.enums.SubtitleRendererBackend
import com.xyoye.common_component.extension.formatFileName
import com.xyoye.common_component.extension.toMd5String
import com.xyoye.common_component.utils.PathHelper
import com.xyoye.common_component.utils.getFileExtension
import com.xyoye.player.subtitle.backend.SubtitleRenderer
import com.xyoye.player.subtitle.backend.SubtitleRendererRegistry
import com.xyoye.player_component.utils.PlayerErrorReporter
import com.xyoye.subtitle.exception.FatalParsingException
import com.xyoye.subtitle.format.FormatFactory
import com.xyoye.subtitle.info.Caption
import com.xyoye.subtitle.info.TimedTextObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import kotlin.math.max

/**
 * Created by xyoye on 2020/12/14.
 *
 * 外挂字幕控制器
 */

@UnstableApi
class ExternalSubtitleManager(
    private val unsupportedFormatCallback: ((String, SubtitleRendererBackend) -> Unit)? = null
) {
    private data class IndexedSubtitle(
        val document: TimedTextObject
    ) {
        val captions: List<Caption> = document.captions.values.sortedBy { it.start.getMseconds() }
        val maximumEnds =
            LongArray(captions.size).also { ends ->
                captions.forEachIndexed { index, caption ->
                    ends[index] = max(if (index == 0) Long.MIN_VALUE else ends[index - 1], caption.end.getMseconds())
                }
            }
    }

    @Volatile private var subtitleIndex: IndexedSubtitle? = null
    private var backendOwner: SubtitleRenderer? = null
    private var loadRevision = 0L

    fun sharesKernelSelection(): Boolean = backendOwner?.sharesKernelSelection == true

    suspend fun loadSubtitle(subtitlePath: String): Boolean {
        val revision = ++loadRevision
        val resolvedPath =
            try {
                withContext(Dispatchers.IO) { resolveToLocalPath(subtitlePath) }
            } catch (error: IOException) {
                Log.w("ExternalSubtitleManager", "Unable to read subtitle", error)
                null
            } ?: return false
        currentCoroutineContext().ensureActive()
        if (revision != loadRevision) return false
        val renderer = SubtitleRendererRegistry.current()
        if (renderer != null) {
            val extension = getFileExtension(resolvedPath).lowercase(Locale.ROOT)
            if (renderer.supportsExternalTrack(extension)) {
                return withContext(Dispatchers.Main.immediate) {
                    val loaded = renderer.loadExternalSubtitle(resolvedPath)
                    currentCoroutineContext().ensureActive()
                    if (revision != loadRevision) return@withContext false
                    if (loaded) {
                        if (backendOwner !== renderer) clearBackendSubtitle()
                        backendOwner = renderer
                        subtitleIndex = null
                    }
                    loaded
                }
            } else if (FormatFactory.findFormat(resolvedPath) == null) {
                notifyUnsupportedFormat(extension, renderer.backend)
            }
        }
        val parsed = withContext(Dispatchers.IO) { parserSource(resolvedPath) } ?: return false
        currentCoroutineContext().ensureActive()
        if (revision != loadRevision) return false
        clearBackendSubtitle()
        subtitleIndex = IndexedSubtitle(parsed)
        return true
    }

    fun clearBackendSubtitle(): Boolean {
        val renderer = backendOwner ?: return false
        backendOwner = null
        renderer.clearExternalSubtitle()
        return true
    }

    fun getSubtitle(position: Long): MixedSubtitle? {
        if (backendOwner != null) {
            return null
        }
        if (subtitleIndex == null) {
            return null
        }
        return MixedSubtitle(SubtitleType.TEXT, findSubtitle(position))
    }

    fun release() {
        loadRevision++
        clearBackendSubtitle()
        subtitleIndex = null
    }

    private fun notifyUnsupportedFormat(
        extension: String,
        backend: SubtitleRendererBackend
    ) {
        if (backend != SubtitleRendererBackend.LIBASS) {
            return
        }
        unsupportedFormatCallback?.invoke(extension, backend)
    }

    /**
     * 在所有字幕中找当前时间的字幕
     */
    private fun findSubtitle(position: Long): MutableList<SubtitleText> {
        val subtitleList = mutableListOf<SubtitleText>()
        val index = subtitleIndex ?: return subtitleList
        val document = index.document
        var low = 0
        var high = index.captions.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (index.captions[middle].start.getMseconds() - 1 <= position) low = middle + 1 else high = middle
        }
        val end = low
        low = 0
        high = end
        while (low < high) {
            val middle = (low + high) ushr 1
            if (index.maximumEnds[middle] < position) low = middle + 1 else high = middle
        }
        for (i in low until end) {
            val caption = index.captions[i]
            if (position <= caption.end.getMseconds()) {
                subtitleList.addAll(
                    SubtitleUtils.caption2Subtitle(
                        caption,
                        document.playResX,
                        document.playResY,
                    ),
                )
            }
        }

        return subtitleList
    }

    private fun parserSource(subtitlePath: String): TimedTextObject? {
        try {
            if (subtitlePath.isNotEmpty()) {
                // 解析字幕文件
                val subtitleFile = File(subtitlePath)
                if (subtitleFile.exists()) {
                    val format = FormatFactory.findFormat(subtitlePath)
                    if (format == null) {
                        return null
                    }
                    val subtitleObj = format.parseFile(subtitleFile)
                    if (subtitleObj.captions.size == 0) {
                        return null
                    }
                    return subtitleObj
                }
            }
        } catch (error: FatalParsingException) {
            Log.w("ExternalSubtitleManager", "Invalid subtitle content", error)
        } catch (error: IOException) {
            Log.w("ExternalSubtitleManager", "Unable to read subtitle", error)
        } catch (error: NumberFormatException) {
            Log.w("ExternalSubtitleManager", "Invalid subtitle number", error)
        } catch (error: IndexOutOfBoundsException) {
            Log.w("ExternalSubtitleManager", "Missing subtitle fields", error)
        }
        return null
    }

    private fun resolveToLocalPath(rawPath: String): String? {
        val trimmed = rawPath.trim()
        if (trimmed.isEmpty()) {
            return null
        }
        if (trimmed.startsWith("file://")) {
            return Uri.parse(trimmed).path ?: trimmed
        }
        if (trimmed.startsWith("content://")) {
            return cacheContentUriSubtitle(trimmed)
        }
        return trimmed
    }

    private fun cacheContentUriSubtitle(uriString: String): String? {
        val context = BaseApplication.getAppContext()
        val uri = Uri.parse(uriString)
        val resolver = context.contentResolver

        val displayName =
            try {
                resolver
                    .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (index >= 0) cursor.getString(index) else null
                        } else {
                            null
                        }
                    }
            } catch (e: Exception) {
                PlayerErrorReporter.report(
                    e,
                    "ExternalSubtitleManager",
                    "cacheContentUriSubtitle",
                    "query display name failed: $uriString",
                )
                null
            }

        val safeName =
            (displayName ?: uri.lastPathSegment ?: "subtitle")
                .formatFileName()
                .ifBlank { "subtitle" }
        val cacheKey = uriString.toMd5String()

        val dir =
            File(PathHelper.getSubtitleDirectory(), "uri_cache").apply {
                if (!exists()) {
                    mkdirs()
                }
            }
        val target = File(dir, "${cacheKey}_$safeName")
        if (target.exists() && target.length() > 0L) {
            return target.absolutePath
        }

        return runCatching {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target, false).use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            if (!target.exists() || target.length() <= 0L) {
                target.delete()
                return null
            }
            target.absolutePath
        }.onFailure {
            PlayerErrorReporter.report(
                it,
                "ExternalSubtitleManager",
                "cacheContentUriSubtitle",
                "copy failed: $uriString -> ${target.absolutePath}",
            )
            runCatching { target.delete() }
        }.getOrNull()
    }
}
