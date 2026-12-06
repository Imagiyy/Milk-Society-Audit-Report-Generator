package com.mpcs.audit.lite

import com.mpcs.audit.core.data.desktop.DesktopSqliteStorage
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URI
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
        val conn = (URI("http://127.0.0.1:${server.port}$path").toURL().openConnection() as HttpURLConnection).apply {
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
        val unauth = URI("http://127.0.0.1:${server.port}/api/state").toURL().openConnection() as HttpURLConnection
        assertEquals(403, unauth.responseCode)

        val (htmlCode, html) = (URI(server.appUrl).toURL().openConnection() as HttpURLConnection).let {
            it.responseCode to it.inputStream.bufferedReader().readText()
        }
        assertEquals(200, htmlCode)
        assertTrue(html.contains("--washi: #faf7f0") && html.contains("--shu: #b03f24"))

        val (socCode, socBody) = post("/api/society", "code=LITE1&nameEn=Lite%20Society")
        assertEquals(200, socCode)
        assertTrue(socBody.contains("LITE1"))

        assertEquals(200, post("/api/year", "label=2024-25").first)
        assertEquals(200, post("/api/opening", "kind=CASH_OB&amount=1000").first)
        val (upObCode, upObBody) = post("/api/opening", "kind=CASH_OB&amount=1500&note=upd")
        assertEquals(200, upObCode)
        assertEquals(1, Regex("\"kind\":\"CASH_OB\"").findAll(upObBody).count(), "Saving CASH_OB twice without id must update instead of duplicating")
        assertEquals(200, post("/api/opening", "kind=SCH5_DEBTOR_OB&amount=12000").first)
        assertEquals(200, post("/api/opening", "kind=SCH4_CREDITOR_OB&subHead=__OTHER__&note=VendorLite&amount=800").first)
        assertEquals(200, post("/api/daybook", "part=RECEIPT&category=R1B_DIRECT_INCOME_MISC&amount=500&note=fee").first)
        assertEquals(200, post("/api/daybook", "part=PAYMENT&category=P2_OTHER&otherHeading=SCH1_OTHER&amount=300&note=sch1n").first)
        assertEquals(200, post("/api/daybook", "part=PAYMENT&category=P2_OTHER&otherHeading=SCH2_OTHER&amount=400&note=sch2n").first)
        assertEquals(200, post("/api/daybook", "part=RECEIPT&category=R1_OTHER&otherHeading=SCH3_OTHER&amount=200&note=sch3n").first)
        assertEquals(200, post("/api/milk/purchase", "litres=10&amount=400").first)
        assertEquals(200, post("/api/milk/sale", "saleType=LOCAL&litres=10&amount=500").first)
        val (bkCode, bkBody) = post("/api/bank", "side=CREDIT&category=C_CASH_DEPOSIT&amount=250&note=dep")
        assertEquals(200, bkCode)
        assertTrue(bkBody.contains("\"dayBookCount\":4") && bkBody.contains("\"bankCount\":1"))
        assertTrue(bkBody.contains("VendorLite"))
        assertTrue(bkBody.contains("sch1n") && bkBody.contains("sch2n") && bkBody.contains("sch3n"))
        assertTrue(html.contains("tab-un") && html.contains("fdList"))

        // Current-year notes and Union / FD / Stock edit + delete endpoints
        assertTrue(bkBody.contains("\"currentYearNotesBySchedule\"") && bkBody.contains("sch1n"))
        assertEquals(200, post("/api/union/pending", "amount=1200").first)
        val (uAddCode, uAddBody) = post("/api/union", "section=CURRENT_YEAR&direction=DEDUCTION&category=DED_PURCHASE_CATTLE_FEED&amount=500")
        assertEquals(200, uAddCode)
        val uId = Regex("\"unionLines\":\\[\\{\"id\":\"([^\"]+)\"").find(uAddBody)!!.groupValues[1]
        val (uEditCode, uEditBody) = post("/api/union", "id=$uId&section=CURRENT_YEAR&direction=DEDUCTION&category=DED_PURCHASE_CATTLE_FEED&amount=750")
        assertEquals(200, uEditCode)
        assertTrue(uEditBody.contains("\"rawAmount\":\"750.00\""))
        assertEquals(1, Regex("\"section\":\"CURRENT_YEAR\",\"direction\":\"DEDUCTION\",\"category\":\"DED_PURCHASE_CATTLE_FEED\"").findAll(uEditBody).count())
        val (uDelCode, uDelBody) = post("/api/union/delete", "id=$uId")
        assertEquals(200, uDelCode)
        assertTrue(uDelBody.contains("\"unionLines\":[]"))

        val (fdAddCode, fdAddBody) = post("/api/fd", "headId=__OTHER__&otherNote=SpecialFD&bankName=SBI&fdNumber=FD77&ob=15000")
        assertEquals(200, fdAddCode)
        assertTrue(fdAddBody.contains("SpecialFD"))
        val fdId = Regex("\"fixedDeposits\":\\[\\{\"id\":\"([^\"]+)\"").find(fdAddBody)!!.groupValues[1]
        val (fdDelCode, fdDelBody) = post("/api/fd/delete", "id=$fdId")
        assertEquals(200, fdDelCode)
        assertTrue(fdDelBody.contains("\"fixedDeposits\":[]"))

        // Schedule 9 Non-Statutory Reserves & Prior BS total endpoints
        val (s9Code, s9Body) = post("/api/schedule9", "headId=__OTHER__&otherName=ManualRes&obA=5000&madeB=2000&releasedC=500")
        assertEquals(200, s9Code)
        assertTrue(html.contains("tab-s9") && s9Body.contains("ManualRes") && s9Body.contains("\"rawMadeB\":\"2000.00\""))
        val (nsrCode, nsrBody) = post("/api/prior/nsr", "amount=5000")
        assertEquals(200, nsrCode)
        assertTrue(nsrBody.contains("\"rawPriorNonStatRes\":\"5000.00\""))
        assertTrue(!html.contains("priorNsrAmt") && html.contains("stStmtType"))
        val (prCode, prBody) = post("/api/prior/line", "statementType=RC_CHARGES&lineKey=rc_chg_sch1_total&labelEn=Trade%20Expenses&amount=2200")
        assertEquals(200, prCode)
        assertTrue(prBody.contains("\"statementRows\"") && prBody.contains("2,200.00"))

        // Security assertions:
        // 1. Mutating GET is rejected with 405 Method Not Allowed
        val getPost = (URI("http://127.0.0.1:${server.port}/api/daybook").toURL().openConnection() as HttpURLConnection).apply {
            setRequestProperty("X-Lite-Token", "test-tok")
        }
        assertEquals(405, getPost.responseCode)

        // 2. HTML shell escapes interpolated data, strips token from URL bar, and sets strict security headers
        assertTrue(html.contains("function esc(v)") && html.contains("history.replaceState"))
        val rootConn = (URI(server.appUrl).toURL().openConnection() as HttpURLConnection)
        assertEquals("nosniff", rootConn.getHeaderField("X-Content-Type-Options"))
        assertEquals("DENY", rootConn.getHeaderField("X-Frame-Options"))
        assertEquals("no-store", rootConn.getHeaderField("Cache-Control"))

        // 3. Multi-bank accounts, Furnitures/ShareInv O/B, DayBook-to-Bank links & Union <= 5 diff
        assertTrue(html.contains("FURNITURES_OB") && html.contains("SHARE_INVESTMENT_OB") && html.contains("R1E_BANK_WITHDRAWN") && html.contains("P2K_BANK_CASH_DEPOSIT"))
        val (addBkCode, addBkBody) = post("/api/bank/account", "nameEn=Canara%20Bank&nameTa=%E0%AE%95%E0%AE%A9%E0%AE%B0%E0%AE%BE")
        assertEquals(200, addBkCode)
        val canaraId = Regex("\"id\":\"([^\"]+)\",\"label\":\"Canara Bank").find(addBkBody)!!.groupValues[1]
        assertEquals(200, post("/api/opening", "kind=BANK_OB&headId=$canaraId&amount=9000").first)
        assertEquals(200, post("/api/opening", "kind=FURNITURES_OB&amount=4500").first)
        assertEquals(200, post("/api/opening", "kind=SHARE_INVESTMENT_OB&amount=2500").first)
        assertEquals(200, post("/api/daybook", "part=RECEIPT&category=R1E_BANK_WITHDRAWN&headId=$canaraId&amount=1500&note=wdCan").first)
        val (dbDepCode, dbDepBody) = post("/api/daybook", "part=PAYMENT&category=P2K_BANK_CASH_DEPOSIT&headId=$canaraId&amount=700&note=depCan")
        assertEquals(200, dbDepCode)
        assertTrue(dbDepBody.contains("\"bankHeadId\":\"$canaraId\"") && dbDepBody.contains("\"autoBankRows\""))
        assertTrue(dbDepBody.contains("\"name\":\"Canara Bank\""))

        // 4. Raw TCP socket sends real Origin and Host headers (HttpURLConnection strips restricted headers by default)
        val crossOriginStatus = Socket("127.0.0.1", server.port).use { sock ->
            val out = sock.getOutputStream()
            val payload = "part=RECEIPT&category=R1B_DIRECT_INCOME_MISC&amount=1"
            out.write(
                (
                    "POST /api/daybook HTTP/1.1\r\n" +
                        "Host: 127.0.0.1:${server.port}\r\n" +
                        "Origin: https://evil.example\r\n" +
                        "X-Lite-Token: test-tok\r\n" +
                        "Content-Length: ${payload.length}\r\n" +
                        "Connection: close\r\n\r\n" +
                        payload
                    ).toByteArray(),
            )
            out.flush()
            sock.getInputStream().bufferedReader().readLine().orEmpty()
        }
        assertTrue(crossOriginStatus.contains("403"), "Expected 403 for cross-origin POST, got: $crossOriginStatus")

        val dnsRebindStatus = Socket("127.0.0.1", server.port).use { sock ->
            val out = sock.getOutputStream()
            out.write(
                (
                    "GET /api/state HTTP/1.1\r\n" +
                        "Host: attacker.example:${server.port}\r\n" +
                        "X-Lite-Token: test-tok\r\n" +
                        "Connection: close\r\n\r\n"
                    ).toByteArray(),
            )
            out.flush()
            sock.getInputStream().bufferedReader().readLine().orEmpty()
        }
        assertTrue(dnsRebindStatus.contains("403"), "Expected 403 for spoofed Host header, got: $dnsRebindStatus")
    }
}
