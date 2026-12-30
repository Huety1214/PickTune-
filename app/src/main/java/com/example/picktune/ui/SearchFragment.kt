package com.example.picktune.ui

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ListView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.picktune.R
import com.example.picktune.api.ITunesApi
import okhttp3.Call

/** 搜尋:輸入歌名、歌手或專輯,呼叫 iTunes Search API。 */
class SearchFragment : Fragment(R.layout.fragment_search) {
    private var call: Call? = null
    private lateinit var input: EditText
    private lateinit var status: TextView
    private lateinit var adapter: TrackAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val activity = requireActivity() as MusicActivity
        input = view.findViewById(R.id.etSearch)
        status = view.findViewById(R.id.tvStatus)
        adapter = TrackAdapter { activity.showTrackMenu(it) }

        val list = view.findViewById<ListView>(R.id.listSearch)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ ->
            activity.playTracks(adapter.tracks, position)
        }
        view.findViewById<ImageButton>(R.id.btnSearch).setOnClickListener { search() }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) search()
            actionId == EditorInfo.IME_ACTION_SEARCH
        }
    }

    private fun search() {
        val term = input.text.toString().trim()
        if (term.isEmpty()) {
            requireContext().toast("請輸入關鍵字")
            return
        }
        hideKeyboard()
        call?.cancel() // 取消上一次搜尋,避免舊結果蓋掉新結果
        adapter.tracks = emptyList()
        showStatus("搜尋中…")
        call = ITunesApi.search(term, onSuccess = { tracks ->
            if (view != null) {
                adapter.tracks = tracks
                showStatus(if (tracks.isEmpty()) "找不到「$term」的歌曲" else null)
            }
        }, onError = { message ->
            if (view != null) showStatus(message)
        })
    }

    private fun showStatus(message: String?) {
        status.visibility = if (message == null) View.GONE else View.VISIBLE
        status.text = message
    }

    private fun hideKeyboard() {
        val manager = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        manager.hideSoftInputFromWindow(input.windowToken, 0)
        input.clearFocus()
    }

    override fun onDestroyView() {
        call?.cancel()
        super.onDestroyView()
    }
}
