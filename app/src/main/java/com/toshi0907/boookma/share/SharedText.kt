package com.toshi0907.boookma.share

/**
 * 共有された文字列からURLと、タイトルの候補を取り出す。
 * ブラウザによっては「ページタイトル + 改行 + URL」のように、URL以外の文字列も一緒に送ってくる。
 */
object SharedText {
    data class Parsed(val url: String, val titleHint: String?)

    // URLに使える半角文字(RFC 3986の文字と%)だけを拾う。直後に続く日本語や全角スペースはURLに含めない
    private val URL_REGEX = Regex("""https?://[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]+""", RegexOption.IGNORE_CASE)

    // 文末に付きがちな句読点・括弧はURLの一部とみなさない
    private const val TRAILING_PUNCTUATION = ".,;:!?)]'"
    private const val QUERY_KEPT_PUNCTUATION = ";:!?"

    fun parse(text: String?, subject: String?): Parsed? {
        if (text.isNullOrBlank()) return null
        val match = URL_REGEX.find(text) ?: return null
        val url = trimTrailing(match.value)
        val rest = (text.removeRange(match.range)).trim()
        val titleHint = subject?.trim()?.takeIf { it.isNotEmpty() && it != url }
            ?: rest.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
        return Parsed(url, titleHint)
    }

    /**
     * 末尾の句読点を落とす。閉じ括弧は、URL内に対応する開き括弧がある場合(Wikipediaなど)は残す。
     * クエリやフラグメント(?や#より後)の中の「;」「:」「!」「?」は値の一部とみなして残す。
     * 「.」「,」は文末に付くことが多いため、クエリの中でも落とす。
     */
    private fun trimTrailing(url: String): String {
        val queryStart = url.indexOfFirst { it == '?' || it == '#' }
        val open = url.count { it == '(' }
        var close = url.count { it == ')' }
        var end = url.length
        while (end > 0) {
            val c = url[end - 1]
            if (c !in TRAILING_PUNCTUATION) break
            if (c in QUERY_KEPT_PUNCTUATION && queryStart in 0 until end - 1) break
            if (c == ')') {
                if (open >= close) break
                close--
            }
            end--
        }
        return url.substring(0, end)
    }
}
