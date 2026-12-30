package com.example.picktune.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import com.example.picktune.R
import com.example.picktune.model.Track

/** ListView 的歌曲列表 Adapter。onMore:點右側「⋮」時呼叫。 */
class TrackAdapter(private val onMore: (Track) -> Unit) : BaseAdapter() {
    var tracks: List<Track> = emptyList()
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    override fun getCount() = tracks.size
    override fun getItem(position: Int) = tracks[position]
    override fun getItemId(position: Int) = tracks[position].id

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        // convertView 是滑出畫面、可以重複使用的列,配合 ViewHolder 讓捲動更順
        val view = convertView ?: LayoutInflater.from(parent.context)
            .inflate(R.layout.item_track, parent, false)
            .also { it.tag = Holder(it) }
        val holder = view.tag as Holder
        val track = tracks[position]
        holder.title.text = track.title
        holder.artist.text = track.artist
        holder.cover.loadCover(track.artworkUrl)
        holder.more.setOnClickListener { onMore(track) }
        return view
    }

    private class Holder(view: View) {
        val cover: ImageView = view.findViewById(R.id.imgCover)
        val title: TextView = view.findViewById(R.id.tvTitle)
        val artist: TextView = view.findViewById(R.id.tvArtist)
        val more: ImageButton = view.findViewById(R.id.btnMore)
    }
}
