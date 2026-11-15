package com.xyoye.common_component.utils.subtitle

import com.tencent.mmkv.MMKV
import com.xyoye.common_component.utils.isSubtitleFile
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, shadows = [SubtitleDiscoveryTest.SubtitlePreferences::class])
class SubtitleDiscoveryTest {
    @Test
    fun episodeNumberRequiresABasenameBoundary() {
        for (wrong in listOf("Episode10.srt", "Episode100.srt")) {
            assertNull(SubtitleFinder.preferred(listOf(wrong), "Episode1.mkv") { it })
        }
        for (suffix in listOf(".chs", "_zh", "-zh", " [zh]", "[zh]", "(zh)")) {
            val name = "Episode1$suffix.srt"
            assertEquals(name, SubtitleFinder.preferred(listOf(name), "Episode1.mkv") { it })
        }
    }

    @Test
    fun maintainedFormatsAreDiscoverable() {
        for (extension in listOf("ass", "ssa", "srt", "vtt", "ttml", "dfxp", "scc", "stl", "xml")) {
            assertTrue(extension, isSubtitleFile("Episode1.$extension"))
        }
    }

    @Test
    fun languagePriorityAndStableOrderApplyAfterTheEpisodeBoundary() {
        val names =
            listOf("Episode10.chs.srt", "Episode1.eng.srt", "Episode1.chs.vtt", "Episode1.cht.srt", "Episode1.chs.srt", "Episode1.srt")
        assertEquals(
            listOf("Episode1.chs.vtt", "Episode1.chs.srt", "Episode1.cht.srt", "Episode1.eng.srt", "Episode1.srt"),
            SubtitleFinder.candidates(names, "Episode1.mkv") { it }
        )
    }

    @Implements(value = MMKV::class, isInAndroidSdk = false)
    class SubtitlePreferences {
        @Implementation fun getString(
            key: String,
            defaultValue: String?
        ): String? = if (key == "key_subtitle_priority") "chs,cht,eng" else defaultValue

        @Implementation fun getBoolean(
            key: String,
            defaultValue: Boolean
        ): Boolean = if (key == "key_auto_load_same_name_subtitle") false else defaultValue

        companion object {
            @JvmStatic @Implementation
            fun defaultMMKV(): MMKV = Shadow.newInstanceOf(MMKV::class.java)
        }
    }
}
