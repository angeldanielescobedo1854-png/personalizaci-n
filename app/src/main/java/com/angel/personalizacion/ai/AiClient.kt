package com.angel.personalizacion.ai

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object AiClient {

    fun ask(p: AiProvider, apiKey: String, model: String, prompt: String): String {
        val messages = JSONArray().put(JSONObject().put("role", "user").put("content", prompt))
        val url: String
        val body = JSONObject().put("model", model).put("messages", messages)
        val headers = mutableMapOf("Content-Type" to "application/json")

        when (p) {
            AiProvider.CLAUDE -> {
                url = "https://api.anthropic.com/v1/messages"
                body.put("max_tokens", 1024)
                headers["x-api-key"] = apiKey
                headers["anthropic-version"] = "2023-06-01"
            }
            AiProvider.GROK -> {
                url = "https://api.x.ai/v1/chat/completions"
                headers["Authorization"] = "Bearer $apiKey"
            }
            AiProvider.CHATGPT -> {
                url = "https://api.openai.com/v1/chat/completions"
                headers["Authorization"] = "Bearer $apiKey"
            }
        }

        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 180_000
            conn.doOutput = true
            headers.forEach { (h, v) -> conn.setRequestProperty(h, v) }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                val msg = try {
                    val err = JSONObject(text).opt("error")
                    if (err is JSONObject) err.optString("message") else err?.toString()
                } catch (e: Exception) {
                    null
                }
                throw Exception("($code) ${msg?.ifBlank { null } ?: text.take(200)}")
            }

            val json = JSONObject(text)
            return if (p == AiProvider.CLAUDE) {
                val content = json.getJSONArray("content")
                buildString {
                    for (i in 0 until content.length()) {
                        val block = content.getJSONObject(i)
                        if (block.optString("type") == "text") append(block.optString("text"))
                    }
                }.trim()
            } else {
                json.getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").optString("content").trim()
            }
        } finally {
            conn.disconnect()
        }
    }
}
