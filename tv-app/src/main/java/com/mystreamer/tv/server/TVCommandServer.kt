package com.mystreamer.tv.server

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.mystreamer.tv.data.model.Command
import com.mystreamer.tv.data.model.PlayRequest
import com.mystreamer.tv.player.ExoPlayerManager
import com.mystreamer.tv.security.PairingManager
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.net.InetAddress

class TVCommandServer(
    port: Int,
    private val gson: Gson,
    private val pairing: PairingManager,
    private val player: ExoPlayerManager,
) : NanoHTTPD(port) {
    override fun serve(session: IHTTPSession): Response {
        // Avoid logging tokens, request bodies or media URLs.
        Log.d("TVServer", "${session.remoteIpAddress} ${session.method} ${session.uri}")
        if (!localPeer(session.remoteIpAddress)) return json(Response.Status.FORBIDDEN, mapOf("error" to "Local network only"))
        return try {
            when {
                session.method == Method.GET && session.uri == "/ping" -> json(Response.Status.OK, mapOf("alive" to true, "name" to "MyStreamerTV"))
                session.method == Method.POST && session.uri == "/pair" -> {
                    val request = body(session, JsonObject::class.java)
                    val pin = request.get("pin")?.asString.orEmpty()
                    val token = pairing.pair(pin)
                    if (token == null) json(Response.Status.UNAUTHORIZED, mapOf("error" to "Incorrect code or too many attempts; try again later"))
                    else json(Response.Status.OK, mapOf("token" to token))
                }
                !pairing.authorized(session.headers["x-mystreamer-token"]) -> json(Response.Status.UNAUTHORIZED, mapOf("error" to "Pairing required"))
                session.method == Method.GET && session.uri == "/status" -> json(Response.Status.OK, onMain { player.snapshot() })
                session.method == Method.POST && session.uri == "/play" -> {
                    val request = body(session, PlayRequest::class.java)
                    if (!StreamUrlPolicy.isValid(request, session.remoteIpAddress)) return json(Response.Status.BAD_REQUEST, mapOf("error" to "Invalid stream URL or metadata"))
                    if (onMain { player.requestPlay(request) }) json(Response.Status.ACCEPTED, mapOf("accepted" to true))
                    else json(Response.Status.SERVICE_UNAVAILABLE, mapOf("error" to "Unable to open the player"))
                }
                session.method == Method.POST && session.uri == "/command" -> {
                    val command = body(session, Command::class.java)
                    if (command.action == "next" || command.action == "previous") {
                        val play = PlayRequest(command.url.orEmpty(), command.title.orEmpty(), command.duration,
                            command.mimeType ?: "application/octet-stream", command.bufferProfile ?: "medium")
                        if (!StreamUrlPolicy.isValid(play, session.remoteIpAddress)) return json(Response.Status.BAD_REQUEST, mapOf("error" to "Invalid next item"))
                        if (onMain { player.requestPlay(play) }) json(Response.Status.ACCEPTED, mapOf("accepted" to true))
                        else json(Response.Status.SERVICE_UNAVAILABLE, mapOf("error" to "Unable to open the player"))
                    } else if (command.action !in setOf("play", "pause", "seek", "stop", "forward", "rewind", "volume_up", "volume_down", "subtitle_toggle")) {
                        json(Response.Status.BAD_REQUEST, mapOf("error" to "Unknown command"))
                    } else {
                        onMain { player.command(command.action, command.position.coerceAtLeast(0), command.ms.coerceIn(0, 600_000)) }
                        json(Response.Status.OK, mapOf("ok" to true))
                    }
                }
                else -> json(Response.Status.NOT_FOUND, mapOf("error" to "Endpoint not found"))
            }
        } catch (e: Exception) {
            Log.w("TVServer", "Request failed: ${e.javaClass.simpleName}")
            json(Response.Status.BAD_REQUEST, mapOf("error" to "Invalid request or receiver unavailable"))
        }
    }
    private fun localPeer(ip: String): Boolean = runCatching {
        val address = InetAddress.getByName(ip)
        address.isSiteLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress
    }.getOrDefault(false)
    private fun <T> body(session: IHTTPSession, type: Class<T>): T {
        val length = session.headers["content-length"]?.toLongOrNull() ?: throw IllegalArgumentException("Content-Length required")
        require(length in 1..16_384)
        val files = HashMap<String, String>()
        session.parseBody(files)
        val body = files["postData"] ?: throw IllegalArgumentException("JSON body required")
        return gson.fromJson(body, type) ?: throw IllegalArgumentException("JSON object required")
    }
    private fun <T> onMain(block: () -> T): T = runBlocking {
        withTimeout(5_000) { withContext(Dispatchers.Main.immediate) { block() } }
    }
    private fun json(status: Response.Status, body: Any): Response = newFixedLengthResponse(status, "application/json; charset=utf-8", gson.toJson(body))
        .apply { addHeader("Cache-Control", "no-store"); addHeader("X-Content-Type-Options", "nosniff") }
}
