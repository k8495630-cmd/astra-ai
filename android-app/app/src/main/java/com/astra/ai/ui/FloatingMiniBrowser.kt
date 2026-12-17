package com.astra.ai.ui

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FloatingMiniBrowser(
    initialUrl: String,
    isVisible: Boolean,
    onToggleVisibility: () -> Unit,
    onClose: () -> Unit
) {
    var offsetX by remember { mutableStateOf(20f) }
    var offsetY by remember { mutableStateOf(160f) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var urlInput by remember { mutableStateOf(initialUrl) }
    var progress by remember { mutableStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    if (!isVisible) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.TopEnd) {
            AssistChip(
                onClick = onToggleVisibility,
                label = { Text("Browser (${progress}%)") },
                leadingIcon = { Icon(Icons.Rounded.Language, null) }
            )
        }
        return
    }

    Surface(
        modifier = Modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .width(340.dp)
            .height(440.dp)
            .shadow(16.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX += dragAmount.x
                            offsetY += dragAmount.y
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { webViewRef?.goBack() }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.ArrowBack, "Back", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { webViewRef?.reload() }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Refresh, "Reload", modifier = Modifier.size(18.dp))
                }
                Text(
                    text = currentUrl.removePrefix("https://").take(26),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                )
                IconButton(onClick = onToggleVisibility, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.VisibilityOff, "Hide", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, "Close", modifier = Modifier.size(18.dp))
                }
            }

            if (progress in 1..99) {
                LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodySmall
                )
                IconButton(onClick = {
                    val target = if (urlInput.startsWith("http")) urlInput else "https://$urlInput"
                    webViewRef?.loadUrl(target)
                }) {
                    Icon(Icons.Rounded.ArrowForward, "Go")
                }
            }

            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                url?.let { currentUrl = it; urlInput = it }
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        loadUrl(initialUrl)
                        webViewRef = this
                    }
                }
            )
        }
    }
}
