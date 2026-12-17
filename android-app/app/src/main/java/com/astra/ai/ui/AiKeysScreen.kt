package com.astra.ai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.astra.ai.network.AiKeys

/** User ki apni free AI keys — sirf is phone par encrypted save hoti hain, kabhi APK/repo me nahi. */
@Composable
fun AiKeysScreen(
    keys: AiKeys,
    githubUser: String,
    onSave: (AiKeys, String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit
) {
    var gemini by remember(keys) { mutableStateOf(keys.geminiKey) }
    var geminiModel by remember(keys) { mutableStateOf(keys.geminiModel) }
    var groq by remember(keys) { mutableStateOf(keys.groqKey) }
    var mistral by remember(keys) { mutableStateOf(keys.mistralKey) }
    var ghToken by remember(keys) { mutableStateOf(keys.githubToken) }
    var ghUser by remember(githubUser) { mutableStateOf(githubUser) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("AI Keys (optional)", style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            "Keys na hon to Tools chat Astra ke server wale AI se chalta hai. Apni free key daalne par " +
                "Gemini → Groq → Mistral → GitHub Models order me try hota hai. Keys sirf is phone par encrypted rehti hain.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        KeyField("Gemini API key (aistudio.google.com)", gemini) { gemini = it }
        OutlinedTextField(
            value = geminiModel, onValueChange = { geminiModel = it },
            label = { Text("Gemini model") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        KeyField("Groq API key (console.groq.com)", groq) { groq = it }
        KeyField("Mistral API key (console.mistral.ai)", mistral) { mistral = it }
        OutlinedTextField(
            value = ghUser, onValueChange = { ghUser = it },
            label = { Text("GitHub username (App Builder)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        KeyField("GitHub token (App Builder + GitHub Models)", ghToken) { ghToken = it }

        Button(
            onClick = {
                onSave(
                    AiKeys(
                        geminiKey = gemini, groqKey = groq, mistralKey = mistral, githubToken = ghToken,
                        geminiModel = geminiModel.ifBlank { AiKeys.DEFAULT_GEMINI_MODEL }
                    ),
                    ghUser
                )
                onBack()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save") }
        OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) { Text("Sab keys hatao") }
    }
}

@Composable
private fun KeyField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth()
    )
}
