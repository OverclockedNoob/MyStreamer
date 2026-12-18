package com.mystreamer.phone.data.model

data class TVDevice(val name: String, val host: String, val port: Int = 9090) {
    val key: String get() = "$name|$host:$port"
}
