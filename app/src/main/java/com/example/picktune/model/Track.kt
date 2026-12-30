package com.example.picktune.model

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

/** 一首歌。整個 App 都用這個類別傳遞歌曲資料。 */
data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String,
    val previewUrl: String
) {
    /** 轉成播放器看得懂的 MediaItem。 */
    fun toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(previewUrl)
        // 透過 MediaController 傳給 Service 時 uri 可能被移除,所以另外存一份在 requestMetadata
        .setRequestMetadata(
            MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(previewUrl)).build()
        )
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(Uri.parse(artworkUrl))
                .build()
        )
        .build()

    companion object {
        /** 從播放器目前的 MediaItem 還原成 Track。 */
        fun fromMediaItem(item: MediaItem): Track? {
            val id = item.mediaId.toLongOrNull() ?: return null
            val meta = item.mediaMetadata
            return Track(
                id = id,
                title = meta.title?.toString().orEmpty(),
                artist = meta.artist?.toString().orEmpty(),
                album = meta.albumTitle?.toString().orEmpty(),
                artworkUrl = meta.artworkUri?.toString().orEmpty(),
                previewUrl = item.requestMetadata.mediaUri?.toString().orEmpty()
            )
        }
    }
}
