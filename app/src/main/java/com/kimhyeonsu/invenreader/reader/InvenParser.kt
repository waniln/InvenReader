package com.kimhyeonsu.invenreader.reader

import org.jsoup.Jsoup

/**
 * 선택자 우선순위는 설계서 5.3·10.2항 기준. v2부터 m.inven.co.kr을 기본으로 가져오므로
 * 모바일 선택자(#articleSubject, div.articleContent)를 먼저 시도하고, PC 선택자
 * (div.articleTitle h1, #powerbbsContent)는 예전 페이지·구조 변경 대비용으로 남겨둔다.
 * 갤러리형 게시판은 #articleSubject/div.articleTitle이 둘 다 없어 og:title로 대체된다.
 */
object InvenParser {

    fun parse(html: String): Article {
        val doc = Jsoup.parse(html)

        val title = doc.selectFirst("#articleSubject")?.text()
            ?: doc.selectFirst("div.articleTitle h1")?.text()
            ?: doc.selectFirst("meta[property=og:title]")?.attr("content")
            ?: ""

        val bodyElement = doc.selectFirst("div.articleContent")
            ?: doc.selectFirst("#powerbbsContent")

        return if (bodyElement != null) {
            Article(title = title, bodyHtml = bodyElement.html(), isFallbackBody = false)
        } else {
            val summary = doc.selectFirst("meta[property=og:description]")
                ?.attr("content")
                .orEmpty()
            Article(title = title, bodyHtml = summary, isFallbackBody = true)
        }
    }
}
