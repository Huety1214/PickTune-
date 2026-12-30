package com.example.picktune.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.picktune.R
import com.example.picktune.api.ITunesApi
import com.example.picktune.data.MusicDatabase
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import okhttp3.Call
import java.util.Calendar

/** 首頁:依時段問候、最近播放、情境分類推薦。 */
class HomeFragment : Fragment(R.layout.fragment_home), Refreshable {
    // 分類名稱 to 搜尋關鍵字
    private val categories = listOf(
        "華語流行" to "華語流行",
        "K-POP" to "kpop",
        "日系" to "jpop",
        "專注" to "lofi study",
        "運動" to "workout",
        "放鬆" to "acoustic chill",
        "派對" to "dance party",
        "爵士" to "jazz",
        "搖滾" to "rock"
    )
    private var call: Call? = null
    private lateinit var adapter: TrackAdapter
    private lateinit var recentTitle: View
    private lateinit var recentRow: LinearLayout
    private lateinit var status: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val activity = requireActivity() as MusicActivity
        val list = view.findViewById<ListView>(R.id.listHome)
        val header = layoutInflater.inflate(R.layout.header_home, list, false)
        list.addHeaderView(header, null, false)
        adapter = TrackAdapter { activity.showTrackMenu(it) }
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ ->
            // 列表最上方多了一個 header,所以位置要扣掉
            activity.playTracks(adapter.tracks, position - list.headerViewsCount)
        }

        recentTitle = header.findViewById(R.id.tvRecentTitle)
        recentRow = header.findViewById(R.id.rowRecent)
        status = header.findViewById(R.id.tvStatus)
        header.findViewById<TextView>(R.id.tvGreeting).text = greeting()

        val chips = header.findViewById<ChipGroup>(R.id.chipGroup)
        categories.forEachIndexed { index, (name, term) ->
            val chip = layoutInflater.inflate(R.layout.item_chip, chips, false) as Chip
            chip.id = View.generateViewId()
            chip.text = name
            chip.setOnClickListener { load(term) }
            chips.addView(chip)
            if (index == 0) chips.check(chip.id)
        }
        load(categories[0].second)
    }

    private fun greeting() = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "早安,來點音樂吧"
        in 12..17 -> "午安,想聽什麼?"
        else -> "晚安,放鬆一下"
    }

    private fun load(term: String) {
        call?.cancel()
        adapter.tracks = emptyList()
        showStatus("載入中…")
        call = ITunesApi.search(term, onSuccess = { tracks ->
            if (view != null) {
                adapter.tracks = tracks
                showStatus(if (tracks.isEmpty()) "目前沒有推薦歌曲" else null)
            }
        }, onError = { message ->
            if (view != null) showStatus("$message\n點一下重試") { load(term) }
        })
    }

    private fun showStatus(message: String?, onClick: (() -> Unit)? = null) {
        status.visibility = if (message == null) View.GONE else View.VISIBLE
        status.text = message
        status.setOnClickListener { onClick?.invoke() }
        status.isClickable = onClick != null
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        if (!hidden) refresh()
    }

    /** 重新讀取最近播放。 */
    override fun refresh() {
        if (view == null) return
        val activity = requireActivity() as MusicActivity
        val recents = MusicDatabase.get(activity).recents(10)
        recentTitle.visibility = if (recents.isEmpty()) View.GONE else View.VISIBLE
        recentRow.removeAllViews()
        recents.forEachIndexed { index, track ->
            val item = LayoutInflater.from(activity).inflate(R.layout.item_recent, recentRow, false)
            item.findViewById<ImageView>(R.id.imgCover).loadCover(track.artworkUrl)
            item.findViewById<TextView>(R.id.tvTitle).text = track.title
            item.setOnClickListener { activity.playTracks(recents, index) }
            recentRow.addView(item)
        }
    }

    override fun onDestroyView() {
        call?.cancel()
        super.onDestroyView()
    }
}
