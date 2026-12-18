package com.mystreamer.phone.data.model

data class AppSettings(
    val port: Int = 8080,
    val quality: String = "original",
    val buffer: String = "medium",
    val darkTheme: Boolean = true,
)
