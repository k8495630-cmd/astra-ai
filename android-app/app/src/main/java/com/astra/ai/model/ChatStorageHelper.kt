package com.astra.ai.model

import android.content.Context
import com.astra.ai.ui.UiChatMessage
import org.json.JSONArray
import org.json.JSONObject

class ChatStorageHelper(context: Context) {
    private val prefs = context.getSharedPreferences("astra_chat_history", Context.MODE_PRIVATE)

    fun save(messages: List<UiChatMessage>) {
        val arr = JSONArray()
        messages.takeLast(200).forEach { msg ->
            arr.put(JSONObject().apply {
                put("id", msg.id)
                put("text", msg.text)
                put("isUser", msg.isUser)
                put("timestamp", msg.timestamp)
            })
        }
        prefs.edit().putString("messages", arr.toString()).apply()
    }

    fun load(): List<UiChatMessage> {
        val raw = prefs.getString("messages", null) ?: return emptyList()
        val arr = JSONArray(raw)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            UiChatMessage(
                id = o.getString("id"),
                text = o.getString("text"),
                isUser = o.getBoolean("isUser"),
                timestamp = o.optLong("timestamp", 0L)
            )
        }
    }

    fun clear() = prefs.edit().remove("messages").apply()

    fun exportMarkdown(messages: List<UiChatMessage>): String =
        messages.joinToString("\n\n") { if (it.isUser) "**You:** ${it.text}" else "**Astra:** ${it.text}" }
}
