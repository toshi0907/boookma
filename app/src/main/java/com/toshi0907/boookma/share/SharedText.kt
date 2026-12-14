package com.toshi0907.boookma.share

/**
 * 共有された文字列からURLと、タイトルの候補を取り出す。
 * ブラウザによっては「ページタイトル + 改行 + URL」のように、URL以外の文字列も一緒に送ってくる。
 */
object SharedText {
    data class Parsed(val url: String, val titleHint: String?)

    private val URL_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

    // 文末に付きがちな句読点・括弧はURLの一部とみなさない
    private const val TRAILING_PUNCTUATION = ".,;:!?)]}>'\"、。」）"

    fun parse(text: String?, subject: String?): Parsed? {
        if (text.isNullOrBlank()) return null
        val match = URL_REGEX.find(text) ?: return null
        val url = match.value.trimEnd { it in TRAILING_PUNCTUATION }
        val rest = (text.removeRange(match.range)).trim()
        val titleHint = subject?.trim()?.takeIf { it.isNotEmpty() && it != url }
            ?: rest.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
        return Parsed(url, titleHint)
    }
}
