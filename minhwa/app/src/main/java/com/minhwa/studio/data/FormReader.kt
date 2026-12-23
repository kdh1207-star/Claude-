package com.minhwa.studio.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** 사용자에게 그대로 보여줄 수 있는 메시지를 담는다. */
class ReadException(message: String) : Exception(message)

/** 수강신청서 사진을 Claude Haiku로 읽어 칸별 값으로 돌려준다. */
class FormReader(private val baseUrl: String = "https://api.anthropic.com") {

    /** 읽어낸 칸만 담긴 맵 (key → 값). */
    suspend fun read(photo: File, apiKey: String): Map<String, String> = withContext(Dispatchers.IO) {
        val image = Base64.encodeToString(photo.readBytes(), Base64.NO_WRAP)
        parse(request("/v1/messages", apiKey, body(image)))
    }

    /** 키가 유효한지 확인한다 (요금 없음). */
    suspend fun checkKey(apiKey: String) {
        withContext(Dispatchers.IO) { request("/v1/models/$MODEL", apiKey, null) }
    }

    private fun body(image: String): JSONObject {
        val properties = JSONObject()
        FORM_FIELDS.forEach { f ->
            val schema = JSONObject().put("type", "string").put("description", f.aiHint)
            if (f.type == FieldType.CHOICE) schema.put("enum", JSONArray(f.options + ""))
            properties.put(f.key, schema)
        }
        val schema = JSONObject()
            .put("type", "object")
            .put("properties", properties)
            .put("required", JSONArray(FORM_FIELDS.map { it.key }))
            .put("additionalProperties", false)
        val content = JSONArray()
            .put(
                JSONObject().put("type", "image").put(
                    "source",
                    JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", image),
                ),
            )
            .put(JSONObject().put("type", "text").put("text", PROMPT))
        return JSONObject()
            .put("model", MODEL)
            .put("max_tokens", 8000)
            .put(
                "output_config",
                JSONObject().put("effort", "medium")
                    .put("format", JSONObject().put("type", "json_schema").put("schema", schema)),
            )
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
    }

    private suspend fun request(path: String, apiKey: String, body: JSONObject?): JSONObject {
        var attempt = 0
        while (true) {
            val (status, text) = try {
                send(path, apiKey, body)
            } catch (e: IOException) {
                throw ReadException("인터넷 연결을 확인하고 다시 시도해 주세요.")
            }
            if (status == 200) return JSONObject(text)
            if ((status == 429 || status >= 500) && attempt++ < 2) {
                delay(attempt * 2000L)
                continue
            }
            val detail = runCatching { JSONObject(text).getJSONObject("error").getString("message") }.getOrDefault("")
            throw ReadException(
                when {
                    status == 401 -> "API 키가 올바르지 않아요. 설정에서 확인해 주세요."
                    status == 429 -> "요청이 많아 잠시 막혔어요. 조금 뒤 다시 시도해 주세요."
                    status >= 500 -> "AI 서버가 잠시 불안정해요. 조금 뒤 다시 시도해 주세요."
                    "credit balance" in detail -> "API 크레딧이 부족해요. Claude Console에서 충전해 주세요."
                    else -> "AI 요청이 거절됐어요 ($status) $detail"
                },
            )
        }
    }

    private fun send(path: String, apiKey: String, body: JSONObject?): Pair<Int, String> {
        val conn = URL(baseUrl + path).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 90_000
            conn.setRequestProperty("x-api-key", apiKey)
            conn.setRequestProperty("anthropic-version", "2026-10-21")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("content-type", "application/json")
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val status = conn.responseCode
            val stream = if (status < 400) conn.inputStream else conn.errorStream
            return status to stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(response: JSONObject): Map<String, String> {
        if (response.optString("stop_reason") != "end_turn") throw ReadException(UNREADABLE)
        // 응답 앞에 thinking 블록이 올 수 있으므로 위치가 아니라 type으로 찾는다.
        val blocks = response.getJSONArray("content")
        val text = (0 until blocks.length()).map(blocks::getJSONObject)
            .lastOrNull { it.optString("type") == "text" }?.getString("text")
            ?: throw ReadException(UNREADABLE)
        val json = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw ReadException(UNREADABLE)
        }
        return FORM_FIELDS.mapNotNull { f ->
            clean(f, json.optString(f.key).trim()).takeIf { it.isNotEmpty() }?.let { f.key to it }
        }.toMap()
    }

    /** 칸의 형식에 맞지 않는 값은 잘못 채우느니 비워 둔다. */
    private fun clean(field: FormField, value: String): String = when (field.type) {
        FieldType.MONEY -> value.filter { it in '0'..'9' }
        FieldType.CHOICE -> value.takeIf { it in field.options }.orEmpty()
        FieldType.DATE -> try {
            LocalDate.parse(value).toString()
        } catch (e: DateTimeParseException) {
            ""
        }
        else -> value
    }

    private companion object {
        const val MODEL = "claude-haiku-5-5"
        const val UNREADABLE = "신청서를 읽지 못했어요. 밝은 곳에서 신청서가 꽉 차게 다시 찍어 주세요."
        val PROMPT = """
            민화 수업의 종이 수강신청서를 찍은 사진입니다. 손으로 쓴 내용을 칸별로 옮겨 적어 주세요.
            - 신청서 밖에 찍힌 다른 종이나 물건의 글씨는 무시하세요.
            - 인쇄된 안내 문구가 아니라 손으로 쓴 내용만 옮기세요.
            - 비어 있거나 읽을 수 없는 칸은 추측하지 말고 빈 문자열로 두세요.
        """.trimIndent()
    }
}
