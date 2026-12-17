package com.astra.ai.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.astra.ai.viewmodel.AstraViewModel
import com.astra.ai.viewmodel.ToolsEvent
import com.astra.ai.viewmodel.ToolsViewModel
import com.astra.ai.voice.VoiceAssistantManager

enum class AstraScreen { CHAT, TOOLS, APP_BUILDER, AI_KEYS }

private val PROMPT_CHIPS = mapOf(
    "Summarize" to "Summarize: ",
    "Translate Hindi" to "Translate to Hindi: ",
    "Fix Code" to "Fix this code:\n"
)

/**
 * App ka root: existing Astra chat (backend, tasks, OTP/approval, memory) + features bundle
 * (Tools hub, App Builder, AI Keys, floating mini browser, photo resizer).
 */
@Composable
fun AstraRoot(astraViewModel: AstraViewModel) {
    val context = LocalContext.current
    val tools: ToolsViewModel = viewModel()

    var screen by remember { mutableStateOf(AstraScreen.CHAT) }
    var previous by remember { mutableStateOf(AstraScreen.CHAT) }
    fun go(to: AstraScreen) { previous = screen; screen = to }

    var browserUrl by remember { mutableStateOf<String?>(null) }
    var browserVisible by remember { mutableStateOf(true) }
    var showResizeTarget by remember { mutableStateOf(false) }
    var resizeTargetKb by remember { mutableIntStateOf(50) }

    val resizePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { tools.resizeImage(it, resizeTargetKb) }
    }

    LaunchedEffect(Unit) {
        tools.events.collect { ev ->
            when (ev) {
                ToolsEvent.OpenAppBuilder -> go(AstraScreen.APP_BUILDER)
                ToolsEvent.PickImageForResize -> showResizeTarget = true
                is ToolsEvent.OpenBrowser -> { browserUrl = ev.url; browserVisible = true }
                is ToolsEvent.TaskCreated -> astraViewModel.startTaskPolling(ev.taskId)
                is ToolsEvent.Toast -> Toast.makeText(context, ev.text, Toast.LENGTH_SHORT).show()
            }
        }
    }

    BackHandler(enabled = screen != AstraScreen.CHAT) {
        screen = if (screen == AstraScreen.TOOLS || previous == screen) AstraScreen.CHAT else previous
    }

    Box(Modifier.fillMaxSize()) {
        when (screen) {
            AstraScreen.CHAT -> AstraMainScreen(
                viewModel = astraViewModel,
                onOpenTools = { go(AstraScreen.TOOLS) },
                onOpenAppBuilder = { tools.openAppBuilder() },
                onOpenAiKeys = { go(AstraScreen.AI_KEYS) },
                onOpenBrowser = { browserUrl = "https://www.google.com"; browserVisible = true }
            )
            AstraScreen.TOOLS -> ToolsHub(
                tools = tools,
                onBack = { screen = AstraScreen.CHAT },
                onOpenKeys = { go(AstraScreen.AI_KEYS) },
                onOpenBrowser = { browserUrl = it; browserVisible = true }
            )
            AstraScreen.APP_BUILDER -> {
                val buildState by tools.buildState.collectAsState()
                val idea by tools.builderIdea.collectAsState()
                val keys by tools.keys.collectAsState()
                val ghUser by tools.githubUser.collectAsState()
                Box(Modifier.fillMaxSize().statusBarsPadding()) {
                    AppBuilderScreen(
                        buildState = buildState,
                        initialIdea = idea,
                        initialGithubUser = ghUser,
                        initialGithubToken = keys.githubToken,
                        hasAiKey = keys.geminiKey.isNotBlank() || keys.groqKey.isNotBlank() ||
                            keys.mistralKey.isNotBlank() || keys.githubToken.isNotBlank(),
                        onOpenAiKeys = { go(AstraScreen.AI_KEYS) },
                        onStartBuild = { name, appIdea, user, token -> tools.startBuild(name, appIdea, user, token) },
                        onBack = { screen = if (previous == AstraScreen.APP_BUILDER) AstraScreen.CHAT else previous }
                    )
                }
            }
            AstraScreen.AI_KEYS -> {
                val keys by tools.keys.collectAsState()
                val ghUser by tools.githubUser.collectAsState()
                AiKeysScreen(
                    keys = keys,
                    githubUser = ghUser,
                    onSave = { k, u -> tools.saveKeys(k, u) },
                    onClear = { tools.clearKeys() },
                    onBack = { screen = if (previous == AstraScreen.AI_KEYS) AstraScreen.CHAT else previous }
                )
            }
        }

        browserUrl?.let { url ->
            key(url) {
                Box(Modifier.fillMaxSize().statusBarsPadding()) {
                    FloatingMiniBrowser(
                        initialUrl = url,
                        isVisible = browserVisible,
                        onToggleVisibility = { browserVisible = !browserVisible },
                        onClose = { browserUrl = null }
                    )
                }
            }
        }
    }

    if (showResizeTarget) {
        AlertDialog(
            onDismissRequest = { showResizeTarget = false },
            title = { Text("Photo kitni KB ki chahiye?") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(20, 50, 100, 200).forEach { kb ->
                        FilterChip(
                            selected = resizeTargetKb == kb,
                            onClick = { resizeTargetKb = kb },
                            label = { Text("$kb KB") }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showResizeTarget = false
                    resizePicker.launch("image/*")
                }) { Text("Photo choose karein") }
            },
            dismissButton = { TextButton(onClick = { showResizeTarget = false }) { Text("Cancel") } }
        )
    }

    val resizeResult by tools.resizeResult.collectAsState()
    resizeResult?.let { res ->
        AlertDialog(
            onDismissRequest = { tools.dismissResizeResult() },
            title = { Text("Photo ready (${res.sizeKb} KB)") },
            text = {
                Text(if (res.savedToGallery) "Gallery > Pictures/AstraAI me save ho gayi." else "Share karke save karein.")
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", res.file)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "image/jpeg"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(send, "Photo share karein"))
                    }
                    tools.dismissResizeResult()
                }) { Text("Share") }
            },
            dismissButton = { TextButton(onClick = { tools.dismissResizeResult() }) { Text("Close") } }
        )
    }
}

@Composable
private fun ToolsHub(
    tools: ToolsViewModel,
    onBack: () -> Unit,
    onOpenKeys: () -> Unit,
    onOpenBrowser: (String) -> Unit
) {
    val context = LocalContext.current
    val messages by tools.messages.collectAsState()
    val input by tools.input.collectAsState()
    val generating by tools.isGenerating.collectAsState()
    var listening by remember { mutableStateOf(false) }

    val voice = remember {
        VoiceAssistantManager(
            context = context,
            onTranscriptReady = { tools.setInput(it) },
            onListeningChanged = { listening = it }
        )
    }
    DisposableEffect(Unit) { onDispose { voice.release() } }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) voice.startListening("auto")
    }

    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        AstraMainShell(
            messages = messages,
            inputText = input,
            isGenerating = generating,
            isListening = listening,
            onInputChange = { tools.setInput(it) },
            onSend = { tools.send() },
            onMicClick = {
                if (listening) voice.stopListening() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
            },
            onAttachClick = { tools.send("resize photo") },
            onStopGenerating = { tools.stopGenerating() },
            onCopyMessage = { copyToClipboard(context, it) },
            onSpeakMessage = { voice.speak(it, if (it.any { c -> c in '\u0900'..'\u097F' }) "hi" else "en") },
            onShareMessage = { shareText(context, it) },
            onSaveMemory = { tools.saveToMemory(it) },
            onRegenerate = { tools.regenerate() },
            onOpenAppBuilder = { tools.openAppBuilder() },
            onOpenBrowser = onOpenBrowser,
            onQuickCommand = { cmd ->
                val prefix = PROMPT_CHIPS[cmd]
                if (prefix != null) tools.setInput(prefix) else tools.send(cmd)
            },
            onBackToChat = onBack,
            onOpenSettings = onOpenKeys,
            onClearChat = { tools.clearChat() }
        )
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Astra", text))
    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
}

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Share"))
}
