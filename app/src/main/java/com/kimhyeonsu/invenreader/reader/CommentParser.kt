package com.kimhyeonsu.invenreader.reader

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.jsoup.parser.Parser as HtmlEntityParser

/**
 * https://www.inven.co.kr/common/board/comment.json.php 응답 하나를 파싱한다.
 * 블록 단위 페이지네이션(lastBlock)과 추가 요청 조합은 CommentFetcher가 담당한다.
 */
object CommentParser {

    data class ParsedResponse(
        val lastBlock: Int,
        val best: List<Comment>,
        val regular: List<Comment>,
    )

    fun parse(responseJson: String): ParsedResponse {
        val root = JsonParser.parseString(responseJson).asJsonObject

        val best = root.getAsJsonObject("bestcomment")
            ?.getAsJsonArray("list")
            ?.map { it.asJsonObject.toComment(isBest = true) }
            .orEmpty()

        val regular = root.getAsJsonArray("commentlist")
            ?.flatMap { block -> block.asJsonObject.getAsJsonArray("list")?.toList().orEmpty() }
            ?.map { it.asJsonObject.toComment(isBest = false) }
            .orEmpty()

        val lastBlock = root.get("lastblock")
            ?.takeIf { !it.isJsonNull }
            ?.asInt ?: 0

        return ParsedResponse(lastBlock = lastBlock, best = best, regular = regular)
    }

    private fun JsonObject.toComment(isBest: Boolean): Comment {
        val attr = getAsJsonObject("__attr__")
        return Comment(
            id = attr.get("cmtidx").asLong,
            parentId = attr.get("cmtpidx").asLong,
            author = get("o_name").asString,
            date = get("o_date").asString,
            text = unescapeComment(get("o_comment").asString),
            isBest = isBest,
        )
    }

    // 줄바꿈 없는 공백 문자(코드값 0xA0). 소스 파일에 문자 그대로 적으면 도구 쪽 인코딩이
    // 깨지는 문제가 있어서 코드값으로 직접 만든다.
    private val NBSP: String = Char(0xA0).toString()

    // 인벤 댓글은 앤드 암프 엔비에스피 세미콜론 식으로 이중 인코딩된 엔티티가 섞여 온다.
    // 한 번만 풀면 엔비에스피 글자가 그대로 남아 TTS가 이상하게 읽으므로 두 번 풀고,
    // 남는 NBSP는 보통 공백으로 바꾼다.
    private fun unescapeComment(raw: String): String {
        val onceUnescaped = HtmlEntityParser.unescapeEntities(raw, false)
        val twiceUnescaped = HtmlEntityParser.unescapeEntities(onceUnescaped, false)
        return twiceUnescaped.replace(NBSP, " ")
    }
}
