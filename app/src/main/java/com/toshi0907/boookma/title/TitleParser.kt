package com.toshi0907.boookma.title

/** HTMLからページタイトルを取り出す。og:titleを優先し、無ければ<title>を使う。 */
object TitleParser {
    // <meta ...>を1つずつ取り出し、その中の属性を読む(値が別のタグにまたがって読まれないように)
    private val META_TAG_REGEX = Regex("""<meta\s[^>]*>""", RegexOption.IGNORE_CASE)
    // 値は開きと同じ引用符で閉じる(content="Don't"のように、もう一方の引用符を含めてよい)
    private val ATTRIBUTE_REGEX =
        Regex("""([a-zA-Z:_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>]+))""")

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
        val raw = findOgTitle(html)?.takeIf { it.isNotBlank() }
            ?: TITLE_REGEX.find(html)?.groupValues?.get(1)
            ?: return null
        return decodeEntities(raw).replace(WHITESPACE, " ").trim().takeIf { it.isNotEmpty() }
    }

    private val HEADER_CHARSET_REGEX =
        Regex("""(?:^|;)\s*charset\s*=\s*"?([^";\s]+)""", RegexOption.IGNORE_CASE)

    /** Content-Typeヘッダ(例: text/html; charset=Shift_JIS; foo=bar)から文字コード名を取り出す。 */
    fun findHeaderCharset(contentType: String): String? = HEADER_CHARSET_REGEX.find(contentType)?.groupValues?.get(1)

    /** HTMLの<meta charset>または<meta http-equiv content="...; charset=...">から文字コード名を探す。 */
    fun findCharset(head: String): String? = CHARSET_REGEX.find(head)?.groupValues?.get(1)

    private fun findOgTitle(html: String): String? = META_TAG_REGEX.findAll(html).firstNotNullOfOrNull { tag ->
        val attrs = ATTRIBUTE_REGEX.findAll(tag.value).associate { m ->
            val value = m.groups[2]?.value ?: m.groups[3]?.value ?: m.groups[4]?.value ?: ""
            m.groupValues[1].lowercase() to value
        }
        attrs["content"]?.takeIf { attrs["property"]?.lowercase() == "og:title" }
    }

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
