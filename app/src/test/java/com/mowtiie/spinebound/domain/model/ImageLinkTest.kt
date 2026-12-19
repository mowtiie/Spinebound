package com.mowtiie.spinebound.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageLinkTest {
    @Test
    fun `an https address with a host is a link, with its spaces around it let go`() {
        assertTrue(isImageLink("https://example.com/cover.jpg"))
        assertTrue(isImageLink("  HTTPS://example.com/a/b?c=d  "))
    }

    @Test
    fun `anything else is not`() {
        assertFalse(isImageLink(""))
        assertFalse(isImageLink("example.com/cover.jpg"))
        assertFalse(isImageLink("http://example.com/cover.jpg"))
        assertFalse(isImageLink("file:///sdcard/cover.jpg"))
        assertFalse(isImageLink("https://"))
        assertFalse(isImageLink("https://example.com/a b.jpg"))
        assertFalse(isImageLink("https:///cover.jpg"))
    }
}
