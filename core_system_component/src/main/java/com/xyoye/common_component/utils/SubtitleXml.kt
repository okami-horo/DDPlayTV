package com.xyoye.common_component.utils

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

/** Extension-only XML candidates must have a bounded, entity-free TTML root. */
object SubtitleXml {
    fun isTtml(input: InputStream): Boolean =
        input.use {
            try {
                val prefix = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (prefix.size() < 64 * 1024) {
                    val read = it.read(buffer, 0, minOf(buffer.size, 64 * 1024 - prefix.size()))
                    if (read < 0) break
                    prefix.write(buffer, 0, read)
                }
                val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
                parser.setInput(ByteArrayInputStream(prefix.toByteArray()), null)
                while (true) {
                    when (parser.nextToken()) {
                        XmlPullParser.DOCDECL, XmlPullParser.END_DOCUMENT -> return false
                        XmlPullParser.START_TAG ->
                            return parser.name == "tt" &&
                                parser.namespace.orEmpty() in
                                setOf(
                                    "",
                                    "http://www.w3.org/ns/ttml",
                                    "http://www.w3.org/2006/10/ttaf1",
                                    "http://www.w3.org/2006/04/ttaf1"
                                )
                    }
                }
                @Suppress("UNREACHABLE_CODE")
                false
            } catch (_: XmlPullParserException) {
                false
            } catch (_: IOException) {
                false
            }
        }
}

/** Performs IO for XML candidates; callers must use a worker thread. */
fun isSubtitleFile(file: File): Boolean =
    isSubtitleFile(file.name) &&
        (
            !file.extension.equals("xml", true) ||
                try {
                    SubtitleXml.isTtml(file.inputStream())
                } catch (_: IOException) {
                    false
                }
        )
