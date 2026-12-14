package com.toshi0907.boookma.title

/** HTMLからページタイトルを取り出す。og:titleを優先し、無ければ<title>を使う。 */
object TitleParser {
    private val OG_TITLE_REGEXES = listOf(
        Regex(
            """<meta\s[^>]*property\s*=\s*["']og:title["'][^>]*content\s*=\s*["']([^"']*)["']""",
            RegexOption.IGNORE_CASE,
        ),
        Regex(
            """<meta\s[^>]*content\s*=\s*["']([^"']*)["'][^>]*property\s*=\s*["']og:title["']""",
            RegexOption.IGNORE_CASE,
        ),
    )
    private val TITLE_REGEX =
        Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val CHARSET_REGEX =
        Regex("""<meta[^>]+charset\s*=\s*["']?([A-Za-z0-9_\-]+)""", RegexOption.IGNORE_CASE)
    private val WHITESPACE = Regex("""\s+""")
    private val NUMERIC_ENTITY = Regex("""&#(x?)([0-9a-fA-F]+);""")
    private val NAMED_ENTITIES = mapOf(
        "&amp;" to "&", "&lt;" to "<", "&gt;" to ">", "&quot;" to "\"",
        "&#39;" to "'", "&apos;" to "'", "&nbsp;" to " ",
    )

    fun parse(html: String): String? {
        val raw = OG_TITLE_REGEXES.firstNotNullOfOrNull { it.find(html)?.groupValues?.get(1) }
            ?.takeIf { it.isNotBlank() }
            ?: TITLE_REGEX.find(html)?.groupValues?.get(1)
            ?: return null
        return decodeEntities(raw).replace(WHITESPACE, " ").trim().takeIf { it.isNotEmpty() }
    }

    /** HTMLの<meta charset>または<meta http-equiv content="...; charset=...">から文字コード名を探す。 */
    fun findCharset(head: String): String? = CHARSET_REGEX.find(head)?.groupValues?.get(1)

    private fun decodeEntities(text: String): String {
        var result = NUMERIC_ENTITY.replace(text) { m ->
            val code = m.groupValues[2].toIntOrNull(if (m.groupValues[1].isEmpty()) 10 else 16)
            if (code == null || !Character.isValidCodePoint(code)) m.value
            else String(Character.toChars(code))
        }
        NAMED_ENTITIES.forEach { (entity, value) -> result = result.replace(entity, value, ignoreCase = true) }
        return result
    }
}
