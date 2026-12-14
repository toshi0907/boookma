package com.toshi0907.boookma.title

/** HTMLからページタイトルを取り出す。og:titleを優先し、無ければ<title>を使う。 */
object TitleParser {
    private val OG_TITLE_REGEXES = listOf(
        // content="..."の中にもう一方の引用符(Don'tなど)が入ってもよいよう、開きと同じ引用符で閉じる
        Regex(
            """<meta\s[^>]*property\s*=\s*["']og:title["'][^>]*content\s*=\s*(["'])(.*?)\1""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        ),
        Regex(
            """<meta\s[^>]*content\s*=\s*(["'])(.*?)\1[^>]*property\s*=\s*["']og:title["']""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        ),
    )
    private val TITLE_REGEX =
        Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val CHARSET_REGEX =
        Regex("""<meta[^>]+charset\s*=\s*["']?([A-Za-z0-9_\-]+)""", RegexOption.IGNORE_CASE)
    private val WHITESPACE = Regex("""\s+""")
    private val ENTITY = Regex("""&(#[xX][0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);""")
    private val NAMED_ENTITIES = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
    )

    fun parse(html: String): String? {
        val raw = OG_TITLE_REGEXES.firstNotNullOfOrNull { it.find(html)?.groupValues?.get(2) }
            ?.takeIf { it.isNotBlank() }
            ?: TITLE_REGEX.find(html)?.groupValues?.get(1)
            ?: return null
        return decodeEntities(raw).replace(WHITESPACE, " ").trim().takeIf { it.isNotEmpty() }
    }

    /** HTMLの<meta charset>または<meta http-equiv content="...; charset=...">から文字コード名を探す。 */
    fun findCharset(head: String): String? = CHARSET_REGEX.find(head)?.groupValues?.get(1)

    /** 1回の走査でデコードする(&amp;lt; を < まで二重にデコードしないため)。 */
    private fun decodeEntities(text: String): String = ENTITY.replace(text) { m ->
        val body = m.groupValues[1]
        val decoded = if (body.startsWith("#")) {
            val code = if (body.length > 1 && (body[1] == 'x' || body[1] == 'X')) {
                body.substring(2).toIntOrNull(16)
            } else {
                body.substring(1).toIntOrNull()
            }
            code?.takeIf { Character.isValidCodePoint(it) }?.let { String(Character.toChars(it)) }
        } else {
            NAMED_ENTITIES[body.lowercase()]
        }
        decoded ?: m.value
    }
}
