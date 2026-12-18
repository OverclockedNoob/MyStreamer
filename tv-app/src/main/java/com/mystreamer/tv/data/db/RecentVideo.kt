package com.mystreamer.tv.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_videos")
data class RecentVideo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val playedAt: Long,
)
