package com.example.picktune.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.ListView
import android.widget.TextView
import com.example.picktune.R

/** 顯示收藏、最近播放或某個播放清單的所有歌曲。 */
class TrackListActivity : MusicActivity() {
    private val listId by lazy { intent.getLongExtra(EXTRA_ID, FAVORITES) }
    private lateinit var adapter: TrackAdapter
    private lateinit var count: TextView
    private lateinit var empty: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_track_list)
        findViewById<TextView>(R.id.tvListName).text = intent.getStringExtra(EXTRA_NAME)
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }
        count = findViewById(R.id.tvListCount)
        empty = findViewById(R.id.tvEmpty)

        adapter = TrackAdapter { track ->
            val remove: Pair<String, () -> Unit>? = if (listId > 0) {
                "從這個清單移除" to {
                    db.removeFromPlaylist(listId, track.id)
                    onLibraryChanged()
                }
            } else {
                null
            }
            showTrackMenu(track, remove)
        }
        val list = findViewById<ListView>(R.id.listTracks)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ -> play(position, false) }
        findViewById<Button>(R.id.btnPlayAll).setOnClickListener { play(0, false) }
        findViewById<Button>(R.id.btnShuffle).setOnClickListener {
            play(if (adapter.count == 0) 0 else (0 until adapter.count).random(), true)
        }
    }

    private fun play(index: Int, shuffle: Boolean) {
        if (adapter.count == 0) {
            toast("清單裡還沒有歌曲")
            return
        }
        playTracks(adapter.tracks, index, shuffle)
        startActivity(Intent(this, PlayerActivity::class.java))
    }

    override fun onResume() {
        super.onResume()
        onLibraryChanged()
    }

    override fun onLibraryChanged() {
        adapter.tracks = when (listId) {
            FAVORITES -> db.favorites()
            RECENTS -> db.recents()
            else -> db.playlistTracks(listId)
        }
        count.text = "${adapter.count} 首歌"
        empty.visibility = if (adapter.count == 0) View.VISIBLE else View.GONE
    }

    override fun onPlayerChanged() = Unit

    companion object {
        const val FAVORITES = -1L
        const val RECENTS = -2L
        private const val EXTRA_ID = "id"
        private const val EXTRA_NAME = "name"

        fun intent(context: Context, id: Long, name: String): Intent =
            Intent(context, TrackListActivity::class.java).putExtra(EXTRA_ID, id).putExtra(EXTRA_NAME, name)
    }
}
