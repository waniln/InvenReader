package com.kimhyeonsu.invenreader.tts

import com.kimhyeonsu.invenreader.tts.SentenceQueueController.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SentenceQueueControllerTest {

    private val sentences = listOf("첫 문장", "둘째 문장", "셋째 문장")

    @Test
    fun `load하면 0번 문장부터 재생 상태가 된다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        assertEquals(Phase.PLAYING, controller.phase)
        assertEquals(0, controller.currentIndex)
        assertEquals("첫 문장", controller.currentSentence)
    }

    @Test
    fun `빈 문장 리스트를 load하면 바로 완료 상태가 된다`() {
        val controller = SentenceQueueController()
        controller.load(emptyList())
        assertEquals(Phase.DONE, controller.phase)
        assertNull(controller.currentSentence)
    }

    @Test
    fun `일시정지는 문장 번호를 그대로 기억한다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        controller.next()
        controller.pause()
        assertEquals(Phase.PAUSED, controller.phase)
        assertEquals(1, controller.currentIndex)
        assertEquals("둘째 문장", controller.currentSentence)
    }

    @Test
    fun `재생 중이 아닐 때 일시정지를 호출해도 아무 일도 없다`() {
        val controller = SentenceQueueController()
        controller.pause()
        assertEquals(Phase.IDLE, controller.phase)
    }

    @Test
    fun `일시정지했던 지점에서 다시 재생을 누르면 같은 문장부터 이어진다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        controller.next()
        controller.pause()
        controller.resume()
        assertEquals(Phase.PLAYING, controller.phase)
        assertEquals(1, controller.currentIndex)
        assertEquals("둘째 문장", controller.currentSentence)
    }

    @Test
    fun `일시정지 상태가 아니면 재생을 눌러도 무시된다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        controller.resume()
        assertEquals(Phase.PLAYING, controller.phase)
        assertEquals(0, controller.currentIndex)
    }

    @Test
    fun `정지하면 대기 상태로 돌아가고 문장 번호도 0으로 초기화된다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        controller.next()
        controller.stop()
        assertEquals(Phase.IDLE, controller.phase)
        assertEquals(0, controller.currentIndex)
    }

    @Test
    fun `다음 문장은 마지막에서 더 넘어가지 않는다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        controller.next()
        controller.next()
        controller.next()
        assertEquals(2, controller.currentIndex)
        assertEquals("셋째 문장", controller.currentSentence)
    }

    @Test
    fun `이전 문장은 0번 아래로 내려가지 않는다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        controller.previous()
        assertEquals(0, controller.currentIndex)
    }

    @Test
    fun `일시정지 중에도 이전 다음을 누르면 재생 상태로 바뀐다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        controller.pause()
        controller.next()
        assertEquals(Phase.PLAYING, controller.phase)
        assertEquals(1, controller.currentIndex)
    }

    @Test
    fun `seekTo는 범위를 벗어나면 안쪽으로 보정된다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        controller.seekTo(99)
        assertEquals(2, controller.currentIndex)
        assertEquals(Phase.PLAYING, controller.phase)

        controller.seekTo(-5)
        assertEquals(0, controller.currentIndex)
    }

    @Test
    fun `큐에 올린 마지막 문장까지 끝나면 완료 상태가 된다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        controller.seekTo(2)
        controller.markPlaybackDone()
        assertEquals(Phase.DONE, controller.phase)
    }

    @Test
    fun `TTS가 다음 문장을 시작하면 현재 번호가 그 번호로 갱신된다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        controller.markCurrentIndex(1)
        assertEquals(Phase.PLAYING, controller.phase)
        assertEquals(1, controller.currentIndex)
    }

    @Test
    fun `일시정지 중에는 완료 콜백이 와도 상태가 바뀌지 않는다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        controller.pause()
        controller.markPlaybackDone()
        assertEquals(Phase.PAUSED, controller.phase)
        assertEquals(0, controller.currentIndex)
    }

    @Test
    fun `일시정지 중에는 onStart 콜백이 와도 번호가 바뀌지 않는다`() {
        val controller = SentenceQueueController()
        controller.load(sentences)
        controller.pause()
        controller.markCurrentIndex(2)
        assertEquals(Phase.PAUSED, controller.phase)
        assertEquals(0, controller.currentIndex)
    }
}
