package com.astra.ai.model

sealed class AstraAction {
    data class OpenBrowser(val url: String) : AstraAction()
    data class OpenAppBuilder(val idea: String) : AstraAction()
    data class LocalReply(val text: String) : AstraAction()
    data class AddExpense(val amount: Double, val note: String) : AstraAction()
    data class MarkAttendance(val isPresent: Boolean) : AstraAction()
    data object ShowTrackerReport : AstraAction()
    data object OpenImageResizer : AstraAction()
    data object SendToAi : AstraAction()
}

object SmartIntentRouter {
    fun route(raw: String): AstraAction {
        val text = raw.trim()
        val low = text.lowercase()

        QuickToolsRouter.tryHandleLocally(text)?.let {
            return AstraAction.LocalReply(it)
        }

        if (low.startsWith("app banao") || low.startsWith("build app") || low.startsWith("make app")) {
            return AstraAction.OpenAppBuilder(text)
        }

        Regex("""^(?:open|browser|kholo|browse)\s+(\S+)""").find(low)?.let {
            val target = it.groupValues[1]
            val url = when {
                target.startsWith("http") -> target
                target.contains(".") -> "https://$target"
                else -> "https://www.google.com/search?q=$target"
            }
            return AstraAction.OpenBrowser(url)
        }

        Regex("""^(?:expense|kharcha|spent)\s+(\d+(?:\.\d+)?)\s*(.*)$""").find(low)?.let {
            val amt = it.groupValues[1].toDouble()
            val note = it.groupValues[2].ifBlank { "General" }
            return AstraAction.AddExpense(amt, note)
        }

        if (low.contains("attendance present") || low == "present") return AstraAction.MarkAttendance(true)
        if (low.contains("attendance absent") || low == "absent") return AstraAction.MarkAttendance(false)
        if (low.contains("tracker report") || low.contains("kharcha report") || low.contains("attendance report")) {
            return AstraAction.ShowTrackerReport
        }

        Regex("""^emi\s+(\d+(?:\.\d+)?)\s+(\d+(?:\.\d+)?)\s+(\d+(?:\.\d+)?)$""").find(low)?.let {
            return AstraAction.LocalReply(
                SmartCalculators.emi(it.groupValues[1].toDouble(), it.groupValues[2].toDouble(), it.groupValues[3].toDouble())
            )
        }

        Regex("""^gst\s+(\d+(?:\.\d+)?)\s+(\d+(?:\.\d+)?)$""").find(low)?.let {
            return AstraAction.LocalReply(
                SmartCalculators.gst(it.groupValues[1].toDouble(), it.groupValues[2].toDouble())
            )
        }

        Regex("""^age\s+(\d{4}-\d{2}-\d{2})$""").find(low)?.let {
            return AstraAction.LocalReply(SmartCalculators.age(it.groupValues[1]))
        }

        if (low.contains("resize") || low.contains("kb compress") || low.contains("photo size")) {
            return AstraAction.OpenImageResizer
        }

        return AstraAction.SendToAi
    }
}
