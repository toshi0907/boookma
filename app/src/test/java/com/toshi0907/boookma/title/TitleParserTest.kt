package com.toshi0907.boookma.title

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TitleParserTest {
    @Test
    fun titleTag() {
        assertEquals("Hello World", TitleParser.parse("<html><head><title>\n  Hello\n World </title></head></html>"))
    }

    @Test
    fun ogTitleIsPreferred() {
        val html = """<head><title>サイト名 | 記事</title><meta property="og:title" content="記事"></head>"""
        assertEquals("記事", TitleParser.parse(html))
    }

    @Test
    fun ogTitleWithContentFirst() {
        val html = """<meta content='Content First' property='og:title' /><title>x</title>"""
        assertEquals("Content First", TitleParser.parse(html))
    }

    @Test
    fun entitiesAreDecoded() {
        assertEquals("A & B <C> \"D\" 'E' あ", TitleParser.parse("<title>A &amp; B &lt;C&gt; &quot;D&quot; &#39;E&#39; &#x3042;</title>"))
    }

    @Test
    fun missingTitle() {
        assertNull(TitleParser.parse("<html><body>no title</body></html>"))
        assertNull(TitleParser.parse("<title>   </title>"))
    }

    @Test
    fun charset() {
        assertEquals("Shift_JIS", TitleParser.findCharset("""<meta charset="Shift_JIS">"""))
        assertEquals("euc-jp", TitleParser.findCharset("""<meta http-equiv="Content-Type" content="text/html; charset=euc-jp">"""))
        assertNull(TitleParser.findCharset("<head></head>"))
    }

    @Test
    fun ogTitleWithApostrophe() {
        assertEquals("Don't Panic", TitleParser.parse("""<meta property="og:title" content="Don't Panic">"""))
        assertEquals("Say \"Hi\"", TitleParser.parse("""<meta property='og:title' content='Say "Hi"'>"""))
    }

    @Test
    fun entitiesAreDecodedOnlyOnce() {
        assertEquals("Use &lt;div&gt; tags", TitleParser.parse("<title>Use &amp;lt;div&amp;gt; tags</title>"))
        assertEquals("&unknown;", TitleParser.parse("<title>&unknown;</title>"))
    }

    @Test
    fun ogTitleIsNotReadAcrossTags() {
        val html = """<meta name="description" content="Summary"><meta content="Actual" property="og:title"><title>Fallback</title>"""
        assertEquals("Actual", TitleParser.parse(html))
        val noOg = """<meta name="description" content="Summary"><title>Fallback</title>"""
        assertEquals("Fallback", TitleParser.parse(noOg))
    }

    @Test
    fun headerCharset() {
        assertEquals("Shift_JIS", TitleParser.findHeaderCharset("text/html; charset=Shift_JIS; foo=bar"))
        assertEquals("UTF-8", TitleParser.findHeaderCharset("text/html; Charset=\"UTF-8\""))
        assertNull(TitleParser.findHeaderCharset("text/html"))
    }
}
