package com.mpcs.audit.lite

import com.mpcs.audit.core.data.desktop.DesktopSqliteStorage
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LiteServerTest {

    private lateinit var dbFile: File
    private lateinit var storage: DesktopSqliteStorage
    private lateinit var server: LiteServer

    @Before
    fun setup() {
        dbFile = File.createTempFile("lite_srv_", ".db")
        storage = DesktopSqliteStorage(dbFile.absolutePath)
        server = LiteServer(storage, token = "test-tok")
        server.start()
    }

    @After
    fun teardown() {
        server.stop()
        storage.close()
        dbFile.delete()
    }

    private fun post(path: String, body: String): Pair<Int, String> {
        val conn = (URL("http://127.0.0.1:${server.port}$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("X-Lite-Token", "test-tok")
            outputStream.write(body.toByteArray())
        }
        val text = (if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.readText().orEmpty()
        return conn.responseCode to text
    }

    @Test
    fun `rejects unauthorized requests and supports society year opening daybook bank flow`() {
        val unauth = URL("http://127.0.0.1:${server.port}/api/state").openConnection() as HttpURLConnection
        assertEquals(403, unauth.responseCode)

        val (htmlCode, html) = (URL(server.appUrl).openConnection() as HttpURLConnection).let {
            it.responseCode to it.inputStream.bufferedReader().readText()
        }
        assertEquals(200, htmlCode)
        assertTrue(html.contains("--washi: #faf7f0") && html.contains("--shu: #b03f24"))

        val (socCode, socBody) = post("/api/society", "code=LITE1&nameEn=Lite%20Society")
        assertEquals(200, socCode)
        assertTrue(socBody.contains("LITE1"))

        assertEquals(200, post("/api/year", "label=2024-25").first)
        assertEquals(200, post("/api/opening", "kind=CASH_OB&amount=1000").first)
        assertEquals(200, post("/api/daybook", "part=RECEIPT&category=R1B_DIRECT_INCOME_MISC&amount=500&note=fee").first)
        val (bkCode, bkBody) = post("/api/bank", "side=CREDIT&category=C_CASH_DEPOSIT&amount=250&note=dep")
        assertEquals(200, bkCode)
        assertTrue(bkBody.contains("\"dayBookCount\":1") && bkBody.contains("\"bankCount\":1"))
    }
}
