package com.astra.ai.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.astra.ai.model.*
import com.astra.ai.network.NetworkClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID

class AstraViewModel : ViewModel() {

    // Opens to a completely empty chat screen (no welcome cards, no robot avatar, no dashboard)
    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _tasks = MutableStateFlow<List<TaskItem>>(emptyList())
    val tasks: StateFlow<List<TaskItem>> = _tasks.asStateFlow()

    private val _selectedTaskForDetails = MutableStateFlow<TaskItem?>(null)
    val selectedTaskForDetails: StateFlow<TaskItem?> = _selectedTaskForDetails.asStateFlow()

    private val _memories = MutableStateFlow<List<MemoryItem>>(emptyList())
    val memories: StateFlow<List<MemoryItem>> = _memories.asStateFlow()

    private val _pendingAttachments = MutableStateFlow<List<AttachmentUploadResponse>>(emptyList())
    val pendingAttachments: StateFlow<List<AttachmentUploadResponse>> = _pendingAttachments.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _voiceResponseEnabled = MutableStateFlow(true)
    val voiceResponseEnabled: StateFlow<Boolean> = _voiceResponseEnabled.asStateFlow()

    private val _selectedLanguage = MutableStateFlow("auto")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private var pollingJob: Job? = null

    fun setLanguage(lang: String) {
        _selectedLanguage.value = lang
    }

    fun toggleVoiceResponse(enabled: Boolean) {
        _voiceResponseEnabled.value = enabled
    }

    fun sendUserMessage(text: String, onSpeakReply: (String, String) -> Unit) {
        val cleanText = text.trim()
        if (cleanText.isEmpty() || _isSending.value) return

        val attachments = _pendingAttachments.value
        _pendingAttachments.value = emptyList()

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = cleanText,
            attachmentNames = attachments.map { it.filename }
        )
        _messages.value = _messages.value + userMsg
        _isSending.value = true

        viewModelScope.launch {
            try {
                val res = NetworkClient.api.sendMessage(
                    ChatRequestDto(
                        message = cleanText,
                        preferredLanguage = _selectedLanguage.value,
                        attachmentIds = attachments.map { it.attachmentId }
                    )
                )
                val botMsg = ChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = res.reply,
                    language = res.detectedLanguage,
                    linkedTaskId = res.createdTaskId
                )
                _messages.value = _messages.value + botMsg

                if (_voiceResponseEnabled.value) {
                    onSpeakReply(res.reply, res.detectedLanguage)
                }

                if (res.createdTaskId != null) {
                    startTaskPolling(res.createdTaskId)
                }
            } catch (e: Exception) {
                _messages.value = _messages.value + ChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = "Connection error: ${e.localizedMessage ?: "Unable to reach Astra Cloud"}"
                )
            } finally {
                _isSending.value = false
            }
        }
    }

    fun uploadUriAttachment(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri) ?: "application/octet-stream"
                var fileName = "upload_${System.currentTimeMillis()}"
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIndex >= 0) {
                        fileName = cursor.getString(nameIndex)
                    }
                }
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
                val requestBody = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
                val part = MultipartBody.Part.createFormData("file", fileName, requestBody)
                val uploaded = NetworkClient.api.uploadAttachment(part)
                _pendingAttachments.value = _pendingAttachments.value + uploaded
            } catch (_: Exception) {
            }
        }
    }

    fun startTaskPolling(taskId: String) {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (true) {
                try {
                    val task = NetworkClient.api.getTaskDetail(taskId)
                    refreshTasksList()
                    // Automatically open Task Details screen ONLY when human input (OTP, CAPTCHA, or Approval) is required
                    if (task.state == TaskState.WAITING_FOR_OTP ||
                        task.state == TaskState.WAITING_FOR_APPROVAL ||
                        task.state == TaskState.WAITING_FOR_USER
                    ) {
                        _selectedTaskForDetails.value = task
                    } else if (_selectedTaskForDetails.value?.taskId == taskId) {
                        _selectedTaskForDetails.value = task
                    }

                    if (task.state == TaskState.COMPLETED ||
                        task.state == TaskState.FAILED ||
                        task.state == TaskState.CANCELLED
                    ) {
                        val summaryText = task.resultSummary ?: task.errorMessage ?: task.statusMessage
                        _messages.value = _messages.value + ChatMessage(
                            id = UUID.randomUUID().toString(),
                            isUser = false,
                            text = "[${task.state.name}] ${task.goal}\n$summaryText",
                            linkedTaskId = task.taskId
                        )
                        break
                    }
                } catch (_: Exception) {
                }
                delay(3000)
            }
        }
    }

    fun openTaskDetails(task: TaskItem) {
        _selectedTaskForDetails.value = task
        startTaskPolling(task.taskId)
    }

    fun closeTaskDetails() {
        _selectedTaskForDetails.value = null
    }

    fun submitTaskOtp(taskId: String, otp: String) {
        viewModelScope.launch {
            try {
                NetworkClient.api.submitOtp(taskId, OtpSubmitDto(otp.trim()))
                startTaskPolling(taskId)
            } catch (_: Exception) {
            }
        }
    }

    fun submitTaskApproval(taskId: String, approved: Boolean) {
        viewModelScope.launch {
            try {
                NetworkClient.api.approveTask(taskId, ApprovalSubmitDto(approved))
                startTaskPolling(taskId)
            } catch (_: Exception) {
            }
        }
    }

    fun cancelTask(taskId: String) {
        viewModelScope.launch {
            try {
                NetworkClient.api.cancelTask(taskId)
                refreshTasksList()
            } catch (_: Exception) {
            }
        }
    }

    fun refreshTasksList() {
        viewModelScope.launch {
            try {
                _tasks.value = NetworkClient.api.getTasks()
            } catch (_: Exception) {
            }
        }
    }

    fun refreshMemories() {
        viewModelScope.launch {
            try {
                _memories.value = NetworkClient.api.getMemories().memories
            } catch (_: Exception) {
            }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            try {
                NetworkClient.api.deleteMemory(memoryId)
                refreshMemories()
            } catch (_: Exception) {
            }
        }
    }

    fun savePhoneWithConsent(phone: String) {
        viewModelScope.launch {
            try {
                NetworkClient.api.savePhoneWithConsent(PhoneSaveDto(phone, consentGiven = true))
            } catch (_: Exception) {
            }
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            try {
                NetworkClient.api.deleteAllUserData()
                _messages.value = emptyList()
                _tasks.value = emptyList()
                _memories.value = emptyList()
            } catch (_: Exception) {
            }
        }
    }
}
