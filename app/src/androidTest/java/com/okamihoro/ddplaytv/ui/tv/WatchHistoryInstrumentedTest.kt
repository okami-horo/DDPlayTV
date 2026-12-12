package com.okamihoro.ddplaytv.ui.tv

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.view.children
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil.dispose
import com.rubensousa.dpadrecyclerview.DpadRecyclerView
import com.xyoye.common_component.adapter.BaseAdapter
import com.xyoye.common_component.config.PlayerConfig
import com.xyoye.common_component.database.DatabaseProvider
import com.xyoye.common_component.database.repository.MediaLibraryRepository
import com.xyoye.common_component.extension.toMd5String
import com.xyoye.common_component.metadata.MetadataCoordinator
import com.xyoye.common_component.storage.file.StorageFile
import com.xyoye.common_component.utils.ActivityHelper
import com.xyoye.data_component.entity.*
import com.xyoye.data_component.enums.MediaType
import com.xyoye.data_component.enums.PlayerType
import com.xyoye.local_component.R
import com.xyoye.local_component.ui.activities.play_history.PlayHistoryActivity
import com.xyoye.local_component.ui.activities.play_history.PlayHistoryViewModel
import com.xyoye.local_component.ui.metadata.CinemaFragment
import com.xyoye.local_component.ui.metadata.MetadataCardAdapter
import com.xyoye.local_component.ui.metadata.MetadataDetailActivity
import com.xyoye.local_component.ui.metadata.MetadataEpisodeAdapter
import com.xyoye.local_component.ui.metadata.MetadataLibraryViewModel
import com.xyoye.player.DanDanVideoPlayer
import com.xyoye.player_component.ui.activities.player.PlayerActivity
import com.xyoye.storage_component.ui.activities.storage_file.StorageFileActivity
import com.xyoye.storage_component.ui.fragment.storage_file.StorageFileFragment
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Date
import java.util.concurrent.atomic.AtomicLong

@RunWith(AndroidJUnit4::class)
class WatchHistoryInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val db get() = DatabaseProvider.instance
    private val dao get() = db.getMetadataDao()
    private val directory get() = requireNotNull(context.getExternalFilesDir("watch-history"))
    private val library = MediaLibraryEntity(991071, "115", "watch-history-fixture", MediaType.LOCAL_STORAGE)
    private val alternate = MediaLibraryEntity(991072, "NAS", "watch-history-nas", MediaType.LOCAL_STORAGE)
    private val workId = nextWorkId.getAndAdd(3)
    private val assets = mutableMapOf<Pair<Int, Int>, MediaAsset>()
    private val title = "乱世千金倪亚·利斯顿转生成为娇弱千金的弑神武人华丽无双录"
    private val now get() = System.currentTimeMillis()

    @Before fun seed() =
        runBlocking {
            instrumentation.setInTouchMode(false)
            listOf(library, alternate).forEach {
                db.getMediaLibraryDao().insert(it)
                dao.putSource(CatalogSourceState(it.id))
            }
            dao.putWork(work())
            for (number in 1..12) assets[1 to number] = addEpisode(1, number)
            addHistory(assets.getValue(1 to 3), 8400, now - 10000)
        }

    @After fun cleanup(): Unit =
        runBlocking {
            listOf(library, alternate).forEach {
                db.getPlayHistoryDao().deleteByStorageId(it.id)
                MediaLibraryRepository.delete(it.url, it.mediaType)
            }
            db.openHelper.writableDatabase.execSQL("DELETE FROM metadata_work WHERE tmdbId BETWEEN ? AND ?", arrayOf(workId, workId + 2))
            db.openHelper.writableDatabase.execSQL("DELETE FROM metadata_episode WHERE seriesId = ?", arrayOf(workId))
            directory.listFiles()?.filter { it.extension == "mp4" }?.forEach {
                db.getVideoDao().deleteByPath(it.path)
                it.delete()
            }
        }

    @Test fun selectedAShowsFourFullCardsAndAllPrimaryActionsAreReachable() {
        runBlocking { addEpisode(1, 3, alternate.id) }
        detail { scenario, page ->
            assertEquals(R.id.resume, page.currentFocus?.id)
            val titleView = page.findViewById<TextView>(R.id.title)
            assertEquals(title, titleView.text.toString())
            assertTrue(
                "Full title is measured without ellipsis",
                (0 until titleView.lineCount).all {
                    titleView.layout.getEllipsisCount(it) ==
                        0
                }
            )
            assertFalse(page.findViewById<View>(R.id.season_scroll).isShown)
            if (page.resources.configuration.fontScale == 1f) {
                instrumentation.runOnMainSync {
                    val fullCards =
                        list(page).children.count { child ->
                            val rect = Rect()
                            child.getGlobalVisibleRect(rect) && rect.width() == child.width && rect.height() == child.height
                        }
                    assertTrue("Normal first screen contains four complete cards", fullCards >= 4)
                }
            }
            screenshot("normal")
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            await("Resume enters last episode") { selectedKey(page) == "episode:1:3" && list(page).hasFocus() }
            send(KeyEvent.KEYCODE_DPAD_LEFT)
            send(KeyEvent.KEYCODE_DPAD_LEFT)
            await("First episode") { selectedKey(page) == "episode:1:1" }
            assertVisibleFocus(page)
            instrumentation.runOnMainSync {
                val recycler = list(page)
                val fullyVisible =
                    recycler.children.count { child ->
                        val rect = Rect()
                        child.getGlobalVisibleRect(rect) && rect.width() == child.width && rect.height() == child.height
                    }
                assertTrue("Four full cards at 960dp viewport, actual=$fullyVisible", fullyVisible >= 4)
                val image = recycler.getChildAt(0).findViewById<View>(R.id.card_image)
                assertEquals(200f, image.width / context.resources.displayMetrics.density, 1f)
            }
            screenshot("first-card")
            repeat(7) { send(KeyEvent.KEYCODE_DPAD_RIGHT) }
            assertVisibleFocus(page)
            screenshot("scrolled")
            send(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals(R.id.scan_episodes, page.currentFocus?.id)
            send(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals(R.id.resume, page.currentFocus?.id)
            send(KeyEvent.KEYCODE_DPAD_RIGHT)
            assertEquals(R.id.synopsis, page.currentFocus?.id)
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Synopsis dialog") { !page.hasWindowFocus() }
            screenshot("synopsis")
            send(KeyEvent.KEYCODE_BACK)
            await("Synopsis returns to opener") { page.hasWindowFocus() && page.currentFocus?.id == R.id.synopsis }
            send(KeyEvent.KEYCODE_DPAD_RIGHT)
            assertEquals(R.id.correct, page.currentFocus?.id)
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Management file picker") { !page.hasWindowFocus() }
            send(KeyEvent.KEYCODE_BACK)
            await("Picker returns to management") { page.hasWindowFocus() && page.currentFocus?.id == R.id.correct }
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Management file picker reopens") { !page.hasWindowFocus() }
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Real metadata management opens") {
                ActivityHelper.instance.getTopActivity() is com.xyoye.local_component.ui.metadata.MetadataMatchActivity
            }
            send(KeyEvent.KEYCODE_BACK)
            await("Management returns to its caller") { page.hasWindowFocus() && page.currentFocus?.id == R.id.correct }
            scenario.recreate()
        }
    }

    @Test fun artworkFallbackKeepsThePageAndEpisodePlaceholderUsable() {
        detail { _, page ->
            val backdrop = page.findViewById<android.widget.ImageView>(R.id.backdrop)
            val poster = page.findViewById<View>(R.id.poster_frame)
            await("Real backdrop loaded") { backdrop.drawable != null && !poster.isShown && backdrop.alpha == 1f }
            screenshot("artwork-backdrop")
            runBlocking { dao.putWork(work().copy(backdrop = File(directory, "missing-backdrop.png").toURI().toString())) }
            await("Failed backdrop uses upright poster") {
                poster.isShown &&
                    poster.width > 0 &&
                    page.findViewById<android.widget.ImageView>(R.id.poster).drawable != null &&
                    backdrop.alpha == 0.15f
            }
            assertEquals(0f, poster.rotation, 0f)
            screenshot("artwork-poster")
            runBlocking { dao.putWork(work().copy(backdrop = null, poster = File(directory, "missing-poster.png").toURI().toString())) }
            await("Missing artwork leaves neutral background") { !poster.isShown && backdrop.drawable == null }
            screenshot("artwork-none")
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            repeat(2) { send(KeyEvent.KEYCODE_DPAD_RIGHT) }
            await("Episode without a still remains reachable") { selectedKey(page) == "episode:1:5" }
            val focused = requireNotNull(page.currentFocus)
            assertEquals("05", focused.findViewById<TextView>(R.id.episode_number).text)
            assertNull(focused.findViewById<android.widget.ImageView>(R.id.card_image).drawable)
            assertVisibleFocus(page)
            screenshot("artwork-no-still")
        }
    }

    @Test fun longTitleKeepsActionsAndEpisodesReachableByScrolling() {
        val longTitle = "$title：第二人生与未知世界的冒险篇章"
        runBlocking { dao.putWork(work().copy(title = longTitle)) }
        detail { _, page ->
            val titleView = page.findViewById<TextView>(R.id.title)
            assertEquals(longTitle, titleView.text.toString())
            assertTrue((0 until titleView.lineCount).all { titleView.layout.getEllipsisCount(it) == 0 })
            assertVisibleFocus(page)
            screenshot("long-title")
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            await("Episode focus scrolls into view") { list(page).hasFocus() }
            assertVisibleFocus(page)
            assertTrue(page.findViewById<View>(R.id.detail_scroll).scrollY > 0)
            screenshot("long-title-episodes")
            repeat(8) { send(KeyEvent.KEYCODE_DPAD_RIGHT) }
            assertVisibleFocus(page)
            send(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals(R.id.scan_episodes, page.currentFocus?.id)
            send(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals(R.id.resume, page.currentFocus?.id)
            assertVisibleFocus(page)
        }
    }

    @Test fun unavailableVersionKeepsResumeProgressAndStaysOutOfThePicker() {
        val missing = assets.getValue(1 to 3)
        val remaining =
            runBlocking {
                dao.putAsset(missing.copy(available = false))
                addEpisode(1, 3, alternate.id)
            }
        detail { _, page ->
            assertEquals(R.id.resume, page.currentFocus?.id)
            assertEquals("选择可用版本", page.findViewById<TextView>(R.id.resume).text.toString())
            assertTrue(page.findViewById<TextView>(R.id.resume_note).text.contains("42%"))
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Versions open") { !page.hasWindowFocus() }
            val root = instrumentation.uiAutomation.rootInActiveWindow
            assertTrue("Missing file must be absent from the picker", root.findAccessibilityNodeInfosByText(missing.fileName).isEmpty())
            val focus = requireNotNull(root.findFocus(android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT))
            assertTrue(focus.findAccessibilityNodeInfosByText(remaining.fileName).isNotEmpty())
            screenshot("unavailable-version")
            send(KeyEvent.KEYCODE_BACK)
            await("Version cancel restores its caller") { page.hasWindowFocus() && page.currentFocus?.id == R.id.resume }
        }
    }

    @Test fun episodeArtworkKeepsRoundedCornersWithoutHardwareOutlineClipping() {
        detail { _, page ->
            val bounds = mutableListOf<Rect>()
            instrumentation.runOnMainSync {
                for (card in list(page).children.take(4)) {
                    val image = card.findViewById<android.widget.ImageView>(R.id.card_image)
                    val still = image.parent as FrameLayout
                    val rect = Rect()
                    assertTrue(still.getGlobalVisibleRect(rect))
                    assertEquals(
                        "Artwork clipped: card=${card.width}/${card.measuredWidth}, still=${still.width}/${still.measuredWidth}, " +
                            "padding=${card.paddingLeft},${card.paddingRight}, bounds=$rect",
                        still.width,
                        rect.width()
                    )
                    bounds.add(rect)
                    val progress = card.findViewById<android.widget.ProgressBar>(R.id.card_progress)
                    progress.visibility = View.VISIBLE
                    progress.progress = 100
                    image.dispose()
                    image.setImageDrawable(ColorDrawable(Color.MAGENTA))
                    for (withImage in listOf(true, false)) {
                        image.visibility = if (withImage) View.VISIBLE else View.INVISIBLE
                        val bitmap = Bitmap.createBitmap(still.width, still.height, Bitmap.Config.ARGB_8888)
                        still.draw(Canvas(bitmap))
                        for (x in listOf(0, bitmap.width - 1)) {
                            for (y in listOf(0, bitmap.height - 1)) {
                                assertEquals("Rounded artwork corner ($x,$y), image=$withImage", 0, Color.alpha(bitmap.getPixel(x, y)))
                            }
                        }
                        assertEquals(255, Color.alpha(bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)))
                        bitmap.recycle()
                    }
                    image.visibility = View.VISIBLE
                }
            }
            screenshot("rounding-solid")
            val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
            for (rect in bounds) {
                assertEquals("Solid artwork must be visible", Color.MAGENTA, bitmap.getPixel(rect.centerX(), rect.centerY()))
                for (x in listOf(rect.left, rect.right - 1)) {
                    for (y in listOf(rect.top, rect.bottom - 1)) {
                        assertNotEquals("Hardware artwork corner ($x,$y)", Color.MAGENTA, bitmap.getPixel(x, y))
                    }
                }
            }
            bitmap.recycle()
        }
    }

    @Test fun seasonsVersionsAndRecreationPreserveBrowseSelectionAndOriginalResume() {
        runBlocking {
            for (n in 1..6) assets[2 to n] = addEpisode(2, n)
            addHistory(assets.getValue(2 to 3), 8400, now)
            val second = addEpisode(2, 3, alternate.id)
            addHistory(second, 0, now - 5000)
        }
        detail { scenario, initial ->
            var page = initial
            assertTrue(page.findViewById<TextView>(R.id.resume_note).text.startsWith("第 2 季 · 第 3 集"))
            screenshot("seasons")
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            assertEquals("Actions enter the selected season before episodes", 2, page.currentFocus?.tag)
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            assertEquals("episode:2:3", selectedKey(page))
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Version dialog") { !page.hasWindowFocus() }
            val hierarchy = instrumentation.uiAutomation.rootInActiveWindow
            assertTrue(hierarchy.findAccessibilityNodeInfosByText("42%").isNotEmpty())
            assertTrue(hierarchy.findAccessibilityNodeInfosByText("0%").isNotEmpty())
            screenshot("versions")
            send(KeyEvent.KEYCODE_BACK)
            await("Version cancel restores episode") { page.hasWindowFocus() && list(page).hasFocus() }
            send(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals(2, page.currentFocus?.tag)
            screenshot("season-focused-selected")
            send(KeyEvent.KEYCODE_DPAD_LEFT)
            screenshot("season-selection-away")
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Browse season one without changing resume") { list(page).adapter?.itemCount == 12 }
            assertTrue(page.findViewById<TextView>(R.id.resume_note).text.startsWith("第 2 季 · 第 3 集"))
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            repeat(5) { send(KeyEvent.KEYCODE_DPAD_RIGHT) }
            val key = selectedKey(page)
            scenario.recreate()
            scenario.onActivity { page = it }
            await("Season/episode focus restored after recreation") {
                page.hasWindowFocus() &&
                    list(page).hasFocus() &&
                    selectedKey(page) == key
            }
            screenshot("recreated-season")
            runBlocking { dao.putWork(work().copy(overview = "后台更新简介，不能重置选季或焦点。")) }
            await("Updated overview") { page.findViewById<TextView>(R.id.overview).text.startsWith("后台") }
            assertEquals(key, selectedKey(page))
            assertTrue(list(page).hasFocus())
        }
    }

    @Test fun freshSpecialsUnknownDurationAndMergedFilesHaveHonestStates() {
        runBlocking { db.getPlayHistoryDao().deleteByStorageId(library.id) }
        detail { _, page ->
            assertEquals("开始观看", page.findViewById<TextView>(R.id.resume).text)
            assertTrue(page.findViewById<TextView>(R.id.resume_note).text.startsWith("第 1 季 · 第 1 集"))
            screenshot("fresh")
        }
        runBlocking {
            assets.values.forEach { dao.clearEpisodes(it.assetId) }
            val special = assets.getValue(1 to 3)
            dao.putBindingEpisodes(listOf(MediaBindingEpisode(special.assetId, 0, 1, 0), MediaBindingEpisode(special.assetId, 0, 2, 1)))
            addHistory(special, 754000, now, duration = 0)
        }
        detail { _, page ->
            assertEquals("特别篇", page.findViewById<TextView>(R.id.season_label).text)
            assertTrue(page.findViewById<TextView>(R.id.resume_note).text.contains("12:34"))
            assertEquals("合并集共享同一文件进度", page.findViewById<TextView>(R.id.hint).text)
            assertTrue((list(page).adapter as MetadataEpisodeAdapter).currentList.take(2).all { it.card.progress == null })
            assertFalse(page.findViewById<View>(R.id.resume_progress).isShown)
            screenshot("specials-merged-unknown")
        }
    }

    @Test fun missingLatestFileKeepsReasonAndMovesFocusToAvailableEpisode() {
        runBlocking { dao.putAsset(assets.getValue(1 to 3).copy(available = false)) }
        detail { _, page ->
            assertFalse(page.findViewById<View>(R.id.resume).isEnabled)
            assertTrue(page.findViewById<TextView>(R.id.resume_note).text.contains("文件缺失"))
            assertTrue(list(page).hasFocus())
            assertEquals("episode:1:1", selectedKey(page))
            screenshot("missing")
            repeat(2) { send(KeyEvent.KEYCODE_DPAD_RIGHT) }
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Known missing message") { page.findViewById<TextView>(R.id.hint).text.contains("文件缺失") }
            assertEquals(R.id.scan_episodes, page.currentFocus?.id)
            assertFalse(ActivityHelper.instance.getTopActivity() is PlayerActivity)
        }
    }

    @Test fun episodeScanFindsDeletedFilesAndRestoresTheirOriginalHistoryInPlace() {
        val original = assets.getValue(1 to 3)
        val missing = assets.getValue(1 to 4)
        val restored = assets.getValue(1 to 5)
        val fixture = File("/sdcard/Download/ddplaytv-tmdb-fixture.mp4")
        runBlocking {
            addEpisode(0, 1)
            addEpisode(2, 1)
            val version = addEpisode(1, 3, alternate.id)
            addHistory(version, 3600, now - 20000)
            dao.putAsset(restored.copy(available = false))
        }
        detail { _, page ->
            val scan = page.findViewById<TextView>(R.id.scan_episodes)
            val count = page.findViewById<TextView>(R.id.episode_count)
            val hint = page.findViewById<TextView>(R.id.hint)
            val seasons = page.findViewById<android.widget.LinearLayout>(R.id.seasons)
            assertEquals("11 集可播 · 1 集缺失", count.text.toString())
            assertEquals(seasons.getChildAt(0).height, scan.height)
            screenshot("episode-scan-idle")
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            repeat(seasons.childCount) {
                if (page.currentFocus?.id != scan.id) send(KeyEvent.KEYCODE_DPAD_RIGHT)
            }
            await("Scan reachable from season row") { page.currentFocus?.id == scan.id }
            assertVisibleFocus(page)
            screenshot("episode-scan-focused")
            assertTrue(File(original.storagePath).delete())
            assertTrue(File(missing.storagePath).delete())
            assertTrue(runBlocking { dao.asset(original.assetId)!!.available })
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Directory check updates detail") {
                hint.text.contains("本次确认 2 个文件缺失") &&
                    hint.text.contains("1 个版本恢复") &&
                    count.text.toString() == "11 集可播 · 1 集缺失"
            }
            assertEquals(scan.id, page.currentFocus?.id)
            screenshot("episode-scan-result")
            runBlocking {
                assertFalse(dao.asset(original.assetId)!!.available)
                assertFalse(dao.asset(missing.assetId)!!.available)
                assertTrue(dao.asset(restored.assetId)!!.available)
                assertEquals(3, dao.bindingEpisodes(original.assetId).single().episodeNumber)
                assertEquals(8400L, db.getPlayHistoryDao().getPlayHistory(original.uniqueKey, library.id)?.videoPosition)
            }
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            await("Scan returns to the remembered episode") { list(page).hasFocus() && selectedKey(page) == "episode:1:3" }
            send(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals(scan.id, page.currentFocus?.id)
            fixture.copyTo(File(original.storagePath), overwrite = true)
            fixture.copyTo(File(missing.storagePath), overwrite = true)
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("The previous files and progress return") {
                hint.text.contains("2 个版本恢复") &&
                    count.text.toString() == "12 集可播" &&
                    page.findViewById<TextView>(R.id.resume_note).text.contains("42%")
            }
            assertEquals(scan.id, page.currentFocus?.id)
            assertTrue(runBlocking { dao.asset(original.assetId)!!.available })
        }
        ActivityScenario.launch(com.xyoye.user_component.ui.activities.metadata.MetadataSettingsActivity::class.java).use {
            await("The existing task page displays the series scan") {
                val root = instrumentation.uiAutomation.rootInActiveWindow
                root?.findAccessibilityNodeInfosByText("剧集快扫")?.isNotEmpty() == true
            }
            send(KeyEvent.KEYCODE_BACK)
        }
    }

    @Test fun episodeScanPlaysOnlyRemainingVersionWithoutAPicker() =
        withQueueSettings(PlayerType.TYPE_EXO_PLAYER, false) {
            val original = assets.getValue(1 to 3)
            val (extra, remaining) =
                runBlocking {
                    addEpisode(1, 3, suffix = "-extra") to addEpisode(1, 3, alternate.id).also { addHistory(it, 3600, now - 20000) }
                }
            detail { _, page ->
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                await("Last watched episode is focused") { list(page).hasFocus() && selectedKey(page) == "episode:1:3" }
                val adapter = list(page).adapter as MetadataEpisodeAdapter
                assertTrue(
                    adapter.currentList
                        .first { it.card.key == "episode:1:3" }
                        .card.subtitle
                        .contains("3 个版本")
                )
                send(KeyEvent.KEYCODE_DPAD_UP)
                assertEquals(R.id.scan_episodes, page.currentFocus?.id)
                assertTrue(File(original.storagePath).delete())
                assertTrue(File(extra.storagePath).delete())
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                await("Directory scan confirms both deletions") {
                    MetadataCoordinator.seriesScans.value[workId]?.let { !it.running && it.missing == 2 } == true &&
                        page.findViewById<TextView>(R.id.resume).text.toString() == "选择可用版本"
                }
                assertEquals("12 集可播", page.findViewById<TextView>(R.id.episode_count).text.toString())
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                await("Selected episode stays available without a version count") {
                    list(page).hasFocus() &&
                        selectedKey(page) == "episode:1:3" &&
                        !adapter.currentList
                            .first { it.card.key == "episode:1:3" }
                            .card.subtitle
                            .contains("版本")
                }
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(remaining, 3600)
                backTo(page)
                await("Back returns to the same episode") { list(page).hasFocus() && selectedKey(page) == "episode:1:3" }
            }
        }

    @Test fun openEpisodePickerFollowsConfirmedMissingFiles() {
        val versions =
            runBlocking {
                listOf(assets.getValue(1 to 3), addEpisode(1, 3, suffix = "-extra"), addEpisode(1, 3, alternate.id))
            }

        fun rowVisible(asset: MediaAsset) =
            instrumentation.uiAutomation.rootInActiveWindow
                ?.findAccessibilityNodeInfosByText(asset.fileName)
                ?.isNotEmpty() == true

        fun rowFocused(asset: MediaAsset) =
            instrumentation.uiAutomation.rootInActiveWindow
                ?.findFocus(android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT)
                ?.findAccessibilityNodeInfosByText(asset.fileName)
                ?.isNotEmpty() == true

        detail { _, page ->
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            await("Last watched episode is focused") { list(page).hasFocus() && selectedKey(page) == "episode:1:3" }
            val adapter = list(page).adapter as MetadataEpisodeAdapter
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Three versions displayed") { !page.hasWindowFocus() && versions.all(::rowVisible) }
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            val focused = versions.single(::rowFocused)
            val other = versions.first { it != focused }
            val remaining = versions.single { it != focused && it != other }

            runBlocking { dao.putAsset(other.copy(available = false, revision = other.revision + 1)) }
            await("Removing another version keeps focus on the same file") {
                !rowVisible(other) &&
                    rowVisible(remaining) &&
                    rowFocused(focused) &&
                    adapter.currentList
                        .first { it.card.key == "episode:1:3" }
                        .card.subtitle
                        .contains("2 个版本")
            }
            runBlocking { dao.putAsset(focused.copy(available = false, revision = focused.revision + 1)) }
            await("Removing the focused version moves focus to the surviving file") {
                !page.hasWindowFocus() && !rowVisible(focused) && rowFocused(remaining)
            }
            runBlocking { dao.putAsset(remaining.copy(available = false, revision = remaining.revision + 1)) }
            await("Losing every version closes the picker and focuses scan") {
                page.hasWindowFocus() &&
                    page.currentFocus?.id == R.id.scan_episodes &&
                    page.findViewById<TextView>(R.id.hint).text.contains("第 3 集文件缺失")
            }
        }
    }

    @Test fun missingHistoryOffersTheClickedEpisodeEvenWhenAnotherEpisodeIsNewer() {
        val missing = assets.getValue(1 to 3)
        val replacement =
            runBlocking {
                dao.putAsset(missing.copy(available = false))
                addHistory(assets.getValue(1 to 7), 5200, now)
                addEpisode(1, 3, alternate.id)
            }
        val clicked = runBlocking { checkNotNull(db.getPlayHistoryDao().getPlayHistory(missing.uniqueKey, missing.libraryId)) }
        ActivityScenario.launch(PlayHistoryActivity::class.java).use { scenario ->
            scenario.onActivity { ViewModelProvider(it)[PlayHistoryViewModel::class.java].openHistory(clicked) }
            await("Missing episode 3 stays selected instead of the more recent episode 7") {
                val page = ActivityHelper.instance.getTopActivity() as? MetadataDetailActivity ?: return@await false
                page.hasWindowFocus() &&
                    page.currentFocus?.id == R.id.resume &&
                    page.findViewById<TextView>(R.id.resume).text == "选择可用版本" &&
                    selectedKey(page) == "episode:1:3"
            }
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Only the alternative for episode 3 is offered") {
                instrumentation.uiAutomation.rootInActiveWindow
                    ?.findAccessibilityNodeInfosByText(replacement.fileName)
                    ?.isNotEmpty() ==
                    true
            }
            send(KeyEvent.KEYCODE_BACK)
            send(KeyEvent.KEYCODE_BACK)
            await("Back returns to history") { ActivityHelper.instance.getTopActivity() is PlayHistoryActivity }
        }
    }

    @Test fun media3CanResumeTheAvailableVersionAtItsOwnPosition() = alternateResume(PlayerType.TYPE_EXO_PLAYER)

    @Test fun mpvCanResumeTheAvailableVersionAtItsOwnPosition() = alternateResume(PlayerType.TYPE_MPV_PLAYER)

    private fun alternateResume(kernel: PlayerType) =
        withQueueSettings(kernel, false) {
            val version =
                runBlocking {
                    dao.putAsset(assets.getValue(1 to 3).copy(available = false))
                    addEpisode(1, 3, alternate.id).also { addHistory(it, 3600, now - 20000) }
                }
            detail { _, page ->
                assertEquals("选择可用版本", page.findViewById<TextView>(R.id.resume).text.toString())
                assertTrue(page.findViewById<TextView>(R.id.resume_note).text.contains("42%"))
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                await("Version dialog opens before playback") { !page.hasWindowFocus() }
                val root = instrumentation.uiAutomation.rootInActiveWindow
                assertTrue(root.findAccessibilityNodeInfosByText("18%").isNotEmpty())
                assertTrue(root.findAccessibilityNodeInfosByText("42%").isEmpty())
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(version, 3600)
                backTo(page)
                assertEquals(R.id.resume, page.currentFocus?.id)
            }
        }

    @Test fun emptyAndInvalidWorkRemainReachableWithoutFakeEpisodes() {
        runBlocking {
            assets.values.forEach { dao.putBinding(MediaBinding(it.assetId)) }
            db.getPlayHistoryDao().deleteByStorageId(library.id)
        }
        detail { _, page ->
            assertFalse(list(page).isShown)
            assertEquals(title, page.findViewById<TextView>(R.id.title).text.toString())
            assertEquals(R.id.browse, page.currentFocus?.id)
            screenshot("empty")
            send(KeyEvent.KEYCODE_BACK)
            await("Remote exits empty page") { page.isDestroyed }
        }
        detail(workId + 2) { _, page ->
            assertEquals("作品资料暂不可用", page.findViewById<TextView>(R.id.title).text)
            assertEquals(R.id.browse, page.currentFocus?.id)
            screenshot("invalid")
        }
    }

    @Test fun failedPlaybackRetainsProgressAndTriggerFocus() {
        val asset = assets.getValue(1 to 3)
        File(asset.storagePath).delete()
        detail { _, page ->
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Playback failure persists on detail", 15000) { page.hasWindowFocus() && page.findViewById<View>(R.id.hint).isShown }
            assertEquals(R.id.resume, page.currentFocus?.id)
            assertFalse(ActivityHelper.instance.getTopActivity() is PlayerActivity)
            assertEquals(8400L, runBlocking { db.getPlayHistoryDao().getPlayHistory(asset.uniqueKey, library.id)?.videoPosition })
            screenshot("playback-failure")
        }
    }

    @Test fun movieCardOpensFileVersionsAndReturnsToTheSameWork() {
        runBlocking {
            val movie = assets.getValue(1 to 3)
            val second = addEpisode(1, 3, alternate.id)
            dao.putWork(work().copy(mediaKind = "movie", tmdbId = workId + 1, title = "电影作品"))
            listOf(movie, second).forEach {
                dao.clearEpisodes(it.assetId)
                dao.putBinding(MediaBinding(it.assetId, "MATCHED", "movie", workId + 1, "MANUAL", true))
            }
        }
        ActivityScenario.launch(TvMainActivity::class.java).use { scenario ->
            lateinit var home: TvMainActivity
            scenario.onActivity { home = it }
            await("Movie history loaded") { home.hasWindowFocus() && homeCards(home).firstOrNull()?.key == "movie:${workId + 1}" }
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Movie detail") { ActivityHelper.instance.getTopActivity() is MetadataDetailActivity }
            val page = ActivityHelper.instance.getTopActivity() as MetadataDetailActivity
            await("Movie ready") { page.currentFocus?.id == R.id.resume }
            assertEquals("影片文件", page.findViewById<TextView>(R.id.episodes_title).text)
            assertEquals("2 个版本", page.findViewById<TextView>(R.id.episode_count).text)
            assertFalse(page.findViewById<View>(R.id.season_label).isShown)
            assertFalse(page.findViewById<View>(R.id.season_scroll).isShown)
            screenshot("movie")
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            send(KeyEvent.KEYCODE_DPAD_CENTER)
            await("Movie versions") { !page.hasWindowFocus() }
            assertTrue(
                instrumentation.uiAutomation.rootInActiveWindow
                    .findAccessibilityNodeInfosByText("尚未观看")
                    .isNotEmpty()
            )
            screenshot("movie-versions")
            send(KeyEvent.KEYCODE_BACK)
            await("Movie picker cancel") { page.hasWindowFocus() && list(page).hasFocus() }
            send(KeyEvent.KEYCODE_BACK)
            await("Movie card restored") { home.hasWindowFocus() && selectedHomeKey(home) == "movie:${workId + 1}" }
        }
    }

    @Test fun pendingDataShowsLoadingWithoutEmptyActionsOrPrematureFocus() {
        val scans = MetadataCoordinator.seriesScans
        MetadataCoordinator.startSeriesScan(workId, library.id)
        await("An earlier scan finished") { scans.value[workId]?.running == false }
        val scanSummary = requireNotNull(scans.value[workId]).summary
        val application = context.applicationContext as android.app.Application
        // Hold the state producer before STARTED, leaving the real UI at its initial data state.
        val holdData =
            object : android.app.Application.ActivityLifecycleCallbacks {
                override fun onActivityPostCreated(
                    activity: android.app.Activity,
                    state: android.os.Bundle?
                ) {
                    if (activity is MetadataDetailActivity) activity.getOwnerViewModel().viewModelScope.cancel()
                    if (activity is TvMainActivity) {
                        activity.supportFragmentManager.fragments.filterIsInstance<CinemaFragment>().forEach {
                            ViewModelProvider(it)[MetadataLibraryViewModel::class.java].viewModelScope.cancel()
                        }
                    }
                }

                override fun onActivityCreated(
                    activity: android.app.Activity,
                    state: android.os.Bundle?
                ) = Unit

                override fun onActivityStarted(activity: android.app.Activity) = Unit

                override fun onActivityResumed(activity: android.app.Activity) = Unit

                override fun onActivityPaused(activity: android.app.Activity) = Unit

                override fun onActivityStopped(activity: android.app.Activity) = Unit

                override fun onActivitySaveInstanceState(
                    activity: android.app.Activity,
                    state: android.os.Bundle
                ) = Unit

                override fun onActivityDestroyed(activity: android.app.Activity) = Unit
            }
        application.registerActivityLifecycleCallbacks(holdData)
        try {
            ActivityScenario
                .launch<MetadataDetailActivity>(
                    Intent(context, MetadataDetailActivity::class.java)
                        .putExtra("kind", "tv")
                        .putExtra("tmdbId", workId)
                ).use { scenario ->
                    screenshot("initial-detail")
                    scenario.onActivity { page ->
                        assertEquals("正在读取作品资料…", page.findViewById<TextView>(R.id.title).text)
                        assertFalse(page.findViewById<View>(R.id.resume).isEnabled)
                        assertFalse(page.findViewById<View>(R.id.browse).isShown)
                        assertFalse(page.findViewById<View>(R.id.correct).isShown)
                        assertFalse(page.findViewById<View>(R.id.scan_episodes).isShown)
                        assertFalse("Scan feedback must wait for the detail data", page.findViewById<View>(R.id.hint).isShown)
                        assertNull(page.currentFocus)
                    }
                }
            ActivityScenario.launch(TvMainActivity::class.java).use { scenario ->
                scenario.onActivity { page ->
                    assertEquals("正在读取观看足迹…", page.findViewById<TextView>(R.id.empty).text)
                    assertFalse(page.findViewById<View>(R.id.continue_watching).isShown)
                    assertFalse(page.findViewById<View>(R.id.hero_play).isEnabled)
                }
                screenshot("initial-home")
            }
        } finally {
            application.unregisterActivityLifecycleCallbacks(holdData)
        }
        detail { _, page ->
            assertEquals(R.id.resume, page.currentFocus?.id)
            assertEquals(scanSummary, page.findViewById<TextView>(R.id.hint).text.toString())
        }
    }

    @Test fun unidentifiedHistoryStillPlaysItsOwnFileAndEmptyHomeRestoresHeroFocus() {
        val old = PlayerConfig.getUsePlayerType()
        PlayerConfig.putUsePlayerType(PlayerType.TYPE_EXO_PLAYER.value)
        val asset = assets.getValue(1 to 3)
        runBlocking { dao.putBinding(MediaBinding(asset.assetId)) }
        try {
            ActivityScenario.launch(TvMainActivity::class.java).use { scenario ->
                lateinit var home: TvMainActivity
                scenario.onActivity { home = it }
                await("Unidentified file ready") {
                    home.hasWindowFocus() &&
                        homeCards(home).firstOrNull()?.key?.startsWith("history:") == true
                }
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                screenshot("home-unidentified")
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(asset, 8400, 1)
                exitPlayer()
                await("File returns to home") { home.hasWindowFocus() }
                runBlocking { db.getPlayHistoryDao().deleteByStorageId(library.id) }
                await("Real empty history") { homeCards(home).isEmpty() && home.findViewById<TextView>(R.id.empty).text.startsWith("从媒体库") }
                assertEquals(R.id.hero_play, home.currentFocus?.id)
                assertTrue(home.findViewById<View>(R.id.hero_play).isEnabled)
                screenshot("home-empty")
            }
        } finally {
            PlayerConfig.putUsePlayerType(old)
        }
    }

    @Test fun recognitionAndReorderingKeepTheFocusedHistoryCard() {
        val target = assets.getValue(1 to 3)
        runBlocking { dao.putBinding(MediaBinding(target.assetId)) }
        ActivityScenario.launch(TvMainActivity::class.java).use { scenario ->
            lateinit var page: TvMainActivity
            scenario.onActivity { page = it }
            await("Home history loaded") { homeCards(page).isNotEmpty() }
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            send(KeyEvent.KEYCODE_DPAD_DOWN)
            await("File history focused") { page.findViewById<DpadRecyclerView>(R.id.continue_watching).hasFocus() }
            assertTrue(selectedHomeKey(page).startsWith("history:"))
            runBlocking { dao.putBinding(MediaBinding(target.assetId, "MATCHED", "tv", workId, "MANUAL", true)) }
            await("Recognized card retains focus") {
                selectedHomeKey(page) == "tv:$workId" &&
                    page.findViewById<DpadRecyclerView>(R.id.continue_watching).hasFocus()
            }
            screenshot("home-recognized")
            runBlocking { addHistory(assets.getValue(1 to 4), 1000, now) }
            await("New episode uses same work key") { homeCards(page).firstOrNull()?.subtitle?.contains("第 4 集") == true }
            assertEquals("tv:$workId", selectedHomeKey(page))
        }
    }

    @Test fun media3HomepageDetailPlaybackAndLayeredBack() = playbackPath(PlayerType.TYPE_EXO_PLAYER)

    @Test fun mpvHomepageDetailPlaybackAndLayeredBack() = playbackPath(PlayerType.TYPE_MPV_PLAYER)

    @Test fun media3SeriesQueueCrossesSeasonsWithDpadAndRecreation() = crossSeasonQueue(PlayerType.TYPE_EXO_PLAYER)

    @Test fun mpvSeriesQueueCrossesSeasonsWithDpadAndRecreation() = crossSeasonQueue(PlayerType.TYPE_MPV_PLAYER)

    private fun crossSeasonQueue(kernel: PlayerType) =
        withQueueSettings(kernel, false) {
            val next = runBlocking { addEpisode(2, 1) }
            runBlocking {
                addEpisode(2, 2)
                addHistory(assets.getValue(1 to 12), 2000, now)
            }
            detail { _, page ->
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(assets.getValue(1 to 12), 2000, 14)
                openPlayerQueue()
                screenshot("queue-cross-season-${kernel.value}")
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(next, 0, 14)
                val before = ActivityHelper.instance.getTopActivity() as PlayerActivity
                instrumentation.runOnMainSync { before.recreate() }
                await("Recreated player") { ActivityHelper.instance.getTopActivity() !== before && before.isDestroyed }
                checkPlaying(next, 0, 14)
                instrumentation.runOnMainSync { assertEquals(12, playerView().getVideoSource().getGroupIndex()) }
                openPlayerQueue()
                screenshot("queue-recreated-${kernel.value}")
                send(KeyEvent.KEYCODE_BACK)
                exitPlayer()
                await("Queue playback returns to detail") { page.hasWindowFocus() }
                assertFalse(PlayerConfig.isAutoPlayNext())
            }
        }

    @Test fun media3MissingSourceChoiceCanCancelRecreateAndContinueOnTheChosenSource() = versionQueue(PlayerType.TYPE_EXO_PLAYER)

    @Test fun mpvMissingSourceChoiceCanCancelRecreateAndContinueOnTheChosenSource() = versionQueue(PlayerType.TYPE_MPV_PLAYER)

    private fun versionQueue(kernel: PlayerType) =
        withQueueSettings(kernel, false) {
            val next = runBlocking { addEpisode(2, 1, alternate.id) }
            val after = runBlocking { addEpisode(2, 2, alternate.id) }
            runBlocking { addHistory(assets.getValue(1 to 12), 2000, now) }
            detail { _, page ->
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(assets.getValue(1 to 12), 2000, 14)
                openPlayerQueue()
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                await("Alternative version prompt") { hasVersionPrompt() }
                instrumentation.runOnMainSync {
                    assertEquals(assets.getValue(1 to 12).uniqueKey, playerView().getVideoSource().getUniqueKey())
                    assertEquals(11, playerView().getVideoSource().getGroupIndex())
                    assertEquals(14, playerView().getVideoSource().getGroupSize())
                }
                screenshot("queue-choose-version-${kernel.value}")
                val focus =
                    instrumentation.uiAutomation.rootInActiveWindow.findFocus(
                        android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT
                    )
                assertTrue("Choice has visible DPAD focus", focus != null && focus.isVisibleToUser)
                send(KeyEvent.KEYCODE_BACK)
                await(
                    "Cancel returns to original playback"
                ) { (ActivityHelper.instance.getTopActivity() as PlayerActivity).hasWindowFocus() }
                checkPlaying(assets.getValue(1 to 12), 2000, 14)
                openPlayerQueue()
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                await("Choice reopened") { hasVersionPrompt() }
                val before = ActivityHelper.instance.getTopActivity() as PlayerActivity
                instrumentation.runOnMainSync { before.recreate() }
                await("Choice survives recreation") { ActivityHelper.instance.getTopActivity() !== before && hasVersionPrompt() }
                screenshot("queue-choice-recreated-${kernel.value}")
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(next, 0, 14)
                openPlayerQueue()
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(after, 0, 14)
                exitPlayer()
                await("Chosen source returns to detail") { page.hasWindowFocus() }
                assertFalse(PlayerConfig.isAutoPlayNext())
            }
        }

    @Test fun media3AutoNextSettingRemovesAndRestoresTheQueuedEpisode() =
        withQueueSettings(PlayerType.TYPE_EXO_PLAYER, true) {
            detail { _, page ->
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                val anchor = assets.getValue(1 to 3)
                checkPlaying(anchor, 8400)

                fun mediaCount(): Int {
                    val player = playerView()
                    val exo =
                        player.javaClass.methods
                            .single { it.name.startsWith("exoPlayerOrNull") }
                            .invoke(player)!!
                    return Class.forName("androidx.media3.common.Player").getMethod("getMediaItemCount").invoke(exo) as Int
                }
                await("Media3 has preloaded episode 4") { mediaCount() == 2 }
                send(KeyEvent.KEYCODE_MENU)
                await("Settings have focus") {
                    (ActivityHelper.instance.getTopActivity() as PlayerActivity)
                        .findViewById<View>(com.xyoye.player_component.R.id.setting_rv)
                        ?.hasFocus() == true
                }
                repeat(12) { send(KeyEvent.KEYCODE_DPAD_DOWN) }
                instrumentation.runOnMainSync {
                    val focused = (ActivityHelper.instance.getTopActivity() as PlayerActivity).currentFocus!!
                    assertEquals("顺序播放", focused.findViewById<TextView>(com.xyoye.player_component.R.id.tv_setting).text)
                }
                for (enabled in listOf(false, true, false)) {
                    send(KeyEvent.KEYCODE_DPAD_CENTER)
                    await("Setting changes the native queue immediately") {
                        PlayerConfig.isAutoPlayNext() == enabled && mediaCount() == (if (enabled) 2 else 1)
                    }
                }
                send(KeyEvent.KEYCODE_BACK)
                checkPlaying(anchor, 8400)
                backTo(page)
                assertFalse(PlayerConfig.isAutoPlayNext())
            }
        }

    @Test fun media3AutomaticallyCrossesTheSeasonBoundary() = automaticQueue(PlayerType.TYPE_EXO_PLAYER)

    @Test fun mpvAutomaticallyCrossesTheSeasonBoundary() = automaticQueue(PlayerType.TYPE_MPV_PLAYER)

    @Test fun fileBrowserStartsTheClickedVersionInTheEpisodeQueue() =
        withQueueSettings(PlayerType.TYPE_EXO_PLAYER, false) {
            val selected =
                runBlocking {
                    addEpisode(1, 3, suffix = "-1080p").also { dao.clearEpisodes(it.assetId) }
                }
            val intent = Intent(context, StorageFileActivity::class.java).putExtra("storageLibrary", library)
            ActivityScenario.launch<StorageFileActivity>(intent).use { scenario ->
                lateinit var browser: StorageFileActivity
                scenario.onActivity { browser = it }

                fun select(path: String) {
                    await("File browser can select $path") {
                        val fragment =
                            browser.supportFragmentManager.fragments
                                .filterIsInstance<StorageFileFragment>()
                                .lastOrNull { !it.isHidden }
                        val rows =
                            fragment?.view?.findViewById<DpadRecyclerView>(com.xyoye.storage_component.R.id.storage_file_rv)
                                ?: return@await false
                        val adapter = rows.adapter as? BaseAdapter ?: return@await false
                        val index = adapter.items.indexOfFirst { (it as? StorageFile)?.filePath() == path }
                        if (index < 0 || !browser.hasWindowFocus()) return@await false
                        rows.setSelectedPosition(index)
                        rows.requestFocus()
                    }
                    send(KeyEvent.KEYCODE_DPAD_CENTER)
                }

                select(directory.path)
                select(selected.storagePath)
                checkPlaying(selected, 0, 13)
                instrumentation.runOnMainSync {
                    val source = playerView().getVideoSource()
                    assertTrue(source.isDirectoryQueue())
                    assertNull(source.automaticNextSourceIndex())
                    assertEquals(selected.fileName, source.indexTitle(source.getGroupIndex()))
                }
                exitPlayer()
                await("Unidentified playback returns to its file browser") { browser.hasWindowFocus() }

                runBlocking { dao.putBindingEpisodes(listOf(MediaBindingEpisode(selected.assetId, 1, 3, 0))) }
                select(selected.storagePath)
                checkPlaying(selected, 0)
                instrumentation.runOnMainSync {
                    val source = playerView().getVideoSource()
                    assertFalse(source.isDirectoryQueue())
                    assertEquals(2, source.getGroupIndex())
                    assertEquals("第 1 季 · 第 3 集 · 舞台落幕之后", source.indexTitle(2))
                }
                exitPlayer()
                await("Episode playback returns to its file browser") { browser.hasWindowFocus() }
            }
        }

    @Test fun oneEpisodeCanSwitchVersionsWithDpadAndKeepEachFilesResumePosition() =
        withQueueSettings(PlayerType.TYPE_EXO_PLAYER, false) {
            val original = assets.getValue(1 to 3)
            val replacement =
                runBlocking {
                    assets.values.filter { it != original }.forEach { dao.clearEpisodes(it.assetId) }
                    val alternate = addEpisode(1, 3, suffix = "-alternate")
                    addHistory(alternate, 2800, now - 30000)
                    val episode = dao.episodes(workId, 1).single { it.episodeNumber == 3 }
                    dao.putEpisodes(listOf(episode.copy(title = "这一集很长的标题".repeat(20))))
                    alternate
                }
            detail { _, page ->
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(original, 8400, 1)
                openPlayerQueue()
                instrumentation.runOnMainSync {
                    val page = ActivityHelper.instance.getTopActivity() as PlayerActivity
                    val hint = page.findViewById<TextView>(com.xyoye.player_component.R.id.source_current)
                    assertTrue("Current row keeps a separate version action", hint.isShown && hint.text.contains("换版本"))
                    assertTrue("The action must fit", hint.layout.getEllipsisCount(0) == 0 && hint.lineCount == 1)
                }
                screenshot("single-episode-long-title")
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                await("The current episode opens its version picker") { hasVersionPrompt() }
                screenshot("single-episode-version-picker")
                send(KeyEvent.KEYCODE_BACK)
                await("Cancel returns focus to the episode row") {
                    (ActivityHelper.instance.getTopActivity() as PlayerActivity)
                        .findViewById<View>(com.xyoye.player_component.R.id.source_rv)
                        .hasFocus()
                }
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                await("The current episode picker reopens") { hasVersionPrompt() }

                fun versionFocused(file: MediaAsset): Boolean =
                    instrumentation.uiAutomation.rootInActiveWindow
                        ?.findFocus(android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT)
                        ?.findAccessibilityNodeInfosByText(file.fileName)
                        ?.isNotEmpty() == true
                await("A version has initial focus") { versionFocused(original) || versionFocused(replacement) }
                if (!versionFocused(replacement)) send(KeyEvent.KEYCODE_DPAD_DOWN)
                await("The alternate file is reachable by DPAD") { versionFocused(replacement) }
                val firstResume = AtomicLong(-1)
                instrumentation.runOnMainSync {
                    val player = playerView()
                    val previous = player.seekRequestedListener
                    player.seekRequestedListener = { position ->
                        if (player.getVideoSource().getUniqueKey() == replacement.uniqueKey) firstResume.compareAndSet(-1, position)
                        previous?.invoke(position)
                    }
                }
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(replacement, 0, 1)
                assertEquals("First seek must use the replacement file's own history", 2800L, firstResume.get())
                exitPlayer()
                await("Returns to the episode detail") { page.hasWindowFocus() }
            }
        }

    private fun automaticQueue(kernel: PlayerType) =
        withQueueSettings(kernel, true) {
            val (anchor, next) =
                runBlocking {
                    val selected = addEpisode(1, 12, suffix = "-1080p-h265")
                    addEpisode(2, 1, suffix = "-2160p-h264")
                    selected to addEpisode(2, 1, suffix = "-1080p-h265")
                }
            val retriever = android.media.MediaMetadataRetriever()
            val duration =
                try {
                    retriever.setDataSource(anchor.storagePath)
                    requireNotNull(retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)).toLong()
                } finally {
                    retriever.release()
                }
            val position = (duration - 8000).coerceAtLeast(0)
            runBlocking {
                val title = dao.episodes(workId, 2).single().copy(title = "新旅程")
                dao.putEpisodes(listOf(title))
                addHistory(anchor, position, now, duration)
            }
            detail { _, page ->
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(anchor, position, 13)
                checkPlaying(next, 0, 13)
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                await("Bottom controls receive DPAD focus after automatic playback") {
                    (ActivityHelper.instance.getTopActivity() as PlayerActivity)
                        .findViewById<View>(com.xyoye.player_component.R.id.play_iv)
                        .hasFocus()
                }
                instrumentation.runOnMainSync {
                    assertEquals(12, playerView().getVideoSource().getGroupIndex())
                    assertTrue(playerView().getVideoSource().canChooseCurrentVersion())
                    val playerPage = ActivityHelper.instance.getTopActivity() as PlayerActivity
                    val title = playerPage.findViewById<TextView>(com.xyoye.player_component.R.id.video_title_tv)
                    assertEquals("第 2 季 · 第 1 集 · 新旅程", title.text.toString())
                    val previous = playerPage.findViewById<View>(com.xyoye.player_component.R.id.iv_previous_source)
                    val nextButton = playerPage.findViewById<View>(com.xyoye.player_component.R.id.iv_next_source)
                    assertTrue(previous.isEnabled && previous.isFocusable)
                    assertFalse(nextButton.isEnabled || nextButton.isFocusable)
                    assertEquals(com.xyoye.player_component.R.id.video_list_iv, previous.nextFocusRightId)
                }
                send(KeyEvent.KEYCODE_DPAD_RIGHT)
                await("Previous episode is reachable") {
                    ActivityHelper.instance
                        .getTopActivity()
                        ?.currentFocus
                        ?.id == com.xyoye.player_component.R.id.iv_previous_source
                }
                screenshot("queue-auto-next-${kernel.value}")
                send(KeyEvent.KEYCODE_DPAD_RIGHT)
                await("DPAD skips the disabled next episode") {
                    ActivityHelper.instance
                        .getTopActivity()
                        ?.currentFocus
                        ?.id == com.xyoye.player_component.R.id.video_list_iv
                }
                exitPlayer()
                await("Automatic playback returns") { page.hasWindowFocus() }
                assertTrue(PlayerConfig.isAutoPlayNext())
            }
        }

    @Test fun mergedSpecialsHaveTheirOwnQueueAndPlayTheSharedFileOnce() =
        withQueueSettings(PlayerType.TYPE_EXO_PLAYER, false) {
            val merged = runBlocking { addEpisode(0, 1) }
            val next = runBlocking { addEpisode(0, 3) }
            runBlocking {
                dao.putBindingEpisodes(listOf(MediaBindingEpisode(merged.assetId, 0, 1, 0), MediaBindingEpisode(merged.assetId, 0, 2, 1)))
                addHistory(merged, 2000, now)
            }
            detail { _, page ->
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(merged, 2000, 2)
                openPlayerQueue()
                screenshot("queue-specials-merged")
                instrumentation.runOnMainSync {
                    assertTrue(playerView().getVideoSource().indexTitle(0).contains("合并集"))
                    assertTrue(playerView().getVideoSource().indexTitle(1).contains("特别篇"))
                }
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(next, 0, 2)
                instrumentation.runOnMainSync { assertFalse(playerView().getVideoSource().hasNextSource()) }
                exitPlayer()
                await("Special playback returns") { page.hasWindowFocus() }
            }
        }

    private fun withQueueSettings(
        kernel: PlayerType,
        autoNext: Boolean,
        block: () -> Unit
    ) {
        val oldKernel = PlayerConfig.getUsePlayerType()
        val oldAutoNext = PlayerConfig.isAutoPlayNext()
        PlayerConfig.putUsePlayerType(kernel.value)
        PlayerConfig.putAutoPlayNext(autoNext)
        try {
            block()
        } finally {
            PlayerConfig.putUsePlayerType(oldKernel)
            PlayerConfig.putAutoPlayNext(oldAutoNext)
        }
    }

    private fun playerView(): DanDanVideoPlayer =
        (ActivityHelper.instance.getTopActivity() as PlayerActivity)
            .findViewById<FrameLayout>(com.xyoye.player_component.R.id.player_container)
            .getChildAt(0) as DanDanVideoPlayer

    private fun openPlayerQueue() {
        send(KeyEvent.KEYCODE_DPAD_UP)
        var opened = false
        instrumentation.runOnMainSync {
            opened = (ActivityHelper.instance.getTopActivity() as PlayerActivity)
                .findViewById<View>(com.xyoye.player_component.R.id.source_rv)
                ?.hasFocus() == true
        }
        if (!opened) {
            send(KeyEvent.KEYCODE_BACK)
            send(KeyEvent.KEYCODE_DPAD_UP)
        }
        await("Queue has DPAD focus") {
            (ActivityHelper.instance.getTopActivity() as PlayerActivity)
                .findViewById<View>(com.xyoye.player_component.R.id.source_rv)
                .hasFocus()
        }
    }

    private fun hasVersionPrompt(): Boolean =
        instrumentation.uiAutomation.rootInActiveWindow
            ?.findAccessibilityNodeInfosByText("选择本集版本")
            ?.isNotEmpty() == true

    private fun playbackPath(kernel: PlayerType) {
        val old = PlayerConfig.getUsePlayerType()
        PlayerConfig.putUsePlayerType(kernel.value)
        runBlocking {
            val movie = addEpisode(1, 1, alternate.id)
            dao.clearEpisodes(movie.assetId)
            dao.putWork(work().copy(mediaKind = "movie", tmdbId = workId + 1, title = "另一部电影"))
            dao.putBinding(MediaBinding(movie.assetId, "MATCHED", "movie", workId + 1, "MANUAL", true))
            addHistory(movie, 2000, now)
        }
        try {
            ActivityScenario.launch(TvMainActivity::class.java).use { scenario ->
                lateinit var home: TvMainActivity
                scenario.onActivity { home = it }
                await("Two home work cards") { home.hasWindowFocus() && homeCards(home).size >= 2 }
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                send(KeyEvent.KEYCODE_DPAD_RIGHT)
                await("Non-first series card selected") { selectedHomeKey(home) == "tv:$workId" }
                screenshot("home-two-works")
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                await("Card opens work detail") { ActivityHelper.instance.getTopActivity() is MetadataDetailActivity }
                val page = ActivityHelper.instance.getTopActivity() as MetadataDetailActivity
                await("Ready to resume original episode") {
                    page.currentFocus?.id == R.id.resume &&
                        page.findViewById<TextView>(R.id.resume_note).text.contains("第 3 集")
                }
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(assets.getValue(1 to 3), 8400)
                backTo(page)
                assertEquals(R.id.resume, page.currentFocus?.id)
                send(KeyEvent.KEYCODE_DPAD_DOWN)
                send(KeyEvent.KEYCODE_DPAD_RIGHT)
                assertEquals("episode:1:4", selectedKey(page))
                send(KeyEvent.KEYCODE_DPAD_CENTER)
                checkPlaying(assets.getValue(1 to 4), 0)
                backTo(page)
                await("Return to episode four") { list(page).hasFocus() && selectedKey(page) == "episode:1:4" }
                send(KeyEvent.KEYCODE_BACK)
                await("Return to same series card after reorder") {
                    home.hasWindowFocus() &&
                        selectedHomeKey(home) == "tv:$workId" &&
                        home.findViewById<DpadRecyclerView>(R.id.continue_watching).hasFocus()
                }
                screenshot("home-return-${kernel.value}")
            }
        } finally {
            PlayerConfig.putUsePlayerType(old)
        }
    }

    private fun checkPlaying(
        asset: MediaAsset,
        position: Long,
        queueSize: Int = 12
    ) {
        await("Player ready at original file position", 25000) {
            val page = ActivityHelper.instance.getTopActivity() as? PlayerActivity ?: return@await false
            val player = page.findViewById<FrameLayout>(com.xyoye.player_component.R.id.player_container).getChildAt(0) as DanDanVideoPlayer
            page.hasWindowFocus() &&
                player.isPlaying() &&
                player.getVideoSource().getUniqueKey() == asset.uniqueKey &&
                player.getCurrentPosition() >= position - 2000
        }
        instrumentation.runOnMainSync {
            val page = ActivityHelper.instance.getTopActivity() as PlayerActivity
            val player = page.findViewById<FrameLayout>(com.xyoye.player_component.R.id.player_container).getChildAt(0) as DanDanVideoPlayer
            assertEquals("Playback retains its complete queue", queueSize, player.getVideoSource().getGroupSize())
        }
    }

    private fun backTo(page: MetadataDetailActivity) {
        exitPlayer()
        await("Player returns to detail") { page.hasWindowFocus() }
    }

    private fun exitPlayer() {
        val player = ActivityHelper.instance.getTopActivity() as PlayerActivity
        repeat(4) {
            var exiting = false
            instrumentation.runOnMainSync { exiting = player.isFinishing || player.isDestroyed }
            if (!exiting) {
                // Do not wait for player-rendering idleness between the two exit-confirm keys.
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                SystemClock.sleep(350)
            }
        }
        await("Player finishes") { player.isFinishing || player.isDestroyed }
    }

    private fun detail(
        id: Long = workId,
        block: (ActivityScenario<MetadataDetailActivity>, MetadataDetailActivity) -> Unit
    ) {
        ActivityScenario
            .launch<MetadataDetailActivity>(
                Intent(context, MetadataDetailActivity::class.java)
                    .putExtra("kind", "tv")
                    .putExtra("tmdbId", id)
                    .putExtra("historyId", Int.MAX_VALUE)
            ).use { scenario ->
                lateinit var page: MetadataDetailActivity
                scenario.onActivity { page = it }
                await("Detail data and focus ready") {
                    page.hasWindowFocus() &&
                        page.currentFocus?.isShown == true &&
                        page.findViewById<TextView>(R.id.detail_status).text != "正在读取作品资料…"
                }
                block(scenario, page)
            }
    }

    private suspend fun addEpisode(
        season: Int,
        number: Int,
        source: Int = library.id,
        suffix: String = ""
    ): MediaAsset {
        val video = File(directory, "$source-S${season}E$number$suffix.mp4")
        File("/sdcard/Download/ddplaytv-tmdb-fixture.mp4").copyTo(video, overwrite = true)
        db.getVideoDao().insert(
            VideoEntity(fileId = 0, filePath = video.path, folderPath = directory.path, fileLength = video.length(), videoDuration = 20000)
        )
        val raw =
            MediaAsset(
                libraryId = source,
                contentGeneration = 1,
                locatorKey = "path:${video.path}",
                uniqueKey = video.path.toMd5String(),
                storagePath = video.path,
                fileName = video.name,
                parentPath = directory.path,
                discoveredAt = now
            )
        val asset = raw.copy(assetId = dao.putAsset(raw))
        dao.putBinding(MediaBinding(asset.assetId, "MATCHED", "tv", workId, "MANUAL", true))
        dao.putBindingEpisodes(listOf(MediaBindingEpisode(asset.assetId, season, number, 0)))
        dao.putEpisodes(
            listOf(
                MetadataEpisode(
                    workId,
                    season,
                    number,
                    null,
                    if (season == 1 && number <= 3) listOf("自黑暗中浮现", "王都的工作", "舞台落幕之后")[number - 1] else "第 $number 集",
                    "",
                    "",
                    if (season == 1 && number <= 4) File(directory, "episode-$number.png").toURI().toString() else null
                )
            )
        )
        return asset
    }

    private suspend fun addHistory(
        asset: MediaAsset,
        position: Long,
        time: Long,
        duration: Long = 20000
    ) {
        db.getPlayHistoryDao().insert(
            PlayHistoryEntity(
                videoName = asset.fileName,
                url = asset.storagePath,
                mediaType = MediaType.LOCAL_STORAGE,
                videoPosition = position,
                videoDuration = duration,
                playTime = Date(time),
                uniqueKey = asset.uniqueKey,
                storagePath = asset.storagePath,
                storageId = asset.libraryId
            )
        )
    }

    private fun work() =
        MetadataWork(
            "tv",
            workId,
            title,
            title,
            "拥有最强前世的转生千金，第二人生也要大闹天下。在病弱的千金倪亚·利斯顿体内苏醒后，她决定以自己的方式，重新踏上这片未知的世界。",
            "2026",
            "动画 · 奇幻",
            0.0,
            File(directory, "poster.png").toURI().toString(),
            File(directory, "backdrop.png").toURI().toString(),
            "zh-CN",
            "",
            0,
            1
        )

    private fun list(page: MetadataDetailActivity) = page.findViewById<DpadRecyclerView>(R.id.files)

    private fun selectedKey(page: MetadataDetailActivity) =
        (list(page).adapter as MetadataEpisodeAdapter)
            .currentList
            .getOrNull(list(page).getSelectedPosition())
            ?.card
            ?.key

    private fun homeCards(page: TvMainActivity) =
        (page.findViewById<DpadRecyclerView>(R.id.continue_watching)?.adapter as? MetadataCardAdapter)?.currentList.orEmpty()

    private fun selectedHomeKey(page: TvMainActivity) =
        homeCards(page).getOrNull(page.findViewById<DpadRecyclerView>(R.id.continue_watching).getSelectedPosition())?.key.orEmpty()

    private fun assertVisibleFocus(page: MetadataDetailActivity) =
        instrumentation.runOnMainSync {
            val view = requireNotNull(page.currentFocus)
            val rect = Rect()
            assertTrue(view.getGlobalVisibleRect(rect))
            assertEquals("Focus width", view.width, rect.width())
            assertEquals("Focus height", view.height, rect.height())
        }

    private fun send(key: Int) {
        instrumentation.sendKeyDownUpSync(key)
        instrumentation.waitForIdleSync()
        SystemClock.sleep(100)
    }

    private fun screenshot(name: String) {
        instrumentation.waitForIdleSync()
        SystemClock.sleep(300)
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val frame = java.util.concurrent.CountDownLatch(1)
            instrumentation.runOnMainSync {
                val decor = requireNotNull(ActivityHelper.instance.getTopActivity()).window.decorView
                decor.viewTreeObserver.registerFrameCommitCallback { frame.countDown() }
                decor.invalidate()
            }
            assertTrue("Screenshot waits for a committed frame", frame.await(5, java.util.concurrent.TimeUnit.SECONDS))
        }
        instrumentation.runOnMainSync {
            val page = ActivityHelper.instance.getTopActivity() as? MetadataDetailActivity ?: return@runOnMainSync
            val geometry = org.json.JSONObject()
            geometry.put("density", page.resources.displayMetrics.density)
            geometry.put("fontScale", page.resources.configuration.fontScale)
            geometry.put("titleTextSize", page.findViewById<TextView>(R.id.title).textSize)
            geometry.put("titleLineHeight", page.findViewById<TextView>(R.id.title).lineHeight)
            geometry.put("scrollY", page.findViewById<View>(R.id.detail_scroll).scrollY)
            val views =
                linkedMapOf(
                    "title" to page.findViewById<View>(R.id.title),
                    "hero" to page.findViewById<View>(R.id.detail_hero),
                    "scrim" to page.findViewById<View>(R.id.backdrop_scrim),
                    "posterFrame" to page.findViewById<View>(R.id.poster_frame),
                    "poster" to page.findViewById<View>(R.id.poster),
                    "resume" to page.findViewById<View>(R.id.resume),
                    "shelfTitle" to page.findViewById<View>(R.id.episodes_title),
                    "scan" to page.findViewById<View>(R.id.scan_episodes)
                )
            list(page).children.forEach { card ->
                views["image-${list(page).getChildAdapterPosition(card)}"] = card.findViewById(R.id.card_image)
            }
            views.forEach { (key, view) ->
                val location = IntArray(2)
                view.getLocationOnScreen(location)
                geometry.put(key, org.json.JSONArray(listOf(location[0], location[1], view.width, view.height)))
            }
            geometry.put("posterLoaded", page.findViewById<android.widget.ImageView>(R.id.poster).drawable != null)
            geometry.put("posterVisible", page.findViewById<View>(R.id.poster_frame).isShown)
            File(directory, "$name.json").writeText(geometry.toString(2))
        }
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private fun await(
        label: String,
        timeout: Long = 10000,
        condition: () -> Boolean
    ) {
        val end = SystemClock.elapsedRealtime() + timeout
        while (SystemClock.elapsedRealtime() < end) {
            var ready = false
            instrumentation.runOnMainSync { ready = condition() }
            if (ready) return
            SystemClock.sleep(50)
        }
        screenshot("failure")
        instrumentation.runOnMainSync {
            val page = ActivityHelper.instance.getTopActivity()
            val focus = page?.currentFocus
            if (page is TvMainActivity) {
                android.util.Log.e(
                    "WatchHistoryTest",
                    "Home selection=${selectedHomeKey(
                        page
                    )} cards=${homeCards(page)} listFocus=${page.findViewById<DpadRecyclerView>(R.id.continue_watching)?.hasFocus()}"
                )
            }
            android.util.Log.e(
                "WatchHistoryTest",
                "$label: activity=$page focus=$focus window=${page?.hasWindowFocus()} status=${page?.findViewById<TextView>(
                    R.id.detail_status
                )?.text} title=${page?.findViewById<TextView>(R.id.title)?.text}"
            )
        }
        fail(label)
    }

    private companion object {
        // Scan summaries live for the process, so each test uses a different series.
        val nextWorkId = AtomicLong(991071L)
    }
}
