package com.kimhyeonsu.invenreader.tts

/**
 * 설계서 6.3 상태표를 그대로 옮긴 순수 상태 머신.
 * TTS에는 일시정지가 없어서 pause()는 "지금 문장 번호만 기억"하고,
 * resume()은 그 번호의 문장을 처음부터 다시 말하게 한다(TtsPlayer가 실제 speak() 호출을 담당).
 * android.speech.tts 의존이 전혀 없어 JVM 단위 테스트로 전부 검증한다.
 */
class SentenceQueueController {

    enum class Phase { IDLE, PLAYING, PAUSED, DONE }

    var phase: Phase = Phase.IDLE
        private set
    var currentIndex: Int = 0
        private set
    private var sentences: List<String> = emptyList()

    val currentSentence: String?
        get() = sentences.getOrNull(currentIndex)

    val sentenceCount: Int
        get() = sentences.size

    /** 대기 -> 불러오는 중을 거쳐 호출됨: 0번 문장부터 바로 재생 상태로 들어간다. */
    fun load(newSentences: List<String>) {
        sentences = newSentences
        currentIndex = 0
        phase = if (sentences.isEmpty()) Phase.DONE else Phase.PLAYING
    }

    fun pause() {
        if (phase == Phase.PLAYING) {
            phase = Phase.PAUSED
        }
    }

    /** 일시정지 전 번호에서 재개한다(같은 문장을 처음부터 다시 재생). */
    fun resume() {
        if (phase == Phase.PAUSED) {
            phase = Phase.PLAYING
        }
    }

    fun stop() {
        phase = Phase.IDLE
        currentIndex = 0
    }

    fun next() {
        if (phase != Phase.PLAYING && phase != Phase.PAUSED) return
        if (currentIndex < sentences.lastIndex) {
            currentIndex += 1
        }
        phase = Phase.PLAYING
    }

    fun previous() {
        if (phase != Phase.PLAYING && phase != Phase.PAUSED) return
        if (currentIndex > 0) {
            currentIndex -= 1
        }
        phase = Phase.PLAYING
    }

    /** 본문/댓글 중 특정 문장을 눌러서 바로 그 지점부터 듣기 시작할 때 사용(F-14 등). */
    fun seekTo(index: Int) {
        if (sentences.isEmpty()) return
        currentIndex = index.coerceIn(0, sentences.lastIndex)
        phase = Phase.PLAYING
    }

    /**
     * TTS가 큐에서 실제로 그 번호의 문장을 말하기 시작했다고 알려줄 때 호출한다.
     * 문장을 미리 다 큐에 올려두고(QUEUE_ADD) 진행 상황만 따라가는 방식이라
     * 번호를 1씩 올리는 게 아니라 TTS가 알려준 번호를 그대로 반영한다.
     */
    fun markCurrentIndex(index: Int) {
        if (phase == Phase.PLAYING && index in sentences.indices) {
            currentIndex = index
        }
    }

    /** 큐에 올린 마지막 문장까지 재생이 끝났을 때 호출한다. */
    fun markPlaybackDone() {
        if (phase == Phase.PLAYING) {
            phase = Phase.DONE
        }
    }
}
