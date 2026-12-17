package com.astra.ai

import com.astra.ai.model.AstraAction
import com.astra.ai.model.SmartCalculators
import com.astra.ai.model.SmartIntentRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartToolsTest {
    @Test
    fun routesOfflineCommands() {
        assertTrue(SmartIntentRouter.route("/calc 2 + 3") is AstraAction.LocalReply)
        assertTrue(SmartIntentRouter.route("emi 500000 10.5 5") is AstraAction.LocalReply)
        assertTrue(SmartIntentRouter.route("gst 1000 18") is AstraAction.LocalReply)
        assertEquals(AstraAction.OpenBrowser("https://google.com"), SmartIntentRouter.route("open google.com"))
        assertEquals(AstraAction.AddExpense(150.0, "auto"), SmartIntentRouter.route("expense 150 auto"))
        assertTrue(SmartIntentRouter.route("app banao notes app") is AstraAction.OpenAppBuilder)
        assertEquals(AstraAction.OpenImageResizer, SmartIntentRouter.route("resize photo"))
        assertEquals(AstraAction.SendToAi, SmartIntentRouter.route("aaj mausam kaisa hai?"))
    }

    @Test
    fun gstMath() {
        assertTrue(SmartCalculators.gst(1000.0, 18.0).contains("180"))
    }
}
