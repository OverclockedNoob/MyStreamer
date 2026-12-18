package com.mystreamer.tv.data.repository

import androidx.room.withTransaction
import com.mystreamer.tv.data.db.AppDatabase
import com.mystreamer.tv.data.db.RecentVideo
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TVRepository @Inject constructor(private val db: AppDatabase) {
    val recent = db.recentVideoDao().recent()
    suspend fun record(title: String) = db.withTransaction {
        db.recentVideoDao().insert(RecentVideo(title = title, playedAt = System.currentTimeMillis()))
        db.recentVideoDao().trim()
    }
}
