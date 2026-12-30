package com.example.picktune.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.picktune.R
import com.google.android.material.bottomnavigation.BottomNavigationView

/** 需要在顯示時重新讀取資料的 Fragment。 */
interface Refreshable {
    fun refresh()
}

/** 主畫面:四個分頁(Fragment)+ 底部迷你播放器。 */
class MainActivity : MusicActivity() {
    private lateinit var miniPlayer: View
    private lateinit var miniCover: ImageView
    private lateinit var miniTitle: TextView
    private lateinit var miniArtist: TextView
    private lateinit var miniPlay: ImageButton
    private var shownTrackId = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        miniPlayer = findViewById(R.id.miniPlayer)
        miniCover = findViewById(R.id.imgMiniCover)
        miniTitle = findViewById(R.id.tvMiniTitle)
        miniArtist = findViewById(R.id.tvMiniArtist)
        miniPlay = findViewById(R.id.btnMiniPlay)

        miniPlayer.setOnClickListener { startActivity(Intent(this, PlayerActivity::class.java)) }
        miniPlay.setOnClickListener {
            player?.let { if (it.isPlaying) it.pause() else it.play() }
        }
        findViewById<ImageButton>(R.id.btnMiniNext).setOnClickListener { player?.seekToNext() }

        findViewById<BottomNavigationView>(R.id.bottomNav).setOnItemSelectedListener {
            showTab(it.itemId)
            true
        }
        if (savedInstanceState == null) showTab(R.id.navHome)
    }

    /** 用 show / hide 切換分頁,切回來時搜尋結果和捲動位置都還在。 */
    private fun showTab(itemId: Int) {
        val tag = itemId.toString()
        val transaction = supportFragmentManager.beginTransaction()
        supportFragmentManager.fragments.forEach { if (it.tag != tag) transaction.hide(it) }
        val existing = supportFragmentManager.findFragmentByTag(tag)
        if (existing == null) {
            transaction.add(R.id.container, createTab(itemId), tag)
        } else {
            transaction.show(existing)
        }
        transaction.commit()
    }

    private fun createTab(itemId: Int): Fragment = when (itemId) {
        R.id.navSearch -> SearchFragment()
        R.id.navQuiz -> QuizFragment()
        R.id.navLibrary -> LibraryFragment()
        else -> HomeFragment()
    }

    override fun onPlayerChanged() {
        val track = currentTrack()
        miniPlayer.visibility = if (track == null) View.GONE else View.VISIBLE
        if (track == null) return
        if (track.id != shownTrackId) {
            shownTrackId = track.id
            miniTitle.text = track.title
            miniArtist.text = track.artist
            miniCover.loadCover(track.artworkUrl)
        }
        val playing = player?.isPlaying == true
        miniPlay.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        miniPlay.contentDescription = if (playing) "暫停" else "播放"
    }

    override fun onLibraryChanged() {
        supportFragmentManager.fragments.forEach { (it as? Refreshable)?.refresh() }
    }
}
