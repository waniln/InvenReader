package com.kimhyeonsu.invenreader.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * 설계서 6.1·6.2·6.3의 실제 구현. 상태 전이는 SentenceQueueController가 담당하고
 * 이 클래스는 android.speech.tts.TextToSpeech 호출만 책임진다.
 *
 * 문장을 하나 끝낼 때마다 반응해서 다음 문장을 speak()하면 엔진이 다음 문장을 새로
 * 준비하는 동안 체감되는 공백이 생긴다(실기기 테스트에서 문장 사이 간격이 2초 정도
 * 벌어지는 것으로 확인됨). 설계서 6.2항대로 남은 문장을 전부 QUEUE_ADD로 미리 큐에
 * 올려 두고, utteranceId를 문장 번호로 써서 onStart/onDone으로 진행 상황만 따라간다.
 *
 * pause()/resume()은 끊긴 지점(문장 번호)에서 다시 듣기를 보장한다 — 5단계에서
 * AudioFocus를 잃을 때(전화 수신 등) pause(), 되찾을 때 resume()만 연결하면 된다.
 */
class TtsPlayer(
    context: Context,
    private val onStateChanged: (SentenceQueueController.Phase, Int, String?) -> Unit = { _, _, _ -> },
    private val onInitResult: (InitResult) -> Unit = {},
) {
    enum class InitResult { SUCCESS, LANGUAGE_UNSUPPORTED, LANGUAGE_MISSING_DATA, ENGINE_FAILED }

    private val controller = SentenceQueueController()
    private var sentences: List<String> = emptyList()
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
                onInitResult(InitResult.ENGINE_FAILED)
                return@TextToSpeech
            }

            when (tts?.setLanguage(Locale.KOREAN)) {
                TextToSpeech.LANG_MISSING_DATA -> onInitResult(InitResult.LANGUAGE_MISSING_DATA)
                TextToSpeech.LANG_NOT_SUPPORTED -> onInitResult(InitResult.LANGUAGE_UNSUPPORTED)
                else -> {
                    tts?.setOnUtteranceProgressListener(progressListener)
                    onInitResult(InitResult.SUCCESS)
                }
            }
        }
    }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            val index = utteranceId?.toIntOrNull() ?: return
            controller.markCurrentIndex(index)
            notifyState()
        }

        override fun onDone(utteranceId: String?) {
            val index = utteranceId?.toIntOrNull() ?: return
            if (index == sentences.lastIndex) {
                controller.markPlaybackDone()
                notifyState()
            }
        }

        @Deprecated("Deprecated in Java", ReplaceWith("onDone(utteranceId)"))
        override fun onError(utteranceId: String?) {
            onDone(utteranceId)
        }
    }

    fun setSpeechRate(rate: Float) {
        tts?.setSpeechRate(rate)
    }

    fun setPitch(pitch: Float) {
        tts?.setPitch(pitch)
    }

    fun play(sentences: List<String>) {
        this.sentences = sentences
        controller.load(sentences)
        notifyState()
        enqueueFrom(controller.currentIndex)
    }

    fun pause() {
        tts?.stop()
        controller.pause()
        notifyState()
    }

    /** 일시정지했던 문장부터 다시 큐를 채운다 — 전화 끊김 등 재개 트리거는 호출부(5단계) 책임. */
    fun resume() {
        controller.resume()
        notifyState()
        enqueueFrom(controller.currentIndex)
    }

    fun stopPlayback() {
        tts?.stop()
        controller.stop()
        notifyState()
    }

    fun skipToNext() {
        tts?.stop()
        controller.next()
        notifyState()
        enqueueFrom(controller.currentIndex)
    }

    fun skipToPrevious() {
        tts?.stop()
        controller.previous()
        notifyState()
        enqueueFrom(controller.currentIndex)
    }

    fun seekTo(index: Int) {
        tts?.stop()
        controller.seekTo(index)
        notifyState()
        enqueueFrom(controller.currentIndex)
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
    }

    /** index부터 끝까지 전부 큐에 올린다. 첫 문장만 QUEUE_FLUSH로 기존 큐를 비우고 시작한다. */
    private fun enqueueFrom(index: Int) {
        if (index !in sentences.indices) return
        for (i in index until sentences.size) {
            val queueMode = if (i == index) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts?.speak(sentences[i], queueMode, null, i.toString())
        }
    }

    private fun notifyState() {
        onStateChanged(controller.phase, controller.currentIndex, controller.currentSentence)
    }
}
