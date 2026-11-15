package com.xyoye.common_component.utils

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class SubtitleXmlTest {
    @Test
    fun acceptsOnlyBoundedTtmlRootsWithoutEntities() {
        for (text in listOf("<tt><body/></tt>", "<?xml version=\"1.0\"?><tt xmlns=\"http://www.w3.org/ns/ttml\"><body/></tt>")) {
            assertTrue(text, SubtitleXml.isTtml(text.byteInputStream()))
        }
        for (text in listOf(
            "<i><d>弹幕</d></i>",
            "<root/>",
            "<tt xmlns=\"urn:other\"/>",
            "<!DOCTYPE tt [<!ENTITY x SYSTEM 'file:///secret'>]><tt>&x;</tt>",
            " ".repeat(65536) + "<tt/>",
            "<tt"
        )) {
            assertFalse(text.take(80), SubtitleXml.isTtml(text.byteInputStream()))
        }
    }
}
