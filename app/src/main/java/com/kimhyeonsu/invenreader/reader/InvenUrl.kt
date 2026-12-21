package com.kimhyeonsu.invenreader.reader

data class InvenUrl(
    val game: String,
    val boardId: String,
    val articleId: String,
) {
    /** v2부터 파싱 기준을 모바일(m.inven.co.kr)로 옮김 — 설계서 10.2항. */
    fun normalized(): String = "https://m.inven.co.kr/board/$game/$boardId/$articleId"
}
