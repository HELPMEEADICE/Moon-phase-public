package com.starrynight.app

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.json.*
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

private val streamJson = Json { ignoreUnknownKeys = true }
private val streamClient = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(90, TimeUnit.SECONDS)
    .build()

/** Collects SSE data lines into events. Lines can arrive in arbitrarily split network packets. */
internal class SseDecoder(private val onEvent: (String) -> Unit) {
    private val data = mutableListOf<String>()
    fun line(line: String) {
        if (line.isEmpty()) { flush(); return }
        if (line.startsWith(":")) return
        val separator = line.indexOf(':')
        val field = if (separator < 0) line else line.substring(0, separator)
        if (field != "data") return
        var value = if (separator < 0) "" else line.substring(separator + 1)
        if (value.startsWith(" ")) value = value.substring(1)
        data.add(value)
    }
    fun flush() { if (data.isNotEmpty()) { val value = data.joinToString("\n"); data.clear(); onEvent(value) } }
}

/** Streams OpenAI-compatible chat completions. Cancellation closes the underlying socket. */
fun streamCustomAi(url: String, key: String, model: String, report: String,
                   client: OkHttpClient = streamClient): Flow<String> = callbackFlow {
    val payload = buildJsonObject {
        put("model", model)
        put("stream", true)
        putJsonArray("messages") {
            addJsonObject { put("role", "system"); put("content", "你是一名谨慎的中文天文观测顾问。基于提供数据给出实用建议，不要编造。") }
            addJsonObject { put("role", "user"); put("content", report) }
        }
    }.toString()
    val request = Request.Builder().url(url)
        .header("Authorization", "Bearer $key")
        .header("Accept", "text/event-stream")
        .post(payload.toRequestBody("application/json".toMediaType())).build()
    val call = client.newCall(request)
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) { close(e) }
        override fun onResponse(call: Call, response: Response) {
            try {
                response.use { r ->
                    if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
                    if (!r.header("Content-Type", "").orEmpty().startsWith("text/event-stream", ignoreCase = true))
                        throw IOException("服务未返回 SSE 流")
                    var done = false
                    var emitted = false
                    val decoder = SseDecoder { data ->
                        if (data == "[DONE]") { done = true }
                        else {
                            val event = streamJson.parseToJsonElement(data).jsonObject
                            val error = event["error"]
                            if (error != null && error !is JsonNull) throw IOException("AI 服务返回错误")
                            val choices = event["choices"] as? JsonArray
                            val choice = choices?.firstOrNull() as? JsonObject
                            val delta = choice?.get("delta") as? JsonObject
                            val content = (delta?.get("content") as? JsonPrimitive)?.contentOrNull
                            if (!content.isNullOrEmpty()) { emitted = true; trySendBlocking(content).getOrThrow() }
                        }
                    }
                    val source = r.body?.source() ?: throw IOException("空响应")
                    while (!done) {
                        val line = source.readUtf8Line() ?: break
                        decoder.line(line)
                    }
                    if (!done) decoder.flush()
                    if (!done) throw IOException("AI 响应中断")
                    if (!emitted) throw IOException("AI 响应没有文本")
                    close()
                }
            } catch (e: Exception) { close(e) }
        }
    })
    awaitClose { call.cancel() }
}
