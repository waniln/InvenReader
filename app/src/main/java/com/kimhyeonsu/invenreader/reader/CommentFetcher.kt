package com.kimhyeonsu.invenreader.reader

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 설계서 5.6 "방법 A — 더보기 요청 직접 호출"의 실제 구현.
 * 첫 요청으로 베스트 댓글 + 최신 블록(titlenum 0)을 받고, lastBlock이 있으면
 * 남은 블록 전부를 titles="100|200|..." 한 번의 요청으로 채워서 받는다(실측 검증됨).
 */
class CommentFetcher(
    private val client: OkHttpClient = NetworkClient.shared,
) {
    suspend fun fetch(boardId: String, articleId: String): List<Comment> =
        withContext(Dispatchers.IO) {
            val first = CommentParser.parse(request(boardId, articleId, titles = null))

            val regular = if (first.lastBlock > 0) {
                val titles = (100..first.lastBlock step 100).joinToString("|")
                CommentParser.parse(request(boardId, articleId, titles = titles)).regular
            } else {
                first.regular
            }

            (first.best + regular).distinctBy { it.id }
        }

    private fun request(boardId: String, articleId: String, titles: String?): String {
        val formBuilder = FormBody.Builder()
            .add("act", "list")
            .add("out", "json")
            .add("comeidx", boardId)
            .add("articlecode", articleId)
            .add("sortorder", "date")
        if (titles != null) {
            formBuilder.add("titles", titles)
        }

        val httpRequest = Request.Builder()
            .url(COMMENT_ENDPOINT)
            .post(formBuilder.build())
            .build()

        client.newCall(httpRequest).execute().use { response ->
            return response.body?.string().orEmpty()
        }
    }

    companion object {
        private const val COMMENT_ENDPOINT = "https://www.inven.co.kr/common/board/comment.json.php"
    }
}
