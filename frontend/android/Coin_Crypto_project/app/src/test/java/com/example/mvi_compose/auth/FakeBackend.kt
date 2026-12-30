package com.example.mvi_compose.auth

import okio.ByteString.Companion.encodeUtf8
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** A minimal HTTP server with the backend's token rules: each refresh token works only once. */
class FakeBackend : AutoCloseable {

    class Request(val path: String, val headers: Map<String, String>, val body: String)

    val requests = CopyOnWriteArrayList<Request>()
    var role = "USER"

    /** If set, /auth/refresh answers with this status instead of new tokens. */
    var refreshStatus: Int? = null

    // Only on 127.0.0.1, because another program can share a port that listens on all addresses
    private val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    private var version = 0
    val url = "http://127.0.0.1:${socket.localPort}/api/coin/"

    init {
        thread(isDaemon = true) {
            while (!socket.isClosed) {
                val client = try { socket.accept() } catch (e: java.io.IOException) { break }
                thread(isDaemon = true) { client.use(::answer) }
            }
        }
    }

    fun count(path: String) = requests.count { it.path == path }

    fun last(path: String) = requests.last { it.path == path }

    @Synchronized
    fun expireAccessToken() {
        validAccessToken = null
    }

    private var validAccessToken: String? = null
    private var validRefreshToken: String? = null

    private fun answer(client: Socket) {
        val input = client.getInputStream().bufferedReader()
        val path = input.readLine().split(" ")[1].removePrefix("/api/coin/")
        val headers = generateSequence { input.readLine().ifEmpty { null } }
            .associate { it.substringBefore(":").lowercase() to it.substringAfter(": ") }
        val body = CharArray(headers["content-length"]?.toInt() ?: 0).also { input.read(it) }
        val request = Request(path, headers, String(body))
        requests += request

        client.getOutputStream().write(respond(request).toByteArray())
    }

    @Synchronized
    private fun respond(request: Request): String = when (request.path) {
        "auth/login" ->
            if (request.body.contains("wrong")) problem(401, "Invalid email or password.") else tokens(200)
        "auth/register" -> tokens(201)
        "auth/refresh" -> {
            val valid = request.headers["cookie"] == "refreshToken=$validRefreshToken"
            refreshStatus?.let { problem(it, "Refresh failed.") }
                ?: if (valid) tokens(200) else problem(401, "Please log in again.")
        }
        "auth/logout" -> response(204, "")
        else -> {
            val valid = validAccessToken != null && request.headers["authorization"] == "Bearer $validAccessToken"
            if (valid) response(200, "[]") else problem(401, "Login required.")
        }
    }

    private fun tokens(status: Int): String {
        version++
        val claims = """{"sub":"7","role":"$role","version":$version}""".encodeUtf8().base64Url()
        validAccessToken = "header.$claims.signature"
        validRefreshToken = "session.secret$version"
        return response(
            status,
            """{"accessToken":"$validAccessToken","tokenType":"Bearer","expiresInSeconds":120}""",
            "Set-Cookie: refreshToken=$validRefreshToken; Path=/api/coin/auth; Max-Age=345600; HttpOnly; SameSite=Strict\r\n"
        )
    }

    private fun problem(status: Int, detail: String) = response(status, """{"status":$status,"detail":"$detail"}""")

    private fun response(status: Int, body: String, headers: String = ""): String {
        val length = if (status == 204) "" else "Content-Length: ${body.length}\r\n"
        return "HTTP/1.1 $status \r\n${headers}Content-Type: application/json\r\n${length}Connection: close\r\n\r\n$body"
    }

    override fun close() = socket.close()
}
