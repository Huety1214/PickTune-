package com.example.picktune.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.picktune.model.Track

data class Playlist(val id: Long, val name: String, val count: Int)

/**
 * SQLite 資料庫。歌曲資料只存在 tracks 一份,
 * 收藏、最近播放、播放清單都只記錄 track_id,查詢時再 JOIN。
 */
class MusicDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context, "picktune.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE tracks(id INTEGER PRIMARY KEY, title TEXT NOT NULL, artist TEXT NOT NULL, " +
                "album TEXT NOT NULL, artwork TEXT NOT NULL, preview TEXT NOT NULL)"
        )
        db.execSQL("CREATE TABLE favorites(track_id INTEGER PRIMARY KEY, time INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE recents(track_id INTEGER PRIMARY KEY, time INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE playlists(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL)")
        db.execSQL(
            "CREATE TABLE playlist_tracks(playlist_id INTEGER NOT NULL, track_id INTEGER NOT NULL, " +
                "time INTEGER NOT NULL, PRIMARY KEY(playlist_id, track_id))"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    // ---------- 收藏 ----------

    fun isFavorite(trackId: Long): Boolean =
        readableDatabase.rawQuery(
            "SELECT 1 FROM favorites WHERE track_id = ?", arrayOf(trackId.toString())
        ).use { it.moveToFirst() }

    /** 切換收藏狀態,回傳切換後是否為收藏。 */
    fun toggleFavorite(track: Track): Boolean {
        if (isFavorite(track.id)) {
            writableDatabase.delete("favorites", "track_id = ?", arrayOf(track.id.toString()))
            return false
        }
        saveTrack(track)
        writableDatabase.insert("favorites", null, link(track.id))
        return true
    }

    fun favorites(): List<Track> = queryTracks(
        "SELECT t.* FROM tracks t JOIN favorites f ON t.id = f.track_id ORDER BY f.time DESC"
    )

    // ---------- 最近播放 ----------

    fun addRecent(track: Track) {
        saveTrack(track)
        // REPLACE:同一首歌重播時只更新時間,不會重複出現
        writableDatabase.insertWithOnConflict(
            "recents", null, link(track.id), SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun recents(limit: Int = 50): List<Track> = queryTracks(
        "SELECT t.* FROM tracks t JOIN recents r ON t.id = r.track_id ORDER BY r.time DESC LIMIT $limit"
    )

    // ---------- 播放清單 ----------

    fun createPlaylist(name: String): Long =
        writableDatabase.insert("playlists", null, ContentValues().apply { put("name", name) })

    fun deletePlaylist(id: Long) {
        val args = arrayOf(id.toString())
        writableDatabase.delete("playlist_tracks", "playlist_id = ?", args)
        writableDatabase.delete("playlists", "id = ?", args)
    }

    fun playlists(): List<Playlist> = readableDatabase.rawQuery(
        "SELECT p.id, p.name, COUNT(pt.track_id) FROM playlists p " +
            "LEFT JOIN playlist_tracks pt ON p.id = pt.playlist_id GROUP BY p.id ORDER BY p.id DESC",
        null
    ).use { c ->
        val list = mutableListOf<Playlist>()
        while (c.moveToNext()) list.add(Playlist(c.getLong(0), c.getString(1), c.getInt(2)))
        list
    }

    /** 加入播放清單,已經在清單內則回傳 false。 */
    fun addToPlaylist(playlistId: Long, track: Track): Boolean {
        saveTrack(track)
        val values = link(track.id).apply { put("playlist_id", playlistId) }
        return writableDatabase.insertWithOnConflict(
            "playlist_tracks", null, values, SQLiteDatabase.CONFLICT_IGNORE
        ) != -1L
    }

    fun removeFromPlaylist(playlistId: Long, trackId: Long) {
        writableDatabase.delete(
            "playlist_tracks", "playlist_id = ? AND track_id = ?",
            arrayOf(playlistId.toString(), trackId.toString())
        )
    }

    fun playlistTracks(playlistId: Long): List<Track> = queryTracks(
        "SELECT t.* FROM tracks t JOIN playlist_tracks pt ON t.id = pt.track_id " +
            "WHERE pt.playlist_id = ? ORDER BY pt.time",
        playlistId.toString()
    )

    // ---------- 共用 ----------

    private fun link(trackId: Long) = ContentValues().apply {
        put("track_id", trackId)
        put("time", System.currentTimeMillis())
    }

    private fun saveTrack(track: Track) {
        val values = ContentValues().apply {
            put("id", track.id)
            put("title", track.title)
            put("artist", track.artist)
            put("album", track.album)
            put("artwork", track.artworkUrl)
            put("preview", track.previewUrl)
        }
        writableDatabase.insertWithOnConflict("tracks", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun queryTracks(sql: String, vararg args: String): List<Track> =
        readableDatabase.rawQuery(sql, args).use { c ->
            val list = mutableListOf<Track>()
            while (c.moveToNext()) list.add(readTrack(c))
            list
        }

    private fun readTrack(c: Cursor) = Track(
        c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5)
    )

    companion object {
        @Volatile
        private var instance: MusicDatabase? = null

        /** 整個 App 共用同一個資料庫連線(Singleton)。 */
        fun get(context: Context): MusicDatabase = instance ?: synchronized(this) {
            instance ?: MusicDatabase(context.applicationContext).also { instance = it }
        }
    }
}
