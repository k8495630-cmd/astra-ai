package com.astra.ai.model

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DailyTrackerManager(context: Context) {
    private val prefs = context.getSharedPreferences("astra_tracker", Context.MODE_PRIVATE)
    private val fmt = SimpleDateFormat("dd MMM", Locale.getDefault())

    fun addExpense(amount: Double, note: String): String {
        val arr = JSONArray(prefs.getString("expenses", "[]"))
        arr.put(JSONObject().apply {
            put("amount", amount)
            put("note", note)
            put("date", fmt.format(Date()))
        })
        prefs.edit().putString("expenses", arr.toString()).apply()
        return "Added ₹${"%.0f".format(amount)} ($note). Total entries: ${arr.length()}"
    }

    fun markAttendance(isPresent: Boolean): String {
        val key = if (isPresent) "present" else "absent"
        val updated = prefs.getInt(key, 0) + 1
        prefs.edit().putInt(key, updated).apply()
        return getAttendanceLine()
    }

    private fun getAttendanceLine(): String {
        val p = prefs.getInt("present", 0)
        val a = prefs.getInt("absent", 0)
        val total = p + a
        val pct = if (total == 0) 0.0 else (p * 100.0 / total)
        return "Attendance: $p Present / $a Absent (${"%.1f".format(pct)}%)"
    }

    fun summaryReport(): String {
        val arr = JSONArray(prefs.getString("expenses", "[]"))
        var total = 0.0
        val recent = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            total += o.getDouble("amount")
            if (i >= arr.length() - 5) {
                recent.add("• ${o.getString("date")}: ₹${"%.0f".format(o.getDouble("amount"))} — ${o.getString("note")}")
            }
        }
        return buildString {
            appendLine("Daily Tracker Report")
            appendLine(getAttendanceLine())
            appendLine("Total Expenses: ₹${"%.2f".format(total)}")
            if (recent.isNotEmpty()) {
                appendLine("\nRecent:")
                recent.forEach { appendLine(it) }
            }
        }.trim()
    }
}
