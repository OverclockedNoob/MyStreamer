package com.mystreamer.tv.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentVideoDao {
    @Query("SELECT * FROM recent_videos ORDER BY playedAt DESC LIMIT 20")
    fun recent(): Flow<List<RecentVideo>>
    @Insert suspend fun insert(video: RecentVideo)
    @Query("DELETE FROM recent_videos WHERE id NOT IN (SELECT id FROM recent_videos ORDER BY playedAt DESC LIMIT 20)")
    suspend fun trim()
}
