package com.toshi0907.boookma.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedTextTest {
    @Test
    fun urlOnly() {
        val parsed = SharedText.parse("https://example.com/a?b=1", null)!!
        assertEquals("https://example.com/a?b=1", parsed.url)
        assertNull(parsed.titleHint)
    }

    @Test
    fun titleAndUrlOnSeparateLines() {
        val parsed = SharedText.parse("記事のタイトル\nhttps://example.com/post", null)!!
        assertEquals("https://example.com/post", parsed.url)
        assertEquals("記事のタイトル", parsed.titleHint)
    }

    @Test
    fun subjectIsPreferredAsTitle() {
        val parsed = SharedText.parse("見て https://example.com/x", "件名")!!
        assertEquals("https://example.com/x", parsed.url)
        assertEquals("件名", parsed.titleHint)
    }

    @Test
    fun trailingPunctuationIsRemoved() {
        assertEquals("https://example.com/x", SharedText.parse("ここ(https://example.com/x)。", null)!!.url)
        assertEquals("https://example.com/x", SharedText.parse("https://example.com/x.", null)!!.url)
    }

    @Test
    fun noUrl() {
        assertNull(SharedText.parse("URLのない文章", null))
        assertNull(SharedText.parse(null, "件名"))
    }

    @Test
    fun japaneseTextAfterUrlIsNotIncluded() {
        assertEquals("https://example.com/article", SharedText.parse("https://example.com/articleの記事です", null)!!.url)
        assertEquals("https://example.com/a", SharedText.parse("https://example.com/a\u3000次の文", null)!!.url)
    }

    @Test
    fun balancedParenthesesAreKept() {
        assertEquals(
            "https://en.wikipedia.org/wiki/Mercury_(planet)",
            SharedText.parse("https://en.wikipedia.org/wiki/Mercury_(planet)", null)!!.url,
        )
    }

    @Test
    fun percentEncodedUrl() {
        assertEquals("https://example.com/%E3%81%82?q=1&r=2", SharedText.parse("https://example.com/%E3%81%82?q=1&r=2", null)!!.url)
    }

    @Test
    fun punctuationInQueryIsKept() {
        assertEquals("https://example.com/?q=hello!", SharedText.parse("https://example.com/?q=hello!", null)!!.url)
        assertEquals("https://example.com/#top?", SharedText.parse("https://example.com/#top?", null)!!.url)
        assertEquals("https://example.com/?q=hello;", SharedText.parse("https://example.com/?q=hello;", null)!!.url)
        assertEquals("https://example.com/#a:", SharedText.parse("https://example.com/#a:", null)!!.url)
        assertEquals("https://example.com/?q=1", SharedText.parse("https://example.com/?q=1.", null)!!.url)
        assertEquals("https://example.com/?q=1", SharedText.parse("https://example.com/?q=1,", null)!!.url)
        assertEquals("https://example.com/a", SharedText.parse("https://example.com/a!", null)!!.url)
    }

    @Test
    fun manyClosingParenthesesAreTrimmedQuickly() {
        val text = "https://example.com/a" + ")".repeat(100_000)
        assertEquals("https://example.com/a", SharedText.parse(text, null)!!.url)
    }
}
