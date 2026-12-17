package com.astra.ai.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiKeys(
    val geminiKey: String = "",
    val groqKey: String = "",
    val mistralKey: String = "",
    val githubToken: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL
) {
    val hasAnyKey: Boolean
        get() = geminiKey.isNotBlank() || groqKey.isNotBlank() || mistralKey.isNotBlank() || githubToken.isNotBlank()

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
    }
}

data class AiReply(val text: String, val provider: String)

class MultiAiRouter(private val keys: AiKeys) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun ask(
        prompt: String,
        systemPrompt: String = "You are Astra, a helpful AI assistant. Reply in the user's language (Hindi/Hinglish/English)."
    ): AiReply = withContext(Dispatchers.IO) {
        val attempts: List<Pair<String, () -> String?>> = listOf(
            "Gemini" to { if (keys.geminiKey.isNotBlank()) callGemini(prompt, systemPrompt) else null },
            "Groq" to { if (keys.groqKey.isNotBlank()) callOpenAiCompat("https://api.groq.com/openai/v1/chat/completions", keys.groqKey, "llama-3.3-70b-versatile", prompt, systemPrompt) else null },
            "Mistral" to { if (keys.mistralKey.isNotBlank()) callOpenAiCompat("https://api.mistral.ai/v1/chat/completions", keys.mistralKey, "mistral-small-latest", prompt, systemPrompt) else null },
            "GitHub Models" to { if (keys.githubToken.isNotBlank()) callOpenAiCompat("https://models.inference.ai.azure.com/chat/completions", keys.githubToken, "gpt-4o-mini", prompt, systemPrompt) else null }
        )

        val errors = mutableListOf<String>()
        for ((name, call) in attempts) {
            try {
                val result = call()
                if (!result.isNullOrBlank()) return@withContext AiReply(result.trim(), name)
            } catch (e: Exception) {
                errors.add("$name: ${e.message}")
            }
        }
        AiReply(
            text = if (errors.isEmpty()) "Settings mein kam se kam ek Free API Key add karein."
                   else "Sabhi AI providers busy hain:\n${errors.joinToString("\n")}",
            provider = "Offline"
        )
    }

    private fun callGemini(prompt: String, systemPrompt: String): String {
        val model = keys.geminiModel.ifBlank { AiKeys.DEFAULT_GEMINI_MODEL }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val body = JSONObject().apply {
            put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
        }
        // Key header me jati hai (URL/log me nahi dikhti)
        val req = Request.Builder().url(url)
            .addHeader("x-goog-api-key", keys.geminiKey)
            .post(body.toString().toRequestBody(jsonType)).build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("HTTP ${res.code}")
            val json = JSONObject(res.body?.string().orEmpty())
            return json.getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts")
                .getJSONObject(0).getString("text")
        }
    }

    private fun callOpenAiCompat(url: String, token: String, model: String, prompt: String, systemPrompt: String): String {
        val body = JSONObject().apply {
            put("model", model)
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                put(JSONObject().put("role", "user").put("content", prompt))
            })
        }
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $token")
            .post(body.toString().toRequestBody(jsonType))
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("HTTP ${res.code}")
            val json = JSONObject(res.body?.string().orEmpty())
            return json.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content")
        }
    }
}
