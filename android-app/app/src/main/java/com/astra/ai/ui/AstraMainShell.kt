package com.astra.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astra.ai.ui.theme.AstraCyan
import com.astra.ai.ui.theme.AstraViolet

data class DashboardTool(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val command: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AstraMainShell(
    messages: List<UiChatMessage>,
    inputText: String,
    isGenerating: Boolean,
    isListening: Boolean,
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
    onOpenAppBuilder: () -> Unit,
    onOpenBrowser: (String) -> Unit,
    onQuickCommand: (String) -> Unit,
    onBackToChat: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onClearChat: () -> Unit = {}
) {
    val tools = remember {
        listOf(
            DashboardTool("App Builder", "AI se APK banao", Icons.Rounded.AutoAwesome, "BUILD_APP"),
            DashboardTool("Mini Browser", "Floating WebView", Icons.Rounded.Language, "OPEN_BROWSER"),
            DashboardTool("EMI / GST", "Offline calculators", Icons.Rounded.Calculate, "emi 500000 10.5 5"),
            DashboardTool("Tracker", "Expense & Attendance", Icons.Rounded.Analytics, "tracker report"),
            DashboardTool("Password Gen", "Strong offline key", Icons.Rounded.Password, "/pass 16"),
            DashboardTool("Photo Resizer", "20–50 KB compress", Icons.Rounded.Image, "resize photo"),
            DashboardTool("AI Keys", "Free Gemini/Groq keys", Icons.Rounded.Key, "OPEN_SETTINGS"),
            DashboardTool("Help", "Offline commands", Icons.Rounded.Info, "/help")
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize().padding(bottom = 128.dp)) {
            // Clean Header with gradient Astra badge
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(AstraCyan, AstraViolet))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.background, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text("AstraAI", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("All-in-One Assistant", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row {
                    IconButton(onClick = onClearChat) {
                        Icon(Icons.Rounded.DeleteSweep, "Clear tools chat", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Key, "AI Keys", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onBackToChat) {
                        Icon(Icons.Rounded.Close, "Back to Astra chat", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Clean 2-column Quick Tools Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(tools) { tool ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                when (tool.command) {
                                    "BUILD_APP" -> onOpenAppBuilder()
                                    "OPEN_BROWSER" -> onOpenBrowser("https://www.google.com")
                                    "OPEN_SETTINGS" -> onOpenSettings()
                                    else -> onQuickCommand(tool.command)
                                }
                            }
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(tool.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            Text(tool.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(tool.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Expandable Up-Down Chat Sheet sitting cleanly on top
        ExpandableChatSheet(
            messages = messages,
            inputText = inputText,
            onInputChange = onInputChange,
            onSend = onSend,
            onMicClick = onMicClick,
            onAttachClick = onAttachClick,
            onStopGenerating = onStopGenerating,
            onCopyMessage = onCopyMessage,
            onSpeakMessage = onSpeakMessage,
            onShareMessage = onShareMessage,
            onSaveMemory = onSaveMemory,
            onRegenerate = onRegenerate,
            isGenerating = isGenerating,
            isListening = isListening,
            onQuickChipClick = { chip ->
                if (chip == "app banao") onOpenAppBuilder() else onQuickCommand(chip)
            }
        )
    }
}
