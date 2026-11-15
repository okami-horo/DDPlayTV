package com.xyoye.player.kernel.impl.media3

import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.extractor.text.subrip.SubripParser
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.Charset

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class SrtEncodingTest {
    @Test
    fun nativeParserDisplaysTheExactChineseTextForMaintainedEncodings() {
        val lines =
            listOf(
                "GBK" to "今天的天气很好，我们一起去公园散步。中文字幕测试，欢迎使用播放器。",
                "Big5" to "今天的天氣很好，我們一起去公園散步。中文字幕測試，歡迎使用播放器。"
            )
        for ((encoding, line) in lines + listOf("UTF-8" to lines[0].second, "UTF-16LE" to lines[0].second, "UTF-16BE" to lines[0].second)) {
            val source = "1\n00:00:00,000 --> 00:00:30,000\n$line\n\n"
            val bom =
                when (encoding) {
                    "UTF-16LE" -> byteArrayOf(0xFF.toByte(), 0xFE.toByte())
                    "UTF-16BE" -> byteArrayOf(0xFE.toByte(), 0xFF.toByte())
                    else -> byteArrayOf()
                }
            val input = bom + source.toByteArray(Charset.forName(encoding))
            val normalized = Media3ExternalSubtitle.normalizeSrt(input)
            val texts = mutableListOf<String>()
            SubripParser().parse(normalized, SubtitleParser.OutputOptions.allCues()) { cues ->
                texts.addAll(cues.cues.mapNotNull { it.text?.toString() })
            }
            assertEquals(encoding, listOf(line), texts)
            assertArrayEquals(source.toByteArray(Charsets.UTF_8), normalized)
        }
        val source = "1\n00:00:00,000 --> 00:00:01,000\n字幕\n\n".toByteArray()
        assertArrayEquals(source, Media3ExternalSubtitle.normalizeSrt(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + source))
    }

    @Test(expected = IllegalArgumentException::class)
    fun corruptBomTextFailsStrictly() {
        Media3ExternalSubtitle.normalizeSrt(byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 65))
    }

    @Test
    fun unknownEncodingAndNulAreRejected() {
        for (input in listOf(byteArrayOf(0x80.toByte()), "Subtitle\u0000".toByteArray())) {
            assertThrows(IllegalArgumentException::class.java) { Media3ExternalSubtitle.normalizeSrt(input) }
        }
    }

    @Test
    fun bothOriginalAndExpandedUtf8AreBounded() {
        val limit = 16 * 1024 * 1024
        assertThrows(IllegalArgumentException::class.java) { Media3ExternalSubtitle.normalizeSrt(ByteArray(limit + 1)) }
        val text = "中".repeat(limit / 3 + 1)
        val input = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)
        assertTrue(input.size < limit)
        assertThrows(IllegalArgumentException::class.java) { Media3ExternalSubtitle.normalizeSrt(input) }
    }
}
