package com.kimhyeonsu.invenreader.reader

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** 설계서 5.2 규칙: 10초 타임아웃, 정직한 UA, 타임아웃 시 자동 1회 재시도. */
class ArticleFetcher(
    private val client: OkHttpClient = NetworkClient.shared,
) {
    suspend fun fetchHtml(url: String): String = withContext(Dispatchers.IO) {
        try {
            execute(url)
        } catch (e: IOException) {
            execute(url)
        }
    }

    private fun execute(url: String): String {
        val request = Request.Builder().url(url).build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            return response.body?.string() ?: throw IOException("Empty response body")
        }
    }
}
