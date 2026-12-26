package com.adrian.ayatoclock

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

val MOTTO_PROVIDERS = listOf(
    "内置格言 (离线)",
    "一言 (中文)",
    "今日诗词 (中文)",
    "ZenQuotes (English)",
    "自定义",
    "收藏"
)

suspend fun fetchMotto(provider: Int): Pair<String, String>? = withContext(Dispatchers.IO) {
    try {
        when (provider) {
            1 -> {
                val j = JSONObject(httpGet("https://v1.hitokoto.cn/?c=d&c=i&c=k&encode=json"))
                val author = j.optString("from_who").ifBlank { j.optString("from") }
                j.optString("hitokoto") to author
            }
            2 -> {
                val j = JSONObject(httpGet("https://v1.jinrishici.com/all.json"))
                val author = listOf(j.optString("author"), j.optString("origin"))
                    .filter { it.isNotBlank() }.joinToString(" · ")
                j.optString("content") to author
            }
            3 -> {
                val arr = JSONArray(httpGet("https://zenquotes.io/api/random"))
                val j = arr.getJSONObject(0)
                j.optString("q") to j.optString("a")
            }
            else -> null
        }?.takeIf { it.first.isNotBlank() }
    } catch (e: Exception) {
        null
    }
}

private fun httpGet(url: String): String {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 8000
    conn.readTimeout = 8000
    conn.setRequestProperty("User-Agent", "AyatoClock/2.1 (Android)")
    return conn.inputStream.bufferedReader().use { it.readText() }
}
