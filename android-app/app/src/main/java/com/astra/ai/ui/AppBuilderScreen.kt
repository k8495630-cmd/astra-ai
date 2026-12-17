package com.astra.ai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.astra.ai.builder.AppBuildState
import com.astra.ai.builder.BuildPhase

@Composable
fun AppBuilderScreen(
    buildState: AppBuildState,
    initialIdea: String = "",
    initialGithubUser: String = "",
    initialGithubToken: String = "",
    hasAiKey: Boolean = true,
    onOpenAiKeys: () -> Unit = {},
    onStartBuild: (appName: String, idea: String, githubUser: String, githubToken: String) -> Unit,
    onBack: () -> Unit
) {
    var appName by remember { mutableStateOf("") }
    var appIdea by remember { mutableStateOf(initialIdea) }
    var githubUser by remember { mutableStateOf(initialGithubUser) }
    var githubToken by remember { mutableStateOf(initialGithubToken) }
    val uriHandler = LocalUriHandler.current
    val isBusy = buildState.phase in listOf(
        BuildPhase.PLANNING_ARCHITECTURE,
        BuildPhase.GENERATING_CODE,
        BuildPhase.CREATING_REPO,
        BuildPhase.UPLOADING_FILES,
        BuildPhase.WAITING_FOR_BUILD,
        BuildPhase.AUTO_FIXING
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Back") }
            Text("Astra App Builder", style = MaterialTheme.typography.headlineSmall)
        }

        if (!hasAiKey) {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "App Builder ke liye AI Keys me kam se kam ek free key (Gemini/Groq/Mistral) chahiye.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onOpenAiKeys) { Text("AI Keys") }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = appName,
                    onValueChange = { appName = it },
                    label = { Text("App Name (e.g. Quick Notes)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = appIdea,
                    onValueChange = { appIdea = it },
                    label = { Text("App mein kya-kya features chahiye?") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = githubUser,
                    onValueChange = { githubUser = it },
                    label = { Text("GitHub Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = githubToken,
                    onValueChange = { githubToken = it },
                    label = { Text("GitHub Token (repo + workflow)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Button(
            onClick = { onStartBuild(appName.ifBlank { "AstraApp" }, appIdea, githubUser.trim(), githubToken.trim()) },
            enabled = !isBusy && appIdea.isNotBlank() && githubUser.isNotBlank() && githubToken.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, null)
            Spacer(Modifier.width(8.dp))
            Text(if (isBusy) "App ban raha hai…" else "Plan, Code & Build APK")
        }

        if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            buildState.repoUrl?.let { url ->
                OutlinedButton(onClick = { uriHandler.openUri(url) }) { Text("Open Repo") }
            }
            buildState.actionsUrl?.let { url ->
                OutlinedButton(onClick = { uriHandler.openUri(url) }) { Text("Build Logs / APK") }
            }
        }

        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(buildState.progressLog) { log ->
                Text("• $log", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
