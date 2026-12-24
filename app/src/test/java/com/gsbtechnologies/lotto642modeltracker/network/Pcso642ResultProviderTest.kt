package com.gsbtechnologies.lotto642modeltracker.network

import java.net.InetAddress
import java.net.ServerSocket
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Test

class Pcso642ResultProviderTest {
    private data class Request(val method: String, val headers: Map<String, String>)
    private data class Reply(val code: Int = 200, val html: String = "", val headers: String = "")
    private val stateHtml = """<input id="__VIEWSTATE" value="state"><input id="__EVENTVALIDATION" value="validation">"""

    private fun withServer(handler: (Request) -> Reply, test: (String) -> Unit) {
        val server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val worker = thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                socket.use {
                    val input = it.getInputStream().bufferedReader()
                    val method = input.readLine().substringBefore(' ')
                    val headers = mutableMapOf<String, String>()
                    while (true) {
                        val line = input.readLine() ?: break
                        if (line.isEmpty()) break
                        headers[line.substringBefore(':').lowercase()] = line.substringAfter(':').trim()
                    }
                    var remaining = headers["content-length"]?.toIntOrNull() ?: 0
                    while (remaining > 0) { if (input.read() < 0) break; remaining-- }
                    val reply = handler(Request(method, headers))
                    val bytes = reply.html.toByteArray()
                    val status = if (reply.code == 200) "OK" else "Forbidden"
                    it.getOutputStream().apply {
                        write("HTTP/1.1 ${reply.code} $status\r\nContent-Type: text/html\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n${reply.headers}\r\n".toByteArray())
                        write(bytes)
                        flush()
                    }
                }
            }
        }
        try { test("http://127.0.0.1:${server.localPort}/results") }
        finally { server.close(); worker.join(1000) }
    }

    @Test fun `search POST preserves session cookie from GET`() {
        var receivedCookie = ""
        val today = LocalDate.now(ZoneId.of("Asia/Manila"))
        withServer({ request ->
            if (request.method == "GET") {
                Reply(html = stateHtml, headers = "Set-Cookie: ASP.NET_SessionId=test-session; Path=/; HttpOnly\r\n")
            } else {
                receivedCookie = request.headers["cookie"].orEmpty()
                Reply(html = """<table><tr><td>Lotto 6/42</td><td>01-02-03-04-05-06</td><td>${today.format(DateTimeFormatter.ofPattern("M/d/yyyy"))}</td></tr></table>""")
            }
        }) { endpoint ->
            val result = Pcso642ResultProvider(endpoint).fetchRecent()
            assertEquals(today.toString(), result.single().drawDate)
            assertTrue(receivedCookie.contains("ASP.NET_SessionId=test-session"))
        }
    }

    @Test fun `access denied is reported instead of success`() {
        withServer({ Reply(code = 403) }) { endpoint ->
            val error = runCatching { Pcso642ResultProvider(endpoint).fetchRecent() }.exceptionOrNull()
            assertNotNull(error)
            assertTrue(error!!.message!!.contains("HTTP 403"))
        }
    }

    @Test fun `empty result page fails visibly instead of claiming up to date`() {
        withServer({ request -> Reply(html = if (request.method == "GET") stateHtml else "<html>No results</html>") }) { endpoint ->
            val error = runCatching { Pcso642ResultProvider(endpoint).fetchRecent() }.exceptionOrNull()
            assertNotNull(error)
            assertTrue(error!!.message!!.contains("no readable"))
        }
    }
}
