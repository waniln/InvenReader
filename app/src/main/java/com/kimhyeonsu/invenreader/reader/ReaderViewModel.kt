package com.kimhyeonsu.invenreader.reader

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kimhyeonsu.invenreader.settings.PronunciationEntry
import com.kimhyeonsu.invenreader.settings.SettingsRepository
import com.kimhyeonsu.invenreader.tts.PlaybackService
import com.kimhyeonsu.invenreader.tts.SentenceQueueController
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 설계서 3·6.2항의 흐름(URL 검증 → 글 가져오기 → 정제 → 댓글 → TTS 재생)을 그대로 묶는다.
 * 실제 재생은 PlaybackService(포그라운드 서비스)가 담당해서 화면이 꺼지거나
 * 이 ViewModel이 사라져도 재생은 계속된다 — 여기서는 명령만 보내고 상태만 구독한다.
 * 예외 종류별 안내 문구(설계서 8항 ReaderError)는 6단계에서 다듬을 예정이라 지금은
 * "불러오지 못했습니다" 수준의 최소 메시지만 둔다.
 */
class ReaderViewModel(application: Application) : AndroidViewModel(application) {

    private val articleFetcher = ArticleFetcher()
    private val commentFetcher = CommentFetcher()
    private val settingsRepository = SettingsRepository(application)

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState

    private var playbackService: PlaybackService? = null
    private var playbackStateJob: Job? = null
    private var pendingPlayback: Pair<String, List<String>>? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val service = (binder as PlaybackService.LocalBinder).getService()
            playbackService = service
            playbackStateJob = viewModelScope.launch {
                service.state.collect { snapshot ->
                    _uiState.update {
                        it.copy(playbackPhase = snapshot.phase, currentIndex = snapshot.currentIndex)
                    }
                }
            }
            pendingPlayback?.let { (title, sentences) ->
                service.play(title, sentences)
                pendingPlayback = null
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            playbackStateJob?.cancel()
            playbackService = null
        }
    }

    init {
        application.bindService(
            Intent(application, PlaybackService::class.java),
            serviceConnection,
            Context.BIND_AUTO_CREATE,
        )
    }

    fun onUrlInputChanged(value: String) {
        _uiState.update { it.copy(urlInput = value, errorMessage = null) }
    }

    fun onReadClick() {
        val invenUrl = UrlValidator.parse(_uiState.value.urlInput)
        if (invenUrl == null) {
            _uiState.update {
                it.copy(status = ReaderUiState.Status.Error, errorMessage = "인벤 게시글 주소가 아닙니다")
            }
            return
        }
        load(invenUrl)
    }

    /** 공유로 받은 텍스트에서 URL을 뽑아 바로 읽기 시작한다(설계서 7.3). */
    fun onSharedTextReceived(sharedText: String) {
        val invenUrl = UrlValidator.parse(sharedText)
        if (invenUrl == null) {
            _uiState.update {
                it.copy(
                    urlInput = sharedText,
                    status = ReaderUiState.Status.Error,
                    errorMessage = "인벤 게시글 주소가 아닙니다",
                )
            }
            return
        }
        _uiState.update { it.copy(urlInput = invenUrl.normalized()) }
        load(invenUrl)
    }

    /** 둘러보기(WebView) 화면에서 게시글을 감지해 [읽기]를 눌렀을 때 호출한다(설계서 10.3). */
    fun openArticle(invenUrl: InvenUrl) {
        _uiState.update { it.copy(urlInput = invenUrl.normalized()) }
        load(invenUrl)
    }

    private fun load(invenUrl: InvenUrl) {
        stop()
        _uiState.update {
            ReaderUiState(urlInput = it.urlInput, status = ReaderUiState.Status.Loading)
        }

        viewModelScope.launch {
            try {
                val dictionary = settingsRepository.pronunciationDictionary.first()
                val html = articleFetcher.fetchHtml(invenUrl.normalized())
                val article = InvenParser.parse(html)
                val cleanedBody = TextCleaner.applyPronunciation(TextCleaner.clean(article.bodyHtml), dictionary)
                val bodySentences = TextCleaner.splitSentences(cleanedBody)
                    .map { ReaderSentence(it, ReaderSentence.Kind.BODY) }

                val comments = runCatching {
                    commentFetcher.fetch(invenUrl.boardId, invenUrl.articleId)
                }.getOrDefault(emptyList())

                val sentences = assembleSentences(article.title, bodySentences, comments, dictionary)
                val firstCommentIndex = sentences
                    .indexOfFirst { it.kind == ReaderSentence.Kind.COMMENT_INTRO }
                    .takeIf { it >= 0 }

                _uiState.update {
                    it.copy(
                        status = ReaderUiState.Status.Ready,
                        articleTitle = article.title,
                        sentences = sentences,
                        firstCommentIndex = firstCommentIndex,
                    )
                }

                startPlayback(article.title, sentences.map { sentence -> sentence.text })
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(status = ReaderUiState.Status.Error, errorMessage = "글을 불러오지 못했습니다")
                }
            }
        }
    }

    private fun startPlayback(title: String, sentences: List<String>) {
        val context = getApplication<Application>()
        ContextCompat.startForegroundService(context, Intent(context, PlaybackService::class.java))

        val service = playbackService
        if (service != null) {
            service.play(title, sentences)
        } else {
            pendingPlayback = title to sentences
        }
    }

    private fun assembleSentences(
        title: String,
        bodySentences: List<ReaderSentence>,
        comments: List<Comment>,
        dictionary: List<PronunciationEntry>,
    ): List<ReaderSentence> = buildList {
        add(ReaderSentence(title, ReaderSentence.Kind.TITLE))
        addAll(bodySentences)

        if (comments.isNotEmpty()) {
            add(ReaderSentence("댓글 ${comments.size}개입니다", ReaderSentence.Kind.COMMENT_INTRO))
            for (comment in comments) {
                val kind = if (comment.isReply) ReaderSentence.Kind.REPLY else ReaderSentence.Kind.COMMENT
                val cleanedComment = TextCleaner.applyPronunciation(comment.text, dictionary)
                val pieces = TextCleaner.splitSentences(cleanedComment)
                pieces.forEachIndexed { index, piece ->
                    val text = if (index == 0 && comment.isReply) "답글. $piece" else piece
                    add(ReaderSentence(text, kind))
                }
            }
        }
    }

    fun togglePlayPause() {
        when (_uiState.value.playbackPhase) {
            SentenceQueueController.Phase.PLAYING -> playbackService?.pause()
            SentenceQueueController.Phase.PAUSED -> playbackService?.resume()
            else -> Unit
        }
    }

    fun stop() = playbackService?.stopPlayback()

    fun next() = playbackService?.next()

    fun previous() = playbackService?.previous()

    fun skipToComments() {
        _uiState.value.firstCommentIndex?.let { playbackService?.seekTo(it) }
    }

    fun seekToSentence(index: Int) {
        playbackService?.seekTo(index)
    }

    override fun onCleared() {
        getApplication<Application>().unbindService(serviceConnection)
        super.onCleared()
    }
}
