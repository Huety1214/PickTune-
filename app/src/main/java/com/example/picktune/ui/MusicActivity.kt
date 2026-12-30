package com.example.picktune.ui

import android.content.ComponentName
import android.content.Intent
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.picktune.R
import com.example.picktune.data.MusicDatabase
import com.example.picktune.model.Track
import com.example.picktune.player.PlaybackService
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.common.util.concurrent.ListenableFuture

/**
 * 所有需要控制音樂的 Activity 的父類別。
 * onStart 時連上 PlaybackService,onStop 時中斷連線,音樂本身在 Service 繼續播放。
 */
abstract class MusicActivity : AppCompatActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null

    /** 連線完成前為 null。 */
    protected var player: MediaController? = null
        private set

    protected val db by lazy { MusicDatabase.get(this) }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = onPlayerChanged()

        override fun onPlayerError(error: PlaybackException) = toast("這首歌無法播放,請檢查網路")
    }

    /** 播放狀態改變(換歌、暫停、切換模式…)時呼叫,子類別在這裡更新畫面。 */
    protected abstract fun onPlayerChanged()

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            // 連線完成前畫面就關閉的話,future 已被釋放,不再處理
            if (controllerFuture === future) {
                player = runCatching { future.get() }.getOrNull()?.also { it.addListener(listener) }
                onPlayerChanged()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        player?.removeListener(listener)
        player = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onStop()
    }

    fun currentTrack(): Track? = player?.currentMediaItem?.let { Track.fromMediaItem(it) }

    fun playTracks(tracks: List<Track>, index: Int, shuffle: Boolean = false) {
        val p = player ?: return toast("播放器準備中,請稍後再試")
        if (index !in tracks.indices) return
        p.shuffleModeEnabled = shuffle
        p.setMediaItems(tracks.map { it.toMediaItem() }, index, 0L)
        p.prepare()
        p.play()
    }

    fun pauseMusic() {
        player?.pause()
    }

    /** 歌曲的「⋮」選單。extra 可以再加一個額外選項(例如從清單移除)。 */
    fun showTrackMenu(track: Track, extra: Pair<String, () -> Unit>? = null) {
        val favoriteLabel = if (db.isFavorite(track.id)) "取消收藏" else "加入收藏"
        val actions = mutableListOf<Pair<String, () -> Unit>>(
            favoriteLabel to { toggleFavorite(track) },
            "加入播放清單" to { showPlaylistPicker(track) },
            "加入待播佇列" to { addToQueue(track) },
            "分享" to { share(track) }
        )
        extra?.let { actions.add(it) }
        MaterialAlertDialogBuilder(this)
            .setTitle(track.title)
            .setItems(actions.map { it.first }.toTypedArray()) { _, which -> actions[which].second() }
            .show()
    }

    fun toggleFavorite(track: Track) {
        val added = db.toggleFavorite(track)
        toast(if (added) "已加入收藏" else "已取消收藏")
        onLibraryChanged()
    }

    /** 收藏或播放清單內容改變時呼叫,需要更新列表的畫面可以覆寫。 */
    protected open fun onLibraryChanged() = Unit

    private fun addToQueue(track: Track) {
        val p = player ?: return toast("播放器準備中,請稍後再試")
        if (p.mediaItemCount == 0) {
            playTracks(listOf(track), 0)
        } else {
            p.addMediaItem(track.toMediaItem())
            toast("已加入待播佇列")
        }
    }

    private fun share(track: Track) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "我正在聽 ${track.artist} 的《${track.title}》\n${track.previewUrl}")
        startActivity(Intent.createChooser(send, "分享歌曲"))
    }

    private fun showPlaylistPicker(track: Track) {
        val playlists = db.playlists()
        val names = listOf("+ 新增播放清單") + playlists.map { it.name }
        MaterialAlertDialogBuilder(this)
            .setTitle("加入播放清單")
            .setItems(names.toTypedArray()) { _, which ->
                if (which == 0) {
                    showCreatePlaylist { id -> addTo(id, track) }
                } else {
                    addTo(playlists[which - 1].id, track)
                }
            }
            .show()
    }

    private fun addTo(playlistId: Long, track: Track) {
        val added = db.addToPlaylist(playlistId, track)
        toast(if (added) "已加入播放清單" else "這首歌已經在清單裡了")
        onLibraryChanged()
    }

    fun showCreatePlaylist(onCreated: (Long) -> Unit) {
        val view = layoutInflater.inflate(R.layout.dialog_playlist, null)
        val input = view.findViewById<EditText>(R.id.etName)
        MaterialAlertDialogBuilder(this)
            .setTitle("新增播放清單")
            .setView(view)
            .setNegativeButton("取消", null)
            .setPositiveButton("建立") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isEmpty()) toast("請輸入清單名稱") else onCreated(db.createPlaylist(name))
            }
            .show()
    }
}
