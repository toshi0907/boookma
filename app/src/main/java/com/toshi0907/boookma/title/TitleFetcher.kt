package com.toshi0907.boookma.title

import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset

/** ページを取得してタイトルを返す。取得できない場合はnull(手入力してもらう)。 */
object TitleFetcher {
    private const val MAX_BYTES = 512 * 1024
    private const val TIMEOUT_MS = 10_000

    /** ブロッキングI/Oのため、呼び出し元がDispatchers.IO上で呼ぶ。 */
    fun fetch(url: String): String? = try {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = true
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) Boookma")
            connection.setRequestProperty("Accept", "text/html,application/xhtml+xml")
            if (connection.responseCode in 200..299) readTitle(connection) else null
        } finally {
            connection.disconnect()
        }
    } catch (e: Exception) {
        null
    }

    private fun readTitle(connection: HttpURLConnection): String? {
        val bytes = connection.inputStream.use { readLimited(it) }
        val headerCharset = connection.contentType
            ?.substringAfter("charset=", "")
            ?.trim()?.trim('"')?.takeIf { it.isNotEmpty() }
        val ascii = String(bytes, Charsets.ISO_8859_1)
        val charsetName = headerCharset ?: TitleParser.findCharset(ascii) ?: "UTF-8"
        val charset = runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
        return TitleParser.parse(String(bytes, charset))
    }

    private fun readLimited(input: java.io.InputStream): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (out.size() < MAX_BYTES) {
            val n = input.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }
}
