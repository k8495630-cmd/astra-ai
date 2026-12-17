package com.astra.ai.model

import java.time.LocalDate
import java.time.Period
import kotlin.math.pow

object SmartCalculators {
    fun emi(principal: Double, annualRatePct: Double, years: Double): String {
        val monthlyRate = annualRatePct / 12.0 / 100.0
        val months = (years * 12).toInt().coerceAtLeast(1)
        val emi = if (monthlyRate == 0.0) principal / months
        else principal * monthlyRate * (1 + monthlyRate).pow(months) / ((1 + monthlyRate).pow(months) - 1)
        val total = emi * months
        val interest = total - principal
        return """
            EMI Breakdown
            • Monthly EMI: ₹${"%.2f".format(emi)}
            • Total Interest: ₹${"%.2f".format(interest)}
            • Total Payment: ₹${"%.2f".format(total)} ($months months)
        """.trimIndent()
    }

    fun gst(amount: Double, gstPct: Double): String {
        val tax = amount * (gstPct / 100.0)
        return """
            GST (${gstPct}%)
            • Base Amount: ₹${"%.2f".format(amount)}
            • GST Amount: ₹${"%.2f".format(tax)} (CGST ₹${"%.2f".format(tax / 2)} + SGST ₹${"%.2f".format(tax / 2)})
            • Total (Incl. GST): ₹${"%.2f".format(amount + tax)}
        """.trimIndent()
    }

    fun age(dobIso: String): String {
        return try {
            val dob = LocalDate.parse(dobIso)
            val p = Period.between(dob, LocalDate.now())
            "Exact Age: ${p.years} years, ${p.months} months, ${p.days} days"
        } catch (_: Exception) {
            "Use format: age 2002-05-14"
        }
    }
}
