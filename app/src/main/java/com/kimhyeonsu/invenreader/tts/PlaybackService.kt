package com.kimhyeonsu.invenreader.tts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media.session.MediaButtonReceiver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * 설계서 6.4·7.3항의 실제 구현. TtsPlayer를 여기서 소유해서 화면이 꺼지거나
 * 액티비티가 없어져도(화면 끄고도 끝까지 재생) 재생이 계속되도록 한다.
 * ReaderViewModel은 bindService로 붙어서 명령만 보내고 상태만 구독한다.
 */
class PlaybackService : Service() {

    data class PlaybackSnapshot(
        val phase: SentenceQueueController.Phase = SentenceQueueController.Phase.IDLE,
        val currentIndex: Int = -1,
    )

    inner class LocalBinder : Binder() {
        fun getService(): PlaybackService = this@PlaybackService
    }

    private val binder = LocalBinder()
    private lateinit var ttsPlayer: TtsPlayer
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager

    private var audioFocusRequest: AudioFocusRequest? = null
    private var wasPlayingBeforeFocusLoss = false
    private var articleTitle: String = ""

    private val _state = MutableStateFlow(PlaybackSnapshot())
    val state: StateFlow<PlaybackSnapshot> = _state

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                pause()
            }
        }
    }

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                wasPlayingBeforeFocusLoss = false
                pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                wasPlayingBeforeFocusLoss = _state.value.phase == SentenceQueueController.Phase.PLAYING
                pause()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (wasPlayingBeforeFocusLoss) {
                    wasPlayingBeforeFocusLoss = false
                    resume()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        ttsPlayer = TtsPlayer(
            context = this,
            onStateChanged = { phase, index, _ ->
                _state.update { it.copy(phase = phase, currentIndex = index) }
                updateMediaSessionState(phase)
                if (phase == SentenceQueueController.Phase.DONE) {
                    stopForegroundPlayback()
                } else {
                    updateNotification(phase)
                }
            },
        )

        mediaSession = MediaSessionCompat(this, "InvenReaderPlayback").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = resume()
                override fun onPause() = pause()
                override fun onStop() = stopPlayback()
                override fun onSkipToNext() = next()
                override fun onSkipToPrevious() = previous()
            })
            isActive = true
        }

        ContextCompat.registerReceiver(
            this,
            becomingNoisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> resume()
            ACTION_PAUSE -> pause()
            ACTION_STOP -> stopPlayback()
            ACTION_NEXT -> next()
            ACTION_PREVIOUS -> previous()
            else -> MediaButtonReceiver.handleIntent(mediaSession, intent)
        }
        return START_NOT_STICKY
    }

    fun play(title: String, sentences: List<String>) {
        articleTitle = title
        requestAudioFocus()
        ttsPlayer.play(sentences)
        startForeground(NOTIFICATION_ID, buildNotification(SentenceQueueController.Phase.PLAYING))
    }

    fun pause() = ttsPlayer.pause()

    fun resume() {
        requestAudioFocus()
        ttsPlayer.resume()
    }

    fun stopPlayback() {
        ttsPlayer.stopPlayback()
        abandonAudioFocus()
        stopForegroundPlayback()
    }

    fun next() = ttsPlayer.skipToNext()

    fun previous() = ttsPlayer.skipToPrevious()

    fun seekTo(index: Int) = ttsPlayer.seekTo(index)

    private fun stopForegroundPlayback() {
        ContextCompat.getSystemService(this, NotificationManager::class.java)
            ?.cancel(NOTIFICATION_ID)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .build()
            audioFocusRequest = request
            audioManager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            )
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(audioFocusChangeListener)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "인벤 리더 재생",
                NotificationManager.IMPORTANCE_LOW,
            )
            ContextCompat.getSystemService(this, NotificationManager::class.java)
                ?.createNotificationChannel(channel)
        }
    }

    private fun updateMediaSessionState(phase: SentenceQueueController.Phase) {
        val state = when (phase) {
            SentenceQueueController.Phase.PLAYING -> PlaybackStateCompat.STATE_PLAYING
            SentenceQueueController.Phase.PAUSED -> PlaybackStateCompat.STATE_PAUSED
            SentenceQueueController.Phase.DONE -> PlaybackStateCompat.STATE_STOPPED
            SentenceQueueController.Phase.IDLE -> PlaybackStateCompat.STATE_NONE
        }
        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                        PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_STOP or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS,
                )
                .setState(state, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build(),
        )
    }

    private fun updateNotification(phase: SentenceQueueController.Phase) {
        ContextCompat.getSystemService(this, NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, buildNotification(phase))
    }

    private fun buildNotification(phase: SentenceQueueController.Phase): android.app.Notification {
        val isPlaying = phase == SentenceQueueController.Phase.PLAYING
        val playPauseAction = if (isPlaying) {
            NotificationCompat.Action(
                android.R.drawable.ic_media_pause,
                "일시정지",
                servicePendingIntent(ACTION_PAUSE),
            )
        } else {
            NotificationCompat.Action(
                android.R.drawable.ic_media_play,
                "재생",
                servicePendingIntent(ACTION_PLAY),
            )
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(articleTitle.ifBlank { "인벤 리더" })
            .setContentText(if (isPlaying) "재생 중" else "일시정지됨")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(isPlaying)
            .addAction(
                NotificationCompat.Action(
                    android.R.drawable.ic_media_previous,
                    "이전",
                    servicePendingIntent(ACTION_PREVIOUS),
                ),
            )
            .addAction(playPauseAction)
            .addAction(
                NotificationCompat.Action(
                    android.R.drawable.ic_media_next,
                    "다음",
                    servicePendingIntent(ACTION_NEXT),
                ),
            )
            .addAction(
                NotificationCompat.Action(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "정지",
                    servicePendingIntent(ACTION_STOP),
                ),
            )
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
            .build()
    }

    private fun servicePendingIntent(action: String): PendingIntent {
        val intent = Intent(this, PlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    override fun onDestroy() {
        unregisterReceiver(becomingNoisyReceiver)
        mediaSession.release()
        ttsPlayer.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "playback"
        private const val NOTIFICATION_ID = 1
        const val ACTION_PLAY = "com.kimhyeonsu.invenreader.action.PLAY"
        const val ACTION_PAUSE = "com.kimhyeonsu.invenreader.action.PAUSE"
        const val ACTION_STOP = "com.kimhyeonsu.invenreader.action.STOP"
        const val ACTION_NEXT = "com.kimhyeonsu.invenreader.action.NEXT"
        const val ACTION_PREVIOUS = "com.kimhyeonsu.invenreader.action.PREVIOUS"
    }
}
