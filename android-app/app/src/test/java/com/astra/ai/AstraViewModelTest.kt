package com.astra.ai

import com.astra.ai.viewmodel.AstraViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AstraViewModelTest {
    @Test
    fun initialChatScreenIsCompletelyEmpty() {
        val vm = AstraViewModel()
        assertTrue(vm.messages.value.isEmpty())
        assertEquals("auto", vm.selectedLanguage.value)
        assertTrue(vm.voiceResponseEnabled.value)
    }
}
