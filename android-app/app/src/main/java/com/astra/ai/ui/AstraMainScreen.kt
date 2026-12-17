package com.astra.ai.ui

import android.Manifest
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.astra.ai.model.ChatMessage
import com.astra.ai.model.TaskItem
import com.astra.ai.model.TaskState
import com.astra.ai.ui.theme.*
import com.astra.ai.viewmodel.AstraViewModel
import com.astra.ai.voice.VoiceAssistantManager
import java.io.File

enum class ActiveDrawerSection {
    NONE, MY_TASKS, MEMORY, CHAT_HISTORY, SETTINGS, SECURITY, ABOUT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AstraMainScreen(
    viewModel: AstraViewModel,
    onOpenTools: () -> Unit = {},
    onOpenAppBuilder: () -> Unit = {},
    onOpenAiKeys: () -> Unit = {},
    onOpenBrowser: () -> Unit = {}
) {
    val context = LocalContext.current
    val messages by viewModel.messages.collectAsState()
    val tasks by viewModel.tasks.collectAsState()
    val selectedTask by viewModel.selectedTaskForDetails.collectAsState()
    val memories by viewModel.memories.collectAsState()
    val pendingAttachments by viewModel.pendingAttachments.collectAsState()
    val isSending by viewModel.isSending.collectAsState()
    val voiceResponseEnabled by viewModel.voiceResponseEnabled.collectAsState()
    val selectedLanguage by viewModel.selectedLanguage.collectAsState()

    var inputText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showPlusSheet by remember { mutableStateOf(false) }
    var activeSection by remember { mutableStateOf(ActiveDrawerSection.NONE) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }

    val voiceManager = remember {
        VoiceAssistantManager(
            context = context,
            onTranscriptReady = { transcript ->
                inputText = transcript
            },
            onListeningChanged = { listening ->
                isListening = listening
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose { voiceManager.release() }
    }

    // Permissions & Pickers for Plus (+) Menu
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) voiceManager.startListening(selectedLanguage)
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.uploadUriAttachment(context, it) }
        showPlusSheet = false
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.uploadUriAttachment(context, it) }
        showPlusSheet = false
    }

    val genericFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.uploadUriAttachment(context, it) }
        showPlusSheet = false
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) {
            cameraTempUri?.let { viewModel.uploadUriAttachment(context, it) }
        }
        showPlusSheet = false
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val photoFile = File(context.cacheDir, "astra_cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", photoFile)
            cameraTempUri = uri
            cameraLauncher.launch(uri)
        }
    }

    Scaffold(
        containerColor = DeepNavyBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DeepNavyBackground,
                    titleContentColor = TextPrimaryWhite
                ),
                title = {
                    Text(
                        text = "Astra AI",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimaryWhite
                    )
                },
                actions = {
                    // Features bundle: Tools hub (calculators, tracker, resizer, App Builder, browser)
                    IconButton(onClick = onOpenTools) {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = "AI Tools",
                            tint = TextPrimaryWhite
                        )
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Menu",
                                tint = TextPrimaryWhite
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(ElevatedCardNavy)
                        ) {
                            DropdownMenuItem(
                                text = { Text("AI Tools", color = TextPrimaryWhite) },
                                onClick = { showMenu = false; onOpenTools() }
                            )
                            DropdownMenuItem(
                                text = { Text("App Builder", color = TextPrimaryWhite) },
                                onClick = { showMenu = false; onOpenAppBuilder() }
                            )
                            DropdownMenuItem(
                                text = { Text("Mini Browser", color = TextPrimaryWhite) },
                                onClick = { showMenu = false; onOpenBrowser() }
                            )
                            DropdownMenuItem(
                                text = { Text("AI Keys", color = TextPrimaryWhite) },
                                onClick = { showMenu = false; onOpenAiKeys() }
                            )
                            DropdownMenuItem(
                                text = { Text("My Tasks", color = TextPrimaryWhite) },
                                onClick = {
                                    showMenu = false
                                    viewModel.refreshTasksList()
                                    activeSection = ActiveDrawerSection.MY_TASKS
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Memory", color = TextPrimaryWhite) },
                                onClick = {
                                    showMenu = false
                                    viewModel.refreshMemories()
                                    activeSection = ActiveDrawerSection.MEMORY
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Chat History", color = TextPrimaryWhite) },
                                onClick = {
                                    showMenu = false
                                    activeSection = ActiveDrawerSection.CHAT_HISTORY
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Settings", color = TextPrimaryWhite) },
                                onClick = {
                                    showMenu = false
                                    activeSection = ActiveDrawerSection.SETTINGS
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Security", color = TextPrimaryWhite) },
                                onClick = {
                                    showMenu = false
                                    activeSection = ActiveDrawerSection.SECURITY
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("About", color = TextPrimaryWhite) },
                                onClick = {
                                    showMenu = false
                                    activeSection = ActiveDrawerSection.ABOUT
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightSurface)
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                if (pendingAttachments.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pendingAttachments.forEach { att ->
                            Surface(
                                color = ElevatedCardNavy,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = att.filename,
                                    color = SoftVioletAccent,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Plus (+) Attachment Button
                    IconButton(
                        onClick = { showPlusSheet = true },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(ElevatedCardNavy)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Attachment",
                            tint = SoftVioletAccent
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Clean Message Input
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text("Message Astra AI...", color = TextMutedSlate, fontSize = 14.sp)
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = IndigoPurpleAccent,
                            unfocusedBorderColor = ElevatedCardNavy,
                            focusedContainerColor = ElevatedCardNavy,
                            unfocusedContainerColor = ElevatedCardNavy,
                            focusedTextColor = TextPrimaryWhite,
                            unfocusedTextColor = TextPrimaryWhite
                        ),
                        maxLines = 4
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    // Voice Microphone Button
                    IconButton(
                        onClick = {
                            if (isListening) {
                                voiceManager.stopListening()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (isListening) IndigoPurpleAccent else ElevatedCardNavy)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice Input",
                            tint = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Send Button
                    IconButton(
                        onClick = {
                            val msg = inputText
                            inputText = ""
                            viewModel.sendUserMessage(msg) { reply, lang ->
                                voiceManager.speak(reply, lang)
                            }
                        },
                        enabled = !isSending && inputText.isNotBlank(),
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(IndigoPurpleAccent)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        // Clean Empty Chat Screen initially — zero robot graphics, zero welcome cards, zero dashboard
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatBubbleItem(
                    message = msg,
                    onInspectTask = { taskId ->
                        tasks.find { it.taskId == taskId }?.let { viewModel.openTaskDetails(it) }
                    }
                )
            }
        }
    }

    // Plus (+) Menu Modal Bottom Sheet
    if (showPlusSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPlusSheet = false },
            containerColor = MidnightSurface
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AttachmentOptionRow(Icons.Default.PictureAsPdf, "PDF / Document Upload") {
                    pdfPicker.launch(arrayOf("application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "text/plain"))
                }
                AttachmentOptionRow(Icons.Default.PhotoLibrary, "Photo Upload") {
                    photoPicker.launch("image/*")
                }
                AttachmentOptionRow(Icons.Default.CameraAlt, "Camera") {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
                AttachmentOptionRow(Icons.Default.AttachFile, "File Attachment") {
                    genericFilePicker.launch(arrayOf("*/*"))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Task Details & Conditional Cloud Browser View (Hidden normally, opens only when needed)
    selectedTask?.let { task ->
        TaskDetailsDialog(
            task = task,
            onDismiss = { viewModel.closeTaskDetails() },
            onSubmitOtp = { otp -> viewModel.submitTaskOtp(task.taskId, otp) },
            onApprove = { approved -> viewModel.submitTaskApproval(task.taskId, approved) },
            onCancel = { viewModel.cancelTask(task.taskId) }
        )
    }

    // Three-Dot Menu Section Screens
    if (activeSection != ActiveDrawerSection.NONE) {
        MenuSectionDialog(
            section = activeSection,
            tasks = tasks,
            memories = memories,
            voiceEnabled = voiceResponseEnabled,
            selectedLanguage = selectedLanguage,
            onDismiss = { activeSection = ActiveDrawerSection.NONE },
            onSelectTask = {
                activeSection = ActiveDrawerSection.NONE
                viewModel.openTaskDetails(it)
            },
            onDeleteMemory = { viewModel.deleteMemory(it) },
            onToggleVoice = { viewModel.toggleVoiceResponse(it) },
            onChangeLanguage = { viewModel.setLanguage(it) },
            onSavePhone = { viewModel.savePhoneWithConsent(it) },
            onDeleteAllData = { viewModel.deleteAllData() }
        )
    }
}

@Composable
private fun ChatBubbleItem(message: ChatMessage, onInspectTask: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (message.isUser) IndigoPurpleAccent else ElevatedCardNavy,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (message.attachmentNames.isNotEmpty()) {
                    Text(
                        text = "Attached: ${message.attachmentNames.joinToString()}",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = message.text,
                    color = TextPrimaryWhite,
                    fontSize = 15.sp
                )
                if (message.linkedTaskId != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = { onInspectTask(message.linkedTaskId) },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Open Task Details", color = SoftVioletAccent, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = SoftVioletAccent)
        Spacer(modifier = Modifier.width(14.dp))
        Text(label, color = TextPrimaryWhite, fontSize = 16.sp)
    }
}

@Composable
private fun TaskDetailsDialog(
    task: TaskItem,
    onDismiss: () -> Unit,
    onSubmitOtp: (String) -> Unit,
    onApprove: (Boolean) -> Unit,
    onCancel: () -> Unit
) {
    var otpInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        title = {
            Text("Task Details • ${task.state.name}", color = TextPrimaryWhite, fontSize = 17.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(task.goal, color = TextPrimaryWhite, fontWeight = FontWeight.Medium)
                Text(task.statusMessage, color = TextMutedSlate, fontSize = 13.sp)

                // Live Cloud Browser Screenshot shown ONLY inside Task Details when relevant
                task.latestScreenshotBase64?.let { b64 ->
                    val bitmap = remember(b64) {
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                    bitmap?.let {
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = "Cloud browser screenshot",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }

                task.pendingPromptReason?.let { reason ->
                    Text(reason, color = SoftVioletAccent, fontSize = 13.sp)
                }

                if (task.state == TaskState.WAITING_FOR_OTP) {
                    OutlinedTextField(
                        value = otpInput,
                        onValueChange = { v -> otpInput = v.filter { c -> c.isDigit() }.take(8) },
                        label = { Text("OTP") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSubmitOtp(otpInput)
                            otpInput = ""
                        },
                        enabled = otpInput.length >= 4,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Submit OTP") }
                }

                if (task.state == TaskState.WAITING_FOR_APPROVAL) {
                    task.approvalSummary?.forEach { (k, v) ->
                        Text("$k: $v", color = TextMutedSlate, fontSize = 13.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onApprove(true) }) { Text("Approve") }
                        OutlinedButton(onClick = { onApprove(false) }) { Text("Reject") }
                    }
                }

                task.resultSummary?.let { Text(it, color = TextPrimaryWhite, fontSize = 14.sp) }
                task.errorMessage?.let { Text(it, color = Color(0xFFF87171), fontSize = 13.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = SoftVioletAccent) }
        },
        dismissButton = {
            val active = task.state != TaskState.COMPLETED &&
                task.state != TaskState.FAILED &&
                task.state != TaskState.CANCELLED
            if (active) {
                TextButton(onClick = onCancel) { Text("Cancel Task", color = Color(0xFFF87171)) }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MenuSectionDialog(
    section: ActiveDrawerSection,
    tasks: List<TaskItem>,
    memories: List<com.astra.ai.model.MemoryItem>,
    voiceEnabled: Boolean,
    selectedLanguage: String,
    onDismiss: () -> Unit,
    onSelectTask: (TaskItem) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onToggleVoice: (Boolean) -> Unit,
    onChangeLanguage: (String) -> Unit,
    onSavePhone: (String) -> Unit,
    onDeleteAllData: () -> Unit
) {
    val title = when (section) {
        ActiveDrawerSection.MY_TASKS -> "My Tasks"
        ActiveDrawerSection.MEMORY -> "Memory"
        ActiveDrawerSection.CHAT_HISTORY -> "Chat History"
        ActiveDrawerSection.SETTINGS -> "Settings"
        ActiveDrawerSection.SECURITY -> "Privacy & Security"
        ActiveDrawerSection.ABOUT -> "About Astra AI"
        ActiveDrawerSection.NONE -> ""
    }
    var phoneInput by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        title = { Text(title, color = TextPrimaryWhite, fontSize = 18.sp) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (section) {
                    ActiveDrawerSection.MY_TASKS -> {
                        if (tasks.isEmpty()) {
                            Text("Abhi koi task nahi hai.", color = TextMutedSlate)
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(tasks) { task ->
                                    Surface(
                                        color = ElevatedCardNavy,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectTask(task) }
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(task.goal, color = TextPrimaryWhite, fontSize = 14.sp, maxLines = 2)
                                            Text(task.state.name, color = SoftVioletAccent, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ActiveDrawerSection.MEMORY -> {
                        if (memories.isEmpty()) {
                            Text("Astra ne abhi kuch yaad nahi rakha hai.", color = TextMutedSlate)
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(memories) { m ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(m.fact, color = TextPrimaryWhite, fontSize = 14.sp)
                                            Text(m.category, color = TextMutedSlate, fontSize = 11.sp)
                                        }
                                        IconButton(onClick = { onDeleteMemory(m.memoryId) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = TextMutedSlate)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ActiveDrawerSection.CHAT_HISTORY -> {
                        Text("Aapki chat isi screen par dikhti hai. Purane tasks My Tasks mein milenge.", color = TextMutedSlate)
                    }
                    ActiveDrawerSection.SETTINGS -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Voice reply", color = TextPrimaryWhite, modifier = Modifier.weight(1f))
                            Switch(checked = voiceEnabled, onCheckedChange = onToggleVoice)
                        }
                        Text("Language", color = TextPrimaryWhite)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("auto" to "Auto", "hi" to "Hindi", "en" to "English").forEach { (code, label) ->
                                FilterChip(
                                    selected = selectedLanguage == code,
                                    onClick = { onChangeLanguage(code) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    ActiveDrawerSection.SECURITY -> {
                        Text("Phone number (consent ke saath save hoga)", color = TextPrimaryWhite, fontSize = 14.sp)
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { v -> phoneInput = v.filter { c -> c.isDigit() || c == '+' }.take(15) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onSavePhone(phoneInput) },
                            enabled = phoneInput.length >= 10
                        ) { Text("Save phone") }
                        Spacer(modifier = Modifier.height(6.dp))
                        if (!confirmDelete) {
                            OutlinedButton(onClick = { confirmDelete = true }) {
                                Text("Delete all my data", color = Color(0xFFF87171))
                            }
                        } else {
                            Text("Pakka? Saare tasks, memory aur chat delete ho jayenge.", color = Color(0xFFF87171), fontSize = 13.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    onDeleteAllData()
                                    confirmDelete = false
                                    onDismiss()
                                }) { Text("Haan, delete") }
                                TextButton(onClick = { confirmDelete = false }) { Text("Nahi") }
                            }
                        }
                    }
                    ActiveDrawerSection.ABOUT -> {
                        Text("Astra AI: aapka Hindi/English AI agent jo web par aapke kaam karta hai.", color = TextPrimaryWhite)
                        Text("OTP aur payment hamesha aapki approval se.", color = TextMutedSlate, fontSize = 13.sp)
                    }
                    ActiveDrawerSection.NONE -> {}
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = SoftVioletAccent) }
        }
    )
}
