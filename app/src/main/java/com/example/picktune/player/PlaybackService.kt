package com.example.picktune.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.picktune.data.MusicDatabase
import com.example.picktune.model.Track
import com.example.picktune.ui.PlayerActivity
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * 背景播放服務。ExoPlayer 放在 Service 裡,離開畫面後音樂不會中斷;
 * MediaSessionService 會自動建立通知列與鎖定畫面的播放控制。
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val handler = Handler(Looper.getMainLooper())
    private val sleepTask = Runnable {
        sleepEndsAt = 0
        session?.player?.pause()
    }

    override fun onCreate() {
        super.onCreate()
        val audio = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audio, true) // 來電或其他 App 播放時自動暫停
            .setHandleAudioBecomingNoisy(true) // 拔掉耳機時自動暫停
            .setWakeMode(C.WAKE_MODE_NETWORK) // 螢幕關閉時仍能繼續串流
            .build()
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val track = mediaItem?.let { Track.fromMediaItem(it) } ?: return
                MusicDatabase.get(this@PlaybackService).addRecent(track)
            }
        })

        val openPlayer = PendingIntent.getActivity(
            this, 0, Intent(this, PlayerActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        session = MediaSession.Builder(this, player)
            .setCallback(SessionCallback())
            .setSessionActivity(openPlayer) // 點通知時開啟播放畫面
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_SLEEP) setSleepTimer(intent.getIntExtra(EXTRA_MINUTES, 0))
        return super.onStartCommand(intent, flags, startId)
    }

    /** 睡眠定時:時間到就暫停;minutes 為 0 代表取消。 */
    private fun setSleepTimer(minutes: Int) {
        handler.removeCallbacks(sleepTask)
        if (minutes <= 0) {
            sleepEndsAt = 0
            return
        }
        val delay = minutes * 60_000L
        sleepEndsAt = SystemClock.elapsedRealtime() + delay
        handler.postDelayed(sleepTask, delay)
    }

    /** 從最近使用的 App 滑掉時,如果沒有在播放就結束服務。 */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(sleepTask)
        sleepEndsAt = 0
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private class SessionCallback : MediaSession.Callback {
        /** 用 requestMetadata 裡的網址補回 uri,ExoPlayer 才知道要播什麼。 */
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val playable = mediaItems.map {
                it.buildUpon().setUri(it.requestMetadata.mediaUri).build()
            }.toMutableList()
            return Futures.immediateFuture(playable)
        }
    }

    companion object {
        private const val ACTION_SLEEP = "com.example.picktune.SLEEP"
        private const val EXTRA_MINUTES = "minutes"

        /** 睡眠定時結束的時間(elapsedRealtime),0 代表沒有設定。 */
        var sleepEndsAt = 0L
            private set

        fun startSleepTimer(context: Context, minutes: Int) {
            context.startService(
                Intent(context, PlaybackService::class.java)
                    .setAction(ACTION_SLEEP)
                    .putExtra(EXTRA_MINUTES, minutes)
            )
        }
    }
}
