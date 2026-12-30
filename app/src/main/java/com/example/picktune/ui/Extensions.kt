package com.example.picktune.ui

import android.content.Context
import android.widget.ImageView
import android.widget.Toast
import com.bumptech.glide.Glide
import com.example.picktune.R

fun Context.toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

/** 載入專輯封面,並依照背景 shape 裁成圓角。 */
fun ImageView.loadCover(url: String) {
    clipToOutline = true
    Glide.with(this).load(url).placeholder(R.drawable.cover_placeholder)
        .error(R.drawable.cover_placeholder).into(this)
}

/** 毫秒 → 0:00 */
fun formatTime(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
