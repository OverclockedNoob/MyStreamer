package com.mystreamer.phone.data.repository

import com.mystreamer.phone.data.model.VideoFile

interface MediaRepository { suspend fun scan(): List<VideoFile> }
