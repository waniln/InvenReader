package com.kimhyeonsu.invenreader.reader

import com.kimhyeonsu.invenreader.tts.SentenceQueueController

data class ReaderSentence(
    val text: String,
    val kind: Kind,
) {
    enum class Kind { TITLE, BODY, COMMENT_INTRO, COMMENT, REPLY }
}

data class ReaderUiState(
    val urlInput: String = "",
    val status: Status = Status.Idle,
    val errorMessage: String? = null,
    val articleTitle: String = "",
    val sentences: List<ReaderSentence> = emptyList(),
    val currentIndex: Int = -1,
    val playbackPhase: SentenceQueueController.Phase = SentenceQueueController.Phase.IDLE,
    val firstCommentIndex: Int? = null,
) {
    enum class Status { Idle, Loading, Ready, Error }
}
