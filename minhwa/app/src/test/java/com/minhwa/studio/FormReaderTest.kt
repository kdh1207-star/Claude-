package com.minhwa.studio

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.minhwa.studio.data.FORM_FIELDS
import com.minhwa.studio.data.FormReader
import com.minhwa.studio.data.ReadException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class)
class FormReaderTest {
    private val server = MockWebServer().apply { start() }
    private val photo = File.createTempFile("form", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }

    @After fun stop() = server.shutdown()

    private fun reply(status: Int, body: String) = server.enqueue(MockResponse().setResponseCode(status).setBody(body))

    private fun read() = runBlocking { FormReader("http://127.0.0.1:${server.port}").read(photo, "k") }

    private fun reply(values: Map<String, String>, stop: String = "end_turn") = reply(
        200,
        JSONObject()
        .put("stop_reason", stop)
        .put(
            "content",
            JSONArray()
                .put(JSONObject().put("type", "thinking").put("thinking", "").put("signature", "x"))
                .put(JSONObject().put("type", "text").put("text", JSONObject(values).toString())),
        ).toString(),
    )

    /** 칸별 값을 읽고 형식을 정리한다 */
    @Test fun readsAndNormalizesFields() {
        reply(
            mapOf(
                "name" to " 홍길동 ", "tuition" to "120,000원", "material" to "", "payment" to "현금",
                "applyDate" to "2026-11-30", "phone" to "010-0000-0000",
            ),
        )
        assertEquals(
            mapOf("name" to "홍길동", "phone" to "010-0000-0000", "tuition" to "120000", "payment" to "현금", "applyDate" to "2026-11-30"),
            read(),
        )
        val request = server.takeRequest()
        assertEquals("k", request.getHeader("x-api-key"))
        val body = JSONObject(request.body.readUtf8())
        val schema = body.getJSONObject("output_config").getJSONObject("format").getJSONObject("schema")
        assertEquals(FORM_FIELDS.size, schema.getJSONObject("properties").length())
        val image = body.getJSONArray("messages").getJSONObject(0).getJSONArray("content").getJSONObject(0)
        assertEquals("AQID", image.getJSONObject("source").getString("data"))
    }

    /** 형식이 틀린 날짜와 선택지는 비워 둔다 */
    @Test fun dropsMalformedValues() {
        reply(mapOf("applyDate" to "2026-11-31", "payment" to "수표"))
        assertEquals(emptyMap<String, String>(), read())
    }

    /** 일시적 오류는 다시 시도한다 */
    @Test fun retriesTransientErrors() {
        reply(529, "{}")
        reply(mapOf("name" to "홍길동"))
        assertEquals("홍길동", read()["name"])
    }

    /** 잘못된 키와 거절 응답은 안내 메시지를 준다 */
    @Test fun reportsBadKeyAndRefusal() {
        reply(401, "{}")
        assertTrue(assertThrows(ReadException::class.java) { read() }.message!!.contains("API 키"))
        reply(mapOf("name" to "홍"), stop = "refusal")
        assertThrows(ReadException::class.java) { read() }
    }
}
