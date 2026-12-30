package com.example.picktune.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.picktune.R
import com.example.picktune.data.MusicDatabase
import com.example.picktune.data.Playlist
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** 媒體庫:收藏、最近播放、自訂播放清單。 */
class LibraryFragment : Fragment(R.layout.fragment_library), Refreshable {
    private class Row(val icon: Int, val name: String, val count: Int, val playlistId: Long)

    private val adapter = RowAdapter()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val list = view.findViewById<ListView>(R.id.listLibrary)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ ->
            val row = adapter.rows[position]
            startActivity(TrackListActivity.intent(requireContext(), row.playlistId, row.name))
        }
        list.setOnItemLongClickListener { _, _, position, _ ->
            val row = adapter.rows[position]
            if (row.playlistId > 0) confirmDelete(row)
            row.playlistId > 0
        }
        view.findViewById<View>(R.id.btnCreate).setOnClickListener {
            (requireActivity() as MusicActivity).showCreatePlaylist { refresh() }
        }
    }

    private fun confirmDelete(row: Row) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("刪除「${row.name}」?")
            .setMessage("清單刪除後無法復原。")
            .setNegativeButton("取消", null)
            .setPositiveButton("刪除") { _, _ ->
                MusicDatabase.get(requireContext()).deletePlaylist(row.playlistId)
                refresh()
            }
            .show()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        if (!hidden) refresh()
    }

    override fun refresh() {
        if (view == null) return
        val db = MusicDatabase.get(requireContext())
        val fixed = listOf(
            Row(R.drawable.ic_favorite, "收藏的歌曲", db.favorites().size, TrackListActivity.FAVORITES),
            Row(R.drawable.ic_history, "最近播放", db.recents().size, TrackListActivity.RECENTS)
        )
        adapter.rows = fixed + db.playlists().map { p: Playlist ->
            Row(R.drawable.ic_playlist, p.name, p.count, p.id)
        }
        adapter.notifyDataSetChanged()
    }

    private class RowAdapter : BaseAdapter() {
        var rows: List<Row> = emptyList()

        override fun getCount() = rows.size
        override fun getItem(position: Int): Any = rows[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: LayoutInflater.from(parent.context)
                .inflate(R.layout.item_library, parent, false)
            val row = rows[position]
            view.findViewById<ImageView>(R.id.imgIcon).setImageResource(row.icon)
            view.findViewById<TextView>(R.id.tvName).text = row.name
            view.findViewById<TextView>(R.id.tvCount).text = "${row.count} 首歌"
            return view
        }
    }
}
