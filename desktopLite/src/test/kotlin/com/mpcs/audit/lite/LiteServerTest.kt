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

    @Test
    fun `rejects unauthorized requests and serves state for valid token`() {
        val unauth = URL("http://127.0.0.1:${server.port}/api/state").openConnection() as HttpURLConnection
        assertEquals(403, unauth.responseCode)

        val postSoc = (URL("http://127.0.0.1:${server.port}/api/society").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("X-Lite-Token", "test-tok")
            outputStream.write("code=LITE1&nameEn=Lite%20Society".toByteArray())
        }
        assertEquals(200, postSoc.responseCode)
        val body = postSoc.inputStream.bufferedReader().readText()
        assertTrue(body.contains("LITE1"))
    }
}
