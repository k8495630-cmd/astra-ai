package com.astra.ai.model

import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object QuickToolsRouter {
    fun tryHandleLocally(input: String): String? {
        val text = input.trim()
        return when {
            text.startsWith("/pass") -> {
                val len = text.removePrefix("/pass").trim().toIntOrNull()?.coerceIn(8, 32) ?: 14
                "Generated password: `${generatePassword(len)}`"
            }
            text.startsWith("/calc ") -> {
                val expr = text.removePrefix("/calc ").trim()
                evalSimple(expr)?.let { "Result: **$it**" }
                    ?: "Format: `/calc 250 * 4` ya `/calc 100 + 50`"
            }
            text.equals("/time", ignoreCase = true) || text.equals("/date", ignoreCase = true) -> {
                SimpleDateFormat("EEE, dd MMM yyyy • hh:mm a", Locale.getDefault()).format(Date())
            }
            text.equals("/help", ignoreCase = true) -> {
                """
                Offline commands:
                • `/calc 120 * 5` — instant math
                • `/pass 16` — strong password
                • `/time` — current date & time
                • `emi 500000 10.5 5` — EMI calculator
                • `gst 1000 18` — GST calculator
                • `age 2002-05-14` — exact age
                • `expense 150 auto` — daily expense
                • `present` / `absent` — attendance
                • `browser google.com` — floating mini-browser
                • `app banao Notes app` — AI App Builder
                """.trimIndent()
            }
            else -> null
        }
    }

    private fun generatePassword(length: Int): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#\$%&*!"
        val rng = SecureRandom()
        return (1..length).map { chars[rng.nextInt(chars.length)] }.joinToString("")
    }

    private fun evalSimple(expr: String): Double? {
        val match = Regex("""^\s*(-?\d+(?:\.\d+)?)\s*([+\-*/%])\s*(-?\d+(?:\.\d+)?)\s*$""").find(expr)
            ?: return null
        val a = match.groupValues[1].toDouble()
        val op = match.groupValues[2]
        val b = match.groupValues[3].toDouble()
        return when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            "/" -> if (b != 0.0) a / b else null
            "%" -> a % b
            else -> null
        }
    }
}
