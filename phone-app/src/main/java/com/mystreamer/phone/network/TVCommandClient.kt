package com.mystreamer.phone.network

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.mystreamer.phone.data.model.PlaybackStatus
import com.mystreamer.phone.data.model.TVDevice
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

class TvApiException(val code: Int, message: String) : IOException(message)

@Singleton
class PairingStore @Inject constructor(@ApplicationContext context: Context) {
    private val preferences = context.getSharedPreferences("paired_devices", Context.MODE_PRIVATE)
    fun get(device: TVDevice): String? = preferences.getString(device.key, null)
    fun put(device: TVDevice, token: String) { preferences.edit().putString(device.key, token).apply() }
    fun remove(device: TVDevice) { preferences.edit().remove(device.key).apply() }
}

@Singleton
class TVCommandClient @Inject constructor(private val http: OkHttpClient, private val gson: Gson) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private fun url(device: TVDevice, endpoint: String): HttpUrl = HttpUrl.Builder()
        .scheme("http").host(device.host).port(device.port).addPathSegment(endpoint).build()
    private suspend fun request(device: TVDevice, endpoint: String, body: Any? = null, token: String? = null): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url(device, endpoint)).header("Accept", "application/json")
        if (token != null) builder.header("X-MyStreamer-Token", token)
        if (body != null) builder.post(gson.toJson(body).toRequestBody(jsonType)) else builder.get()
        http.newCall(builder.build()).execute().use { response ->
            val content = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { gson.fromJson(content, JsonObject::class.java)?.get("error")?.asString }.getOrNull()
                throw TvApiException(response.code, message ?: "TV returned HTTP ${response.code}")
            }
            content
        }
    }
    suspend fun ping(device: TVDevice) { request(device, "ping") }
    suspend fun pair(device: TVDevice, pin: String): String {
        val body = request(device, "pair", mapOf("pin" to pin))
        return gson.fromJson(body, JsonObject::class.java)?.get("token")?.asString
            ?.takeIf { it.matches(Regex("[0-9a-f]{64}")) } ?: throw IOException("Invalid pairing response")
    }
    suspend fun status(device: TVDevice, token: String): PlaybackStatus =
        gson.fromJson(request(device, "status", token = token), PlaybackStatus::class.java)
            ?: throw IOException("Invalid TV status")
    suspend fun play(device: TVDevice, token: String, payload: Map<String, Any>) { request(device, "play", payload, token) }
    suspend fun command(device: TVDevice, token: String, payload: Map<String, Any>) { request(device, "command", payload, token) }
}
