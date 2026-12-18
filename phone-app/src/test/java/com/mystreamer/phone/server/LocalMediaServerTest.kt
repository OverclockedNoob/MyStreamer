package com.mystreamer.phone.server

import fi.iki.elonen.NanoHTTPD
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL

class LocalMediaServerTest {
    private val data = "0123456789abcdefghijklmnopqrstuvwxyz".toByteArray()
    private lateinit var server: LocalMediaServer
    @Before fun start() {
        server = LocalMediaServer(0, { PublishedMedia("secret", "video/mp4", data.size.toLong()) { offset ->
            ByteArrayInputStream(data, offset.toInt(), data.size - offset.toInt())
        } })
        server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, true)
    }
    @After fun stop() = server.stop()
    private fun request(range: String? = null, token: String = "secret", method: String = "GET"): HttpURLConnection {
        return (URL("http://127.0.0.1:${server.listeningPort}/stream?token=$token").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            if (range != null) setRequestProperty("Range", range)
            connect()
        }
    }
    @Test fun fullFile() = request().run {
        assertEquals(200, responseCode); assertEquals("bytes", getHeaderField("Accept-Ranges"))
        assertArrayEquals(data, inputStream.readBytes()); disconnect()
    }
    @Test fun closedRange() = request("bytes=5-9").run {
        assertEquals(206, responseCode); assertEquals("bytes 5-9/36", getHeaderField("Content-Range"))
        assertEquals(5L, getHeaderFieldLong("Content-Length", -1)); assertEquals("56789", inputStream.bufferedReader().readText()); disconnect()
    }
    @Test fun openAndSuffixRanges() {
        request("bytes=30-").run { assertEquals("uvwxyz", inputStream.bufferedReader().readText()); disconnect() }
        request("bytes=-4").run { assertEquals("wxyz", inputStream.bufferedReader().readText()); disconnect() }
    }
    @Test fun unsatisfiableAndInvalidRanges() {
        listOf("bytes=36-", "bytes=9-4", "bytes=0-1,3-4", "bytes=-0", "bytes=9999999999999999999999-").forEach {
            request(it).run { assertEquals(416, responseCode); assertEquals("bytes */36", getHeaderField("Content-Range")); disconnect() }
        }
    }
    @Test fun unauthenticatedAndHead() {
        request(token = "wrong").run { assertEquals(403, responseCode); disconnect() }
        request("bytes=5-9", method = "HEAD").run { assertEquals(206, responseCode); assertEquals(5, getHeaderFieldInt("Content-Length", -1)); assertEquals(-1, inputStream.read()); disconnect() }
    }
}
