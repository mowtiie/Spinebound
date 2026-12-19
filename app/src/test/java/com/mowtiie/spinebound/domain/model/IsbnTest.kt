package com.mowtiie.spinebound.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IsbnTest {
    @Test
    fun `an ISBN-13 is kept without its hyphens or spaces`() {
        assertEquals("9780306406157", Isbn.normalize("9780306406157"))
        assertEquals("9780306406157", Isbn.normalize(" 978-0-306-40615-7 "))
        assertEquals("9780306406157", Isbn.normalize("978 0 306 40615 7"))
    }

    @Test
    fun `an ISBN-10 is kept, and its check digit may be X`() {
        assertEquals("0306406152", Isbn.normalize("0-306-40615-2"))
        assertEquals("080442957X", Isbn.normalize("0-8044-2957-X"))
        assertEquals("080442957X", Isbn.normalize("0-8044-2957-x"))
    }

    @Test
    fun `the identifier of an EPUB may carry the urn prefix`() {
        assertEquals("9780306406157", Isbn.normalize("urn:isbn:9780306406157"))
    }

    @Test
    fun `a wrong check digit, a wrong length or another kind of identifier is not an ISBN`() {
        assertNull(Isbn.normalize("9780306406158"))
        assertNull(Isbn.normalize("0306406153"))
        assertNull(Isbn.normalize("978030640615"))
        assertNull(Isbn.normalize("urn:uuid:4f8a1b7c-0000-4000-8000-123456789abc"))
        assertNull(Isbn.normalize("123456789X123"))
        assertNull(Isbn.normalize("03064X6152"))
        assertNull(Isbn.normalize(""))
        assertNull(Isbn.normalize(null))
    }
}
