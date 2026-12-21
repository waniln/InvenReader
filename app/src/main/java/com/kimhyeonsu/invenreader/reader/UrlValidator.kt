package com.kimhyeonsu.invenreader.reader

object UrlValidator {

    private val ARTICLE_URL_REGEX =
        Regex("""https?://(?:www\.|m\.)?inven\.co\.kr/board/([a-z0-9_]+)/(\d+)/(\d+)""")

    /**
     * 임의의 문자열(공유 텍스트 등)에서 첫 번째 인벤 게시글 URL을 찾아 정규화한다.
     * 찾지 못하면 null.
     */
    fun parse(input: String): InvenUrl? {
        val match = ARTICLE_URL_REGEX.find(input) ?: return null
        val (game, boardId, articleId) = match.destructured
        return InvenUrl(game = game, boardId = boardId, articleId = articleId)
    }
}
