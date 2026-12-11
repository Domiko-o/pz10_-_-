package com.example.pz10

import android.net.Uri

/**
 * Одна запись галереи: фотография или видео.
 */
data class MediaEntry(
    val id: Long,
    val uri: Uri,
    val name: String,
    val isVideo: Boolean,
    val dateAdded: Long = 0L
)
