package com.example.picktune.api

import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.example.picktune.model.Track
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/**
 * 外部 API:Apple iTunes Search API(免費、不需要金鑰)。
 * GET https://itunes.apple.com/search?term=關鍵字&media=music&entity=song&country=TW&limit=30
 * 每首歌提供約 30 秒的試聽網址 previewUrl。
 */
object ITunesApi {
    // JSON 欄位名稱必須和 API 回傳的一樣,Gson 才能自動對應
    private class SearchResponse(val results: List<SongJson>?)
    private class SongJson(
        val trackId: Long?,
        val trackName: String?,
        val artistName: String?,
        val collectionName: String?,
        val artworkUrl100: String?,
        val previewUrl: String?
    )

    private val client = OkHttpClient()
    private val gson = Gson()
    private val mainHandler = Handler(Looper.getMainLooper())

    /** 查過的關鍵字直接用快取,避免超過 API 的呼叫頻率限制。只在主執行緒存取。 */
    private val cache = HashMap<String, List<Track>>()

    /**
     * 非同步搜尋,onSuccess / onError 都會在主執行緒執行,可以直接更新畫面。
     * 回傳的 Call 可用來取消請求;使用快取時回傳 null。
     */
    fun search(
        term: String,
        onSuccess: (List<Track>) -> Unit,
        onError: (String) -> Unit
    ): Call? {
        cache[term]?.let {
            onSuccess(it)
            return null
        }
        val url = Uri.parse("https://itunes.apple.com/search").buildUpon()
            .appendQueryParameter("term", term)
            .appendQueryParameter("media", "music")
            .appendQueryParameter("entity", "song")
            .appendQueryParameter("country", "TW")
            .appendQueryParameter("limit", "30")
            .build()
            .toString()

        val call = client.newCall(Request.Builder().url(url).build())
        // enqueue 會在背景執行緒連線,不會卡住畫面
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!call.isCanceled()) fail("網路連線失敗,請檢查網路")
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    if (!it.isSuccessful) {
                        fail("伺服器回應錯誤(${it.code})")
                        return
                    }
                    try {
                        val tracks = parse(it.body?.string().orEmpty())
                        mainHandler.post {
                            if (!call.isCanceled()) {
                                cache[term] = tracks
                                onSuccess(tracks)
                            }
                        }
                    } catch (e: IOException) {
                        if (!call.isCanceled()) fail("資料讀取失敗")
                    } catch (e: JsonSyntaxException) {
                        fail("資料格式錯誤")
                    }
                }
            }

            private fun fail(message: String) {
                mainHandler.post { onError(message) }
            }
        })
        return call
    }

    /** JSON → List<Track>,略過沒有試聽網址的歌。 */
    private fun parse(json: String): List<Track> {
        val songs = gson.fromJson(json, SearchResponse::class.java)?.results.orEmpty()
        return songs.mapNotNull { song ->
            val id = song.trackId ?: return@mapNotNull null
            val preview = song.previewUrl ?: return@mapNotNull null
            Track(
                id = id,
                title = song.trackName.orEmpty(),
                artist = song.artistName.orEmpty(),
                album = song.collectionName.orEmpty(),
                // API 只給 100x100 的封面,改網址就能拿到高解析度版本
                artworkUrl = song.artworkUrl100.orEmpty().replace("100x100", "600x600"),
                previewUrl = preview
            )
        }.distinctBy { it.id }
    }
}
