package com.kimhyeonsu.invenreader.reader

data class Comment(
    val id: Long,
    val parentId: Long,
    val author: String,
    val date: String,
    val text: String,
    val isBest: Boolean,
) {
    val isReply: Boolean get() = id != parentId
}
