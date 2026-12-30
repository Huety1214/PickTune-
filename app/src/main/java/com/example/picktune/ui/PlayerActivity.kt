package com.example.picktune.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import com.airbnb.lottie.LottieAnimationView
import com.example.picktune.R
import com.example.picktune.player.PlaybackService
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** 全螢幕播放畫面:進度條、上下首、隨機、循環、收藏、睡眠定時。 */
class PlayerActivity : MusicActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private var dragging = false
    private var shownTrackId = -1L

    private lateinit var cover: ImageView
    private lateinit var title: TextView
    private lateinit var artist: TextView
    private lateinit var seekBar: SeekBar
    private lateinit var elapsed: TextView
    private lateinit var duration: TextView
    private lateinit var playButton: ImageButton
    private lateinit var shuffleButton: ImageButton
    private lateinit var repeatButton: ImageButton
    private lateinit var favoriteButton: ImageButton
    private lateinit var sleepText: TextView
    private lateinit var equalizer: LottieAnimationView

    /** 每 0.5 秒更新一次進度。 */
    private val ticker = object : Runnable {
        override fun run() {
            updateProgress()
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)
        cover = findViewById(R.id.imgCover)
        title = findViewById(R.id.tvTitle)
        artist = findViewById(R.id.tvArtist)
        seekBar = findViewById(R.id.seekBar)
        elapsed = findViewById(R.id.tvElapsed)
        duration = findViewById(R.id.tvDuration)
        playButton = findViewById(R.id.btnPlay)
        shuffleButton = findViewById(R.id.btnShuffle)
        repeatButton = findViewById(R.id.btnRepeat)
        favoriteButton = findViewById(R.id.btnFavorite)
        sleepText = findViewById(R.id.tvSleep)
        equalizer = findViewById(R.id.lottieEqualizer)
        title.isSelected = true // 歌名太長時啟動跑馬燈

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.btnSleep).setOnClickListener { showSleepDialog() }
        findViewById<ImageButton>(R.id.btnMore).setOnClickListener {
            currentTrack()?.let { showTrackMenu(it) }
        }
        findViewById<ImageButton>(R.id.btnPrevious).setOnClickListener { player?.seekToPrevious() }
        findViewById<ImageButton>(R.id.btnNext).setOnClickListener { player?.seekToNext() }
        playButton.setOnClickListener { togglePlay() }
        favoriteButton.setOnClickListener { currentTrack()?.let { toggleFavorite(it) } }
        shuffleButton.setOnClickListener {
            player?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
        }
        repeatButton.setOnClickListener {
            // 不循環 → 全部循環 → 單曲循環 → 不循環
            player?.let {
                it.repeatMode = when (it.repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
            }
        }
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) elapsed.text = formatTime(progress.toLong())
            }

            override fun onStartTrackingTouch(bar: SeekBar) {
                dragging = true
            }

            override fun onStopTrackingTouch(bar: SeekBar) {
                dragging = false
                player?.seekTo(bar.progress.toLong())
            }
        })
    }

    private fun togglePlay() {
        val p = player ?: return
        when {
            p.isPlaying -> p.pause()
            p.playbackState == Player.STATE_ENDED -> {
                p.seekToDefaultPosition()
                p.play()
            }
            else -> {
                p.prepare() // 播放失敗過的話需要重新準備
                p.play()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        handler.post(ticker)
    }

    override fun onStop() {
        handler.removeCallbacks(ticker)
        super.onStop()
    }

    override fun onPlayerChanged() {
        val p = player ?: return
        val track = currentTrack()
        if (track != null && track.id != shownTrackId) {
            shownTrackId = track.id
            title.text = track.title
            artist.text = track.artist
            cover.loadCover(track.artworkUrl)
            updateFavorite()
        }
        playButton.setImageResource(if (p.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        playButton.contentDescription = if (p.isPlaying) "暫停" else "播放"
        // 等化器動畫跟著播放狀態動或停
        if (!p.isPlaying) equalizer.pauseAnimation() else if (!equalizer.isAnimating) equalizer.resumeAnimation()

        tint(shuffleButton, p.shuffleModeEnabled)
        tint(repeatButton, p.repeatMode != Player.REPEAT_MODE_OFF)
        repeatButton.setImageResource(
            if (p.repeatMode == Player.REPEAT_MODE_ONE) R.drawable.ic_repeat_one else R.drawable.ic_repeat
        )
        updateProgress()
    }

    override fun onLibraryChanged() = updateFavorite()

    private fun updateFavorite() {
        val favorite = currentTrack()?.let { db.isFavorite(it.id) } == true
        favoriteButton.setImageResource(if (favorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border)
        tint(favoriteButton, favorite)
    }

    private fun tint(button: ImageButton, active: Boolean) {
        button.setColorFilter(ContextCompat.getColor(this, if (active) R.color.accent else R.color.text))
    }

    private fun updateProgress() {
        val remaining = PlaybackService.sleepEndsAt - SystemClock.elapsedRealtime()
        sleepText.text = if (PlaybackService.sleepEndsAt > 0) "${formatTime(remaining)} 後停止" else ""

        val p = player ?: return
        val total = p.duration.coerceAtLeast(0) // 還沒載入時 duration 是負數
        seekBar.max = total.toInt()
        duration.text = formatTime(total)
        if (!dragging) {
            seekBar.progress = p.currentPosition.toInt()
            elapsed.text = formatTime(p.currentPosition)
        }
    }

    private fun showSleepDialog() {
        val minutes = intArrayOf(1, 5, 15, 30,45, 60, 0)
        val labels = minutes.map { if (it == 0) "關閉定時" else "$it 分鐘" }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle("睡眠定時")
            .setItems(labels) { _, which ->
                PlaybackService.startSleepTimer(this, minutes[which])
                toast(if (minutes[which] == 0) "已關閉睡眠定時" else "${labels[which]}後停止播放")
            }
            .show()
    }
}
