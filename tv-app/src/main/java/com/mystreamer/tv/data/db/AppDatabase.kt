package com.mystreamer.tv.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [RecentVideo::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() { abstract fun recentVideoDao(): RecentVideoDao }
