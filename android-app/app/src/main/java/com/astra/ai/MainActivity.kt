package com.astra.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.astra.ai.ui.AstraRoot
import com.astra.ai.ui.theme.AstraTheme
import com.astra.ai.viewmodel.AstraViewModel
import com.google.firebase.auth.FirebaseAuth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Ensure Firebase authenticated session exists before API calls
        if (FirebaseState.isReady(this)) {
            val auth = FirebaseAuth.getInstance()
            if (auth.currentUser == null) {
                auth.signInAnonymously()
            }
        }

        setContent {
            // README_INTEGRATION: app wrapped in the bundle's cyan/violet AstraTheme (dark, to match existing chat)
            AstraTheme(darkTheme = true) {
                val vm: AstraViewModel = viewModel()
                intent?.getStringExtra("open_task_id")?.let { taskId ->
                    vm.startTaskPolling(taskId)
                }
                AstraRoot(astraViewModel = vm)
            }
        }
    }
}
