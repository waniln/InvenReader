package com.kimhyeonsu.invenreader.reader

data class Article(
    val title: String,
    val bodyHtml: String,
    val isFallbackBody: Boolean,
)
