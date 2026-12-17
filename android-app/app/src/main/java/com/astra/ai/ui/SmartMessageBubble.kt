package com.astra.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SmartMessageBubble(
    message: UiChatMessage,
    isLastAiMessage: Boolean,
    onCopy: (String) -> Unit,
    onSpeak: (String) -> Unit,
    onShare: (String) -> Unit,
    onSaveMemory: (String) -> Unit,
    onRegenerate: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (message.isUser) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (message.isUser) 20.dp else 6.dp,
                bottomEnd = if (message.isUser) 6.dp else 20.dp
            ),
            tonalElevation = if (message.isUser) 2.dp else 0.dp,
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                val parts = message.text.split("```")
                parts.forEachIndexed { idx, part ->
                    if (idx % 2 == 1) {
                        val code = part.substringAfter('\n', part).trim()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("CODE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                TextButton(
                                    onClick = { onCopy(code) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy", fontSize = 11.sp)
                                }
                            }
                            Text(
                                text = code,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            )
                        }
                    } else if (part.isNotBlank()) {
                        Text(text = part.trim(), style = MaterialTheme.typography.bodyMedium, lineHeight = 21.sp)
                    }
                }
            }
        }

        if (!message.isUser) {
            Row(modifier = Modifier.padding(top = 2.dp, start = 4.dp)) {
                IconButton(onClick = { onCopy(message.text) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.ContentCopy, "Copy", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onSpeak(message.text) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.VolumeUp, "Speak", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onShare(message.text) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Share, "Share", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onSaveMemory(message.text) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.BookmarkAdd, "Save Memory", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (isLastAiMessage) {
                    IconButton(onClick = onRegenerate, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Refresh, "Regenerate", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
