package com.astra.ai.viewmodel

import android.app.Application
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.astra.ai.builder.AppBuildState
import com.astra.ai.builder.BuildPhase
import com.astra.ai.builder.GitHubAppBuilder
import com.astra.ai.model.AstraAction
import com.astra.ai.model.ChatRequestDto
import com.astra.ai.model.ChatStorageHelper
import com.astra.ai.model.DailyTrackerManager
import com.astra.ai.model.ImageResizerUtil
import com.astra.ai.model.MemoryCreateDto
import com.astra.ai.model.SmartIntentRouter
import com.astra.ai.network.AiKeys
import com.astra.ai.network.MultiAiRouter
import com.astra.ai.network.NetworkClient
import com.astra.ai.tools.AiKeyStore
import com.astra.ai.ui.UiChatMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** One-shot UI events from the Tools hub to the root navigation. */
sealed class ToolsEvent {
    data object OpenAppBuilder : ToolsEvent()
    data object PickImageForResize : ToolsEvent()
    data class OpenBrowser(val url: String) : ToolsEvent()
    data class TaskCreated(val taskId: String) : ToolsEvent()
    data class Toast(val text: String) : ToolsEvent()
}

data class ResizeResult(val file: File, val sizeKb: Long, val savedToGallery: Boolean)

/**
 * Features-bundle ka state: offline tools chat (SmartIntentRouter), multi-AI router
 * (user ki local keys, warna Astra backend), daily tracker, photo resizer, AI App Builder.
 */
class ToolsViewModel(app: Application) : AndroidViewModel(app) {
    private val keyStore = AiKeyStore(app)
    private val storage = ChatStorageHelper(app)
    private val tracker = DailyTrackerManager(app)

    private val _keys = MutableStateFlow(keyStore.load())
    val keys: StateFlow<AiKeys> = _keys.asStateFlow()

    private val _githubUser = MutableStateFlow(keyStore.githubUser())
    val githubUser: StateFlow<String> = _githubUser.asStateFlow()

    private val _messages = MutableStateFlow(runCatching { storage.load() }.getOrDefault(emptyList()))
    val messages: StateFlow<List<UiChatMessage>> = _messages.asStateFlow()

    private val _input = MutableStateFlow("")
    val input: StateFlow<String> = _input.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _buildState = MutableStateFlow(AppBuildState())
    val buildState: StateFlow<AppBuildState> = _buildState.asStateFlow()

    private val _builderIdea = MutableStateFlow("")
    val builderIdea: StateFlow<String> = _builderIdea.asStateFlow()

    private val _resizeResult = MutableStateFlow<ResizeResult?>(null)
    val resizeResult: StateFlow<ResizeResult?> = _resizeResult.asStateFlow()

    private val _events = Channel<ToolsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var genJob: Job? = null
    private var buildJob: Job? = null

    fun setInput(text: String) { _input.value = text }

    fun saveKeys(keys: AiKeys, githubUser: String) {
        keyStore.save(keys, githubUser)
        _keys.value = keyStore.load()
        _githubUser.value = githubUser.trim()
        _events.trySend(ToolsEvent.Toast("AI keys phone par save ho gayi"))
    }

    fun clearKeys() {
        keyStore.clear()
        _keys.value = keyStore.load()
        _githubUser.value = ""
    }

    fun send(raw: String = _input.value) {
        val text = raw.trim()
        if (text.isEmpty() || _isGenerating.value) return
        _input.value = ""
        add(UiChatMessage(UUID.randomUUID().toString(), text, isUser = true))

        when (val action = SmartIntentRouter.route(text)) {
            is AstraAction.LocalReply -> bot(action.text)
            is AstraAction.OpenBrowser -> {
                bot("Mini browser khul raha hai: ${action.url}")
                _events.trySend(ToolsEvent.OpenBrowser(action.url))
            }
            is AstraAction.OpenAppBuilder -> openAppBuilder(action.idea)
            is AstraAction.AddExpense -> bot(tracker.addExpense(action.amount, action.note))
            is AstraAction.MarkAttendance -> bot(tracker.markAttendance(action.isPresent))
            AstraAction.ShowTrackerReport -> bot(tracker.summaryReport())
            AstraAction.OpenImageResizer -> {
                bot("Photo choose karein, main use chhota (KB) kar dunga.")
                _events.trySend(ToolsEvent.PickImageForResize)
            }
            AstraAction.SendToAi -> askAi(text)
        }
    }

    fun openAppBuilder(idea: String = "") {
        val cleaned = idea.replace(Regex("^(app banao|build app|make app)\\s*", RegexOption.IGNORE_CASE), "").trim()
        _builderIdea.value = cleaned
        _events.trySend(ToolsEvent.OpenAppBuilder)
    }

    private fun askAi(text: String) {
        genJob = viewModelScope.launch {
            _isGenerating.value = true
            try {
                val k = _keys.value
                if (k.hasAnyKey) {
                    val reply = MultiAiRouter(k).ask(text)
                    bot(if (reply.provider == "Offline") reply.text else "${reply.text}\n\n— ${reply.provider}")
                } else {
                    // Koi local key nahi: Astra ka apna backend (server-side Gemini) use karein
                    val res = NetworkClient.api.sendMessage(ChatRequestDto(message = text, sessionId = "tools"))
                    bot(res.reply)
                    res.createdTaskId?.let { _events.trySend(ToolsEvent.TaskCreated(it)) }
                }
            } catch (e: CancellationException) {
                bot("(Ruk gaya)")
                throw e
            } catch (e: Exception) {
                bot("Connection error: ${e.localizedMessage ?: "AI tak nahi pahunch paye"}. AI Keys me free key add kar sakte hain.")
            } finally {
                _isGenerating.value = false
            }
        }
    }

    fun stopGenerating() {
        genJob?.cancel()
        _isGenerating.value = false
    }

    fun regenerate() {
        if (_isGenerating.value) return
        val list = _messages.value
        val lastUser = list.lastOrNull { it.isUser } ?: return
        if (list.lastOrNull()?.isUser == false) {
            _messages.value = list.dropLast(1)
            persist()
        }
        askAi(lastUser.text)
    }

    fun saveToMemory(text: String) {
        viewModelScope.launch {
            try {
                NetworkClient.api.createMemory(MemoryCreateDto(fact = text.take(500), category = "saved_chat"))
                _events.trySend(ToolsEvent.Toast("Memory me save ho gaya"))
            } catch (e: Exception) {
                _events.trySend(ToolsEvent.Toast("Memory save nahi hua: ${e.localizedMessage}"))
            }
        }
    }

    fun clearChat() {
        _messages.value = emptyList()
        storage.clear()
    }

    fun exportChat(): String = storage.exportMarkdown(_messages.value)

    // ---------- Photo resizer ----------
    fun resizeImage(uri: Uri, targetKb: Int) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val ctx = getApplication<Application>()
                    val name = "astra_resized_${System.currentTimeMillis()}.jpg"
                    val file = ImageResizerUtil.compressToTargetKb(ctx, uri, targetKb, name) ?: return@runCatching null
                    var saved = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val values = ContentValues().apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME, name)
                            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/AstraAI")
                        }
                        ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)?.let { out ->
                            ctx.contentResolver.openOutputStream(out)?.use { it.write(file.readBytes()) }
                            saved = true
                        }
                    }
                    ResizeResult(file, file.length() / 1024, saved)
                }.getOrNull()
            }
            if (result == null) {
                bot("Photo resize nahi ho paya. Koi dusri JPG/PNG photo try karein.")
            } else {
                _resizeResult.value = result
                bot("Photo ready: ${result.sizeKb} KB" + if (result.savedToGallery) " (Gallery > Pictures/AstraAI me save)" else "")
            }
        }
    }

    fun dismissResizeResult() { _resizeResult.value = null }

    // ---------- AI App Builder ----------
    fun startBuild(appName: String, idea: String, user: String, token: String) {
        if (buildJob?.isActive == true) return
        val merged = _keys.value.copy(githubToken = token.ifBlank { _keys.value.githubToken })
        keyStore.save(merged, user)
        _keys.value = keyStore.load()
        _githubUser.value = user
        if (!merged.hasAnyKey) {
            _buildState.value = AppBuildState(
                phase = BuildPhase.FAILED,
                progressLog = listOf("Pehle AI Keys me Gemini / Groq / Mistral ki free key daalein."),
                error = "No AI key"
            )
            return
        }
        buildJob = viewModelScope.launch {
            GitHubAppBuilder(token, user, MultiAiRouter(merged))
                .buildAppEndToEnd(appName, idea) { state -> _buildState.value = state }
        }
    }

    // ---------- helpers ----------
    private fun bot(text: String) = add(UiChatMessage(UUID.randomUUID().toString(), text, isUser = false))

    private fun add(msg: UiChatMessage) {
        _messages.value = _messages.value + msg
        persist()
    }

    private fun persist() {
        runCatching { storage.save(_messages.value) }
    }
}
