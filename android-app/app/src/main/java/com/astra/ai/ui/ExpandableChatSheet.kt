package com.astra.ai.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

enum class ChatSheetState { COLLAPSED, HALF, FULL }

data class UiChatMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@Composable
fun ExpandableChatSheet(
    messages: List<UiChatMessage>,
    inputText: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onMicClick: () -> Unit,
    onAttachClick: () -> Unit,
    onStopGenerating: () -> Unit,
    onCopyMessage: (String) -> Unit,
    onSpeakMessage: (String) -> Unit,
    onShareMessage: (String) -> Unit,
    onSaveMemory: (String) -> Unit,
    onRegenerate: () -> Unit,
    isGenerating: Boolean = false,
    isListening: Boolean = false,
    quickChips: List<String> = listOf("Summarize", "Translate Hindi", "Fix Code", "app banao"),
    onQuickChipClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    var sheetState by remember { mutableStateOf(ChatSheetState.HALF) }
    var dragDelta by remember { mutableStateOf(0f) }

    val targetHeight = when (sheetState) {
        ChatSheetState.COLLAPSED -> 124.dp
        ChatSheetState.HALF -> screenHeight * 0.56f
        ChatSheetState.FULL -> screenHeight * 0.92f
    }
    val sheetHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chatSheetHeight"
    )

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val showScrollDown by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            messages.isNotEmpty() && lastVisible < messages.lastIndex - 1
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && !showScrollDown) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight)
                .imePadding(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 10.dp,
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Drag Handle Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    sheetState = when {
                                        dragDelta < -70f -> when (sheetState) {
                                            ChatSheetState.COLLAPSED -> ChatSheetState.HALF
                                            else -> ChatSheetState.FULL
                                        }
                                        dragDelta > 70f -> when (sheetState) {
                                            ChatSheetState.FULL -> ChatSheetState.HALF
                                            else -> ChatSheetState.COLLAPSED
                                        }
                                        else -> sheetState
                                    }
                                    dragDelta = 0f
                                },
                                onVerticalDrag = { _, amount -> dragDelta += amount }
                            )
                        }
                        .clickable {
                            sheetState = when (sheetState) {
                                ChatSheetState.COLLAPSED -> ChatSheetState.HALF
                                ChatSheetState.HALF -> ChatSheetState.FULL
                                ChatSheetState.FULL -> ChatSheetState.COLLAPSED
                            }
                        }
                        .padding(vertical = 10.dp, horizontal = 18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(44.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                    )
                    Icon(
                        imageVector = if (sheetState == ChatSheetState.FULL)
                            Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Expand or collapse",
                        modifier = Modifier.align(Alignment.CenterEnd).size(22.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                if (sheetState != ChatSheetState.COLLAPSED) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(messages, key = { _, m -> m.id }) { index, msg ->
                                SmartMessageBubble(
                                    message = msg,
                                    isLastAiMessage = !msg.isUser && index == messages.lastIndex,
                                    onCopy = onCopyMessage,
                                    onSpeak = onSpeakMessage,
                                    onShare = onShareMessage,
                                    onSaveMemory = onSaveMemory,
                                    onRegenerate = onRegenerate
                                )
                            }
                        }

                        // Plain conditional instead of AnimatedVisibility: avoids the ColumnScope
                        // implicit-receiver (DslMarker) compile error inside this Box.
                        if (showScrollDown) {
                            SmallFloatingActionButton(
                                onClick = { scope.launch { listState.animateScrollToItem(messages.lastIndex) } },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Scroll down")
                            }
                        }
                    }

                    QuickActionsBar(chips = quickChips, onChipClick = onQuickChipClick)
                }

                // Clean Pill Input Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    IconButton(onClick = onAttachClick) {
                        Icon(Icons.Rounded.AttachFile, "Attach", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        placeholder = { Text("Ask Astra… (/help, app banao)") },
                        modifier = Modifier.weight(1f),
                        maxLines = 6,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )
                    IconButton(onClick = onMicClick) {
                        Icon(
                            if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                            "Voice",
                            tint = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isGenerating) {
                        IconButton(onClick = onStopGenerating) {
                            Icon(Icons.Rounded.StopCircle, "Stop", tint = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        IconButton(onClick = {
                            if (inputText.isNotBlank()) {
                                if (sheetState == ChatSheetState.COLLAPSED) sheetState = ChatSheetState.HALF
                                onSend()
                            }
                        }) {
                            Icon(
                                Icons.Rounded.Send,
                                "Send",
                                tint = if (inputText.isNotBlank()) MaterialTheme.colorScheme.primary
                                       else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                        }
                    }
                }
            }
        }
    }
}
