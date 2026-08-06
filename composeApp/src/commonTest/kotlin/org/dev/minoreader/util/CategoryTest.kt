package org.dev.minoreader.util

import kotlin.test.Test
import kotlin.test.assertEquals

class CategoryTest {

    @Test
    fun keepsCleanCategory() {
        assertEquals("Linux Kernel", sanitizeCategory("Linux Kernel"))
    }

    @Test
    fun stripsNewlineAndUrl() {
        assertEquals("Android", sanitizeCategory("Android\nhttps://feeds.feedburner.com/blogspot/hsDu"))
        assertEquals("Linux Kernel", sanitizeCategory("Linux Kernel\nhttps://a\nhttps://b"))
    }

    @Test
    fun handlesCarriageReturnsAndSpaces() {
        assertEquals("News", sanitizeCategory("  News  \r\nhttp://x"))
    }

    @Test
    fun blankBecomesGeneral() {
        assertEquals("General", sanitizeCategory(""))
        assertEquals("General", sanitizeCategory("   \n  "))
    }
}
