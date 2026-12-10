package com.cortex.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// Цветовая палитра, перенесённая из :root в index (6).html
private val CortexBg = Color(0xFF0F0E0D)
private val CortexBgElev = Color(0xFF171513)
private val CortexBgHover = Color(0xFF1E1B18)
private val CortexBgActive = Color(0xFF27221E)
private val CortexBgUser = Color(0xFF201B17)
private val CortexLine = Color(0x14F0EBE1)
private val CortexLineStrong = Color(0x24F0EBE1)
private val CortexText = Color(0xFFF0EBE1)
private val CortexText2 = Color(0xFFBDB4A7)
private val CortexText3 = Color(0xFF7D756A)
private val CortexText4 = Color(0xFF524C44)
private val CortexAccent = Color(0xFFCF6143)
private val CortexAccentWarm = Color(0xFFE07658)
private val CortexAccentSoft = Color(0x24CF6143)
private val CortexOk = Color(0xFF5EB383)
private val CortexWarn = Color(0xFFD6A24A)
private val CortexDanger = Color(0xFFE05E5E)

private val CortexDarkColors = darkColorScheme(
    primary = CortexAccent,
    onPrimary = Color.White,
    primaryContainer = CortexAccentSoft,
    onPrimaryContainer = CortexAccentWarm,
    background = CortexBg,
    onBackground = CortexText,
    surface = CortexBgElev,
    onSurface = CortexText,
    surfaceVariant = CortexBgHover,
    onSurfaceVariant = CortexText2,
    outline = CortexLineStrong,
    error = CortexDanger
)
// Модели данных и локальное хранилище сессий
private enum class DrawerTab(val title: String) {
    HISTORY("История"),
    SEARCH("Поиск"),
    FOLDERS("Папки")
}

private enum class ComposerMode(val label: String) {
    FAST("Fast"),
    PRO("Pro"),
    THINKING("Thinking")
}

private enum class MessageRole {
    USER,
    ASSISTANT
}

private data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: MessageRole,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val thinkingText: String? = null,
    val thinkingDurationSec: Int? = null,
    val liked: Boolean? = null,
    val isError: Boolean = false
)

private data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val folder: String = "Общее",
    val updatedAt: Long = System.currentTimeMillis(),
    val messages: List<ChatMessage> = emptyList()
)

private data class CortexSettings(
    val mode: ComposerMode = ComposerMode.PRO,
    val streaming: Boolean = true,
    val showThinking: Boolean = true,
    val compactDensity: Boolean = false,
    val apiEndpoint: String = "https://api.cortex.local/v1/chat/completions",
    val apiKey: String = ""
)
// Локальное хранилище настроек и чатов в JSON-файлах внутри filesDir
private class CortexStorage(context: Context) {
    private val settingsFile = File(context.filesDir, "cortex_settings.json")
    private val sessionsFile = File(context.filesDir, "cortex_sessions.json")

    fun loadSettings(): CortexSettings {
        if (!settingsFile.exists()) return CortexSettings()
        return runCatching {
            val obj = JSONObject(settingsFile.readText())
            val modeName = obj.optString("mode", ComposerMode.PRO.name)
            val mode = ComposerMode.entries.firstOrNull { it.name == modeName } ?: ComposerMode.PRO
            CortexSettings(
                mode = mode,
                streaming = obj.optBoolean("streaming", true),
                showThinking = obj.optBoolean("showThinking", true),
                compactDensity = obj.optBoolean("compactDensity", false),
                apiEndpoint = obj.optString("apiEndpoint", "https://api.cortex.local/v1/chat/completions"),
                apiKey = obj.optString("apiKey", "")
            )
        }.getOrElse { CortexSettings() }
    }

    fun saveSettings(settings: CortexSettings) {
        runCatching {
            val obj = JSONObject().apply {
                put("mode", settings.mode.name)
                put("streaming", settings.streaming)
                put("showThinking", settings.showThinking)
                put("compactDensity", settings.compactDensity)
                put("apiEndpoint", settings.apiEndpoint)
                put("apiKey", settings.apiKey)
            }
            settingsFile.writeText(obj.toString(2))
        }
    }

    fun loadSessions(): List<ChatSession> {
        if (!sessionsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(sessionsFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val sObj = arr.optJSONObject(i) ?: continue
                    val msgsArr = sObj.optJSONArray("messages") ?: JSONArray()
                    val messages = buildList {
                        for (j in 0 until msgsArr.length()) {
                            val mObj = msgsArr.optJSONObject(j) ?: continue
                            val roleStr = mObj.optString("role", MessageRole.ASSISTANT.name)
                            val role = if (roleStr == MessageRole.USER.name) MessageRole.USER else MessageRole.ASSISTANT
                            val likedVal = when (mObj.optString("liked", "null")) {
                                "true" -> true
                                "false" -> false
                                else -> null
                            }
                            val duration = if (mObj.has("thinkingDurationSec") && !mObj.isNull("thinkingDurationSec")) {
                                mObj.optInt("thinkingDurationSec")
                            } else null
                            add(
                                ChatMessage(
                                    id = mObj.optString("id", UUID.randomUUID().toString()),
                                    role = role,
                                    content = mObj.optString("content", ""),
                                    timestamp = mObj.optLong("timestamp", System.currentTimeMillis()),
                                    thinkingText = mObj.optString("thinkingText", "").ifBlank { null },
                                    thinkingDurationSec = duration,
                                    liked = likedVal,
                                    isError = mObj.optBoolean("isError", false)
                                )
                            )
                        }
                    }
                    add(
                        ChatSession(
                            id = sObj.optString("id", UUID.randomUUID().toString()),
                            title = sObj.optString("title", "Новый чат"),
                            folder = sObj.optString("folder", "Общее"),
                            updatedAt = sObj.optLong("updatedAt", System.currentTimeMillis()),
                            messages = messages
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    fun saveSessions(sessions: List<ChatSession>) {
        runCatching {
            val arr = JSONArray()
            for (session in sessions) {
                val sObj = JSONObject().apply {
                    put("id", session.id)
                    put("title", session.title)
                    put("folder", session.folder)
                    put("updatedAt", session.updatedAt)
                    val msgsArr = JSONArray()
                    for (msg in session.messages) {
                        val mObj = JSONObject().apply {
                            put("id", msg.id)
                            put("role", msg.role.name)
                            put("content", msg.content)
                            put("timestamp", msg.timestamp)
                            put("thinkingText", msg.thinkingText ?: "")
                            if (msg.thinkingDurationSec != null) {
                                put("thinkingDurationSec", msg.thinkingDurationSec)
                            } else {
                                put("thinkingDurationSec", JSONObject.NULL)
                            }
                            put("liked", msg.liked?.toString() ?: "null")
                            put("isError", msg.isError)
                        }
                        msgsArr.put(mObj)
                    }
                    put("messages", msgsArr)
                }
                arr.put(sObj)
            }
            sessionsFile.writeText(arr.toString(2))
        }
    }
}
// Анимированный эмблемный логотип Cortex и кастомные индикаторы
@Composable
private fun CortexEmblem(
    modifier: Modifier = Modifier,
    animated: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "cortex_emblem")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "emblem_spin"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emblem_pulse"
    )
    val angle = if (animated) spin else 0f
    val scale = if (animated) pulse else 1f

    Canvas(
        modifier = modifier
            .size(28.dp)
            .scale(scale)
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.42f

        rotate(degrees = angle, pivot = center) {
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        CortexAccent,
                        CortexAccentWarm,
                        CortexOk,
                        CortexAccent
                    ),
                    center = center
                ),
                radius = radius,
                center = center,
                style = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round)
            )
        }

        val innerPath = Path().apply {
            moveTo(center.x, center.y - radius * 0.52f)
            lineTo(center.x + radius * 0.46f, center.y + radius * 0.34f)
            lineTo(center.x, center.y + radius * 0.12f)
            lineTo(center.x - radius * 0.46f, center.y + radius * 0.34f)
            close()
        }
        drawPath(
            path = innerPath,
            color = CortexText
        )
    }
}

private fun formatMessageTime(millis: Long): String {
    return runCatching {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
    }.getOrElse { "" }
}

private fun formatSessionDate(millis: Long): String {
    return runCatching {
        SimpleDateFormat("dd MMM", Locale("ru")).format(Date(millis))
    }.getOrElse { "" }
}
// Компоненты сообщений, блок размышлений и панель ввода
@Composable
private fun ThinkingBlock(
    thinkingText: String,
    durationSec: Int?,
    isStreaming: Boolean,
    compact: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    val headerText = when {
        isStreaming -> "Размышляет..."
        durationSec != null && durationSec > 0 -> "Размышлял ${durationSec} сек"
        else -> "Ход мыслей"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (compact) 4.dp else 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CortexBgElev)
            .clickable { expanded = !expanded }
            .padding(horizontal = 10.dp, vertical = if (compact) 6.dp else 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Psychology,
                    contentDescription = null,
                    tint = if (isStreaming) CortexAccent else CortexText3,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = headerText,
                    style = TextStyle(
                        color = if (isStreaming) CortexAccentWarm else CortexText2,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = CortexText3,
                modifier = Modifier.size(16.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Text(
                text = thinkingText,
                style = TextStyle(
                    color = CortexText3,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    fontStyle = FontStyle.Italic
                ),
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    showThinking: Boolean,
    compact: Boolean,
    isLastAssistant: Boolean,
    isGenerating: Boolean,
    onCopy: (String) -> Unit,
    onLike: (String, Boolean) -> Unit,
    onRegenerate: () -> Unit
) {
    val isUser = message.role == MessageRole.USER

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 14.dp,
                vertical = if (compact) 4.dp else 6.dp
            ),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CortexBgUser,
                border = BorderStroke(1.dp, CortexLine),
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = if (compact) 8.dp else 10.dp)) {
                    Text(
                        text = message.content,
                        style = TextStyle(
                            color = CortexText,
                            fontSize = if (compact) 14.sp else 15.sp,
                            lineHeight = if (compact) 20.sp else 22.sp
                        )
                    )
                    Text(
                        text = formatMessageTime(message.timestamp),
                        style = TextStyle(color = CortexText4, fontSize = 10.sp),
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 4.dp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (message.isError) CortexDanger.copy(alpha = 0.08f) else Color.Transparent)
                    .padding(vertical = 2.dp)
            ) {
                if (showThinking && !message.thinkingText.isNullOrBlank()) {
                    ThinkingBlock(
                        thinkingText = message.thinkingText,
                        durationSec = message.thinkingDurationSec,
                        isStreaming = isGenerating && isLastAssistant && message.content.isEmpty(),
                        compact = compact
                    )
                }

                if (message.content.isNotEmpty()) {
                    Text(
                        text = message.content,
                        style = TextStyle(
                            color = if (message.isError) CortexDanger else CortexText,
                            fontSize = if (compact) 14.sp else 15.sp,
                            lineHeight = if (compact) 21.sp else 23.sp
                        ),
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                } else if (isGenerating && isLastAssistant && message.thinkingText.isNullOrBlank()) {
                    Text(
                        text = "...",
                        style = TextStyle(color = CortexText3, fontSize = 15.sp),
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }

                if (!isGenerating || !isLastAssistant) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onCopy(message.content) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Копировать",
                                    tint = CortexText3,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            IconButton(
                                onClick = { onLike(message.id, true) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ThumbUp,
                                    contentDescription = "Нравится",
                                    tint = if (message.liked == true) CortexOk else CortexText3,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            IconButton(
                                onClick = { onLike(message.id, false) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ThumbDown,
                                    contentDescription = "Не нравится",
                                    tint = if (message.liked == false) CortexDanger else CortexText3,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            if (isLastAssistant) {
                                IconButton(
                                    onClick = onRegenerate,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "Перегенерировать",
                                        tint = CortexText3,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = formatMessageTime(message.timestamp),
                            style = TextStyle(color = CortexText4, fontSize = 10.sp),
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
@Composable
private fun ComposerBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    selectedMode: ComposerMode,
    onModeChange: (ComposerMode) -> Unit,
    isGenerating: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onVoiceHint: () -> Unit,
    modifier: Modifier = Modifier
) {
    var modeExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(22.dp),
        color = CortexBgElev,
        border = BorderStroke(1.dp, CortexLineStrong)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(min = 24.dp, max = 140.dp)
            ) {
                if (inputText.isEmpty()) {
                    Text(
                        text = "Спросите Cortex...",
                        style = TextStyle(color = CortexText3, fontSize = 15.sp)
                    )
                }
                BasicTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    textStyle = TextStyle(
                        color = CortexText,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    ),
                    cursorBrush = SolidColor(CortexAccent),
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CortexBgHover,
                            border = BorderStroke(1.dp, CortexLine),
                            modifier = Modifier.clickable { modeExpanded = !modeExpanded }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = selectedMode.label,
                                    style = TextStyle(
                                        color = CortexText2,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (modeExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = CortexText3,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        if (modeExpanded) {
                            Row(
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ComposerMode.entries.forEach { mode ->
                                    val active = mode == selectedMode
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (active) CortexAccentSoft else CortexBgActive,
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) CortexAccent else CortexLine
                                        ),
                                        modifier = Modifier.clickable {
                                            onModeChange(mode)
                                            modeExpanded = false
                                        }
                                    ) {
                                        Text(
                                            text = mode.label,
                                            style = TextStyle(
                                                color = if (active) CortexAccentWarm else CortexText2,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onVoiceHint,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = "Голос",
                            tint = CortexText3,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    if (isGenerating) {
                        Surface(
                            shape = CircleShape,
                            color = CortexAccentSoft,
                            border = BorderStroke(1.dp, CortexAccent),
                            modifier = Modifier
                                .size(34.dp)
                                .clickable { onStop() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Stop,
                                    contentDescription = "Остановить",
                                    tint = CortexAccentWarm,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        val canSend = inputText.isNotBlank()
                        Surface(
                            shape = CircleShape,
                            color = if (canSend) CortexAccent else CortexBgHover,
                            modifier = Modifier
                                .size(34.dp)
                                .clickable(enabled = canSend) { onSend() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowUp,
                                    contentDescription = "Отправить",
                                    tint = if (canSend) Color.White else CortexText4,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerContent(
    sessions: List<ChatSession>,
    activeSessionId: String?,
    selectedTab: DrawerTab,
    onTabChange: (DrawerTab) -> Unit,
    onNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf<String?>(null) }

    val folders = remember(sessions) {
        (listOf("Общее") + sessions.map { it.folder }).distinct()
    }

    val filteredSessions = remember(sessions, selectedTab, searchQuery, selectedFolder) {
        sessions.filter { session ->
            val matchesTab = when (selectedTab) {
                DrawerTab.HISTORY -> true
                DrawerTab.SEARCH -> {
                    val q = searchQuery.trim().lowercase()
                    q.isEmpty() ||
                        session.title.lowercase().contains(q) ||
                        session.messages.any { it.content.lowercase().contains(q) }
                }
                DrawerTab.FOLDERS -> selectedFolder == null || session.folder == selectedFolder
            }
            matchesTab
        }.sortedByDescending { it.updatedAt }
    }

    Surface(
        modifier = Modifier
            .width(300.dp)
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding(),
        color = CortexBgElev,
        border = BorderStroke(1.dp, CortexLine)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CortexEmblem(animated = false, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Cortex",
                        style = TextStyle(
                            color = CortexText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
                Row {
                    IconButton(onClick = onNewChat, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Новый чат",
                            tint = CortexText2
                        )
                    }
                    IconButton(onClick = onCloseDrawer, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Закрыть",
                            tint = CortexText3
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DrawerTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) CortexBgActive else CortexBg,
                        border = BorderStroke(1.dp, if (selected) CortexLineStrong else CortexLine),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onTabChange(tab) }
                    ) {
                        Text(
                            text = tab.title,
                            style = TextStyle(
                                color = if (selected) CortexText else CortexText3,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 7.dp, horizontal = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (selectedTab == DrawerTab.SEARCH) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text("Поиск по чатам...", color = CortexText3, fontSize = 13.sp)
                    },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = CortexText3,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            if (selectedTab == DrawerTab.FOLDERS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val allSelected = selectedFolder == null
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (allSelected) CortexAccentSoft else CortexBg,
                        border = BorderStroke(1.dp, if (allSelected) CortexAccent else CortexLine),
                        modifier = Modifier.clickable { selectedFolder = null }
                    ) {
                        Text(
                            text = "Все",
                            style = TextStyle(
                                color = if (allSelected) CortexAccentWarm else CortexText2,
                                fontSize = 12.sp
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    folders.forEach { folder ->
                        val active = selectedFolder == folder
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) CortexAccentSoft else CortexBg,
                            border = BorderStroke(1.dp, if (active) CortexAccent else CortexLine),
                            modifier = Modifier.clickable { selectedFolder = folder }
                        ) {
                            Text(
                                text = folder,
                                style = TextStyle(
                                    color = if (active) CortexAccentWarm else CortexText2,
                                    fontSize = 12.sp
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(filteredSessions, key = { it.id }) { session ->
                    val isSelected = session.id == activeSessionId
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) CortexBgActive else Color.Transparent,
                        border = BorderStroke(1.dp, if (isSelected) CortexLine else Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectSession(session.id)
                                onCloseDrawer()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.title.ifBlank { "Новый чат" },
                                    style = TextStyle(
                                        color = if (isSelected) CortexText else CortexText2,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${session.folder} · ${formatSessionDate(session.updatedAt)}",
                                    style = TextStyle(color = CortexText4, fontSize = 11.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onDeleteSession(session.id) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Удалить чат",
                                    tint = CortexText3,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                color = CortexBg,
                border = BorderStroke(1.dp, CortexLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSettings() }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        tint = CortexText2,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Настройки",
                        style = TextStyle(color = CortexText, fontSize = 14.sp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsDialog(
    initialSettings: CortexSettings,
    onDismiss: () -> Unit,
    onSave: (CortexSettings) -> Unit,
    onExportJson: () -> Unit
) {
    var mode by remember { mutableStateOf(initialSettings.mode) }
    var streaming by remember { mutableStateOf(initialSettings.streaming) }
    var showThinking by remember { mutableStateOf(initialSettings.showThinking) }
    var compactDensity by remember { mutableStateOf(initialSettings.compactDensity) }
    var apiEndpoint by remember { mutableStateOf(initialSettings.apiEndpoint) }
    var apiKey by remember { mutableStateOf(initialSettings.apiKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CortexBgElev,
        titleContentColor = CortexText,
        textContentColor = CortexText2,
        title = {
            Text(
                text = "Настройки Cortex",
                style = TextStyle(color = CortexText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Режим по умолчанию:", style = TextStyle(color = CortexText2, fontSize = 13.sp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ComposerMode.entries.forEach { item ->
                        val active = item == mode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) CortexAccentSoft else CortexBg,
                            border = BorderStroke(1.dp, if (active) CortexAccent else CortexLine),
                            modifier = Modifier.clickable { mode = item }
                        ) {
                            Text(
                                text = item.label,
                                style = TextStyle(
                                    color = if (active) CortexAccentWarm else CortexText2,
                                    fontSize = 12.sp
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { streaming = !streaming },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Потоковый вывод", style = TextStyle(color = CortexText, fontSize = 14.sp))
                    Text(
                        text = if (streaming) "Вкл" else "Выкл",
                        style = TextStyle(color = if (streaming) CortexOk else CortexText3, fontSize = 13.sp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showThinking = !showThinking },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Показывать размышления", style = TextStyle(color = CortexText, fontSize = 14.sp))
                    Text(
                        text = if (showThinking) "Вкл" else "Выкл",
                        style = TextStyle(color = if (showThinking) CortexOk else CortexText3, fontSize = 13.sp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { compactDensity = !compactDensity },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Компактный режим", style = TextStyle(color = CortexText, fontSize = 14.sp))
                    Text(
                        text = if (compactDensity) "Вкл" else "Выкл",
                        style = TextStyle(color = if (compactDensity) CortexOk else CortexText3, fontSize = 13.sp)
                    )
                }

                OutlinedTextField(
                    value = apiEndpoint,
                    onValueChange = { apiEndpoint = it },
                    label = { Text("API Endpoint", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = onExportJson,
                    border = BorderStroke(1.dp, CortexLineStrong),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileDownload,
                        contentDescription = null,
                        tint = CortexText2,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Экспортировать чаты (JSON)", color = CortexText, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        CortexSettings(
                            mode = mode,
                            streaming = streaming,
                            showThinking = showThinking,
                            compactDensity = compactDensity,
                            apiEndpoint = apiEndpoint.trim(),
                            apiKey = apiKey.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CortexAccent, contentColor = Color.White)
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = CortexText3)
            }
        }
    )
}

private fun buildLocalAssistantReply(
    prompt: String,
    mode: ComposerMode
): Pair<String?, String> {
    val clean = prompt.trim()
    val thinking = when (mode) {
        ComposerMode.THINKING -> "Анализирую запрос «$clean» в режиме Thinking: выделяю ключевые тезисы, проверяю контекст нативного интерфейса Jetpack Compose и формирую структурированный ответ."
        ComposerMode.PRO -> "Обрабатываю запрос «$clean» в режиме Pro и подбираю точный ответ."
        ComposerMode.FAST -> null
    }
    val reply = when (mode) {
        ComposerMode.FAST -> "Быстрый ответ по запросу «$clean»: нативный интерфейс Cortex работает в Jetpack Compose с локальным сохранением сессий и настроек."
        ComposerMode.PRO -> "Принято: «$clean».\n\nНативный клиент Cortex готов к работе: история чатов, папки, поиск, экспорт JSON и режимы Fast / Pro / Thinking работают локально в приложении."
        ComposerMode.THINKING -> "Разбор запроса «$clean» завершён.\n\n1. Архитектура переведена на Jetpack Compose и Material 3.\n2. Состояние чатов и настроек хранится локально.\n3. Можно переключать режимы Fast, Pro и Thinking прямо в панели ввода."
    }
    return thinking to reply
}

@Composable
private fun CortexApp(
    storage: CortexStorage
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf(storage.loadSettings()) }
    val sessions = remember {
        mutableStateListOf<ChatSession>().apply {
            val loaded = storage.loadSessions()
            if (loaded.isNotEmpty()) {
                addAll(loaded)
            } else {
                add(
                    ChatSession(
                        title = "Новый чат",
                        folder = "Общее",
                        messages = emptyList()
                    )
                )
            }
        }
    }
    var activeSessionId by remember {
        mutableStateOf(sessions.firstOrNull()?.id)
    }

    var drawerOpen by remember { mutableStateOf(false) }
    var drawerTab by remember { mutableStateOf(DrawerTab.HISTORY) }
    var settingsOpen by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(settings.mode) }
    var isGenerating by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var generationJob by remember { mutableStateOf<Job?>(null) }

    val activeSessionIndex = sessions.indexOfFirst { it.id == activeSessionId }
    val currentSession = if (activeSessionIndex >= 0) sessions[activeSessionIndex] else sessions.firstOrNull()
    val messages = currentSession?.messages.orEmpty()

    val listState = rememberLazyListState()

    fun persistSessions() {
        storage.saveSessions(sessions.toList())
    }

    fun copyToClipboard(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Cortex", text))
        statusBanner = "Скопировано в буфер обмена"
    }

    fun exportSessionsJson() {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "cortex_chats_export.json")
            storage.saveSessions(sessions.toList())
            val sourceFile = File(context.filesDir, "cortex_sessions.json")
            if (sourceFile.exists()) {
                sourceFile.copyTo(outFile, overwrite = true)
            } else {
                outFile.writeText("[]")
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Экспорт чатов Cortex"))
        }.onFailure {
            statusBanner = "Не удалось подготовить экспорт JSON"
        }
    }

    fun startNewChat() {
        generationJob?.cancel()
        isGenerating = false
        val newSession = ChatSession(
            title = "Новый чат",
            folder = "Общее",
            messages = emptyList()
        )
        sessions.add(0, newSession)
        activeSessionId = newSession.id
        inputText = ""
        drawerOpen = false
        persistSessions()
    }

    fun sendPrompt(promptOverride: String? = null) {
        val prompt = (promptOverride ?: inputText).trim()
        if (prompt.isEmpty() || isGenerating) return

        val targetSessionId = currentSession?.id ?: run {
            val created = ChatSession(title = "Новый чат", folder = "Общее")
            sessions.add(0, created)
            activeSessionId = created.id
            created.id
        }

        val idx = sessions.indexOfFirst { it.id == targetSessionId }
        if (idx < 0) return

        if (promptOverride == null) {
            inputText = ""
        }

        val userMsg = ChatMessage(
            role = MessageRole.USER,
            content = prompt
        )
        val assistantMsgId = UUID.randomUUID().toString()
        val initialAssistantMsg = ChatMessage(
            id = assistantMsgId,
            role = MessageRole.ASSISTANT,
            content = "",
            thinkingText = if (settings.showThinking && selectedMode != ComposerMode.FAST) "Формирую ход мыслей..." else null,
            thinkingDurationSec = null
        )

        val updatedTitle = if (sessions[idx].messages.isEmpty()) {
            prompt.take(36)
        } else {
            sessions[idx].title
        }

        sessions[idx] = sessions[idx].copy(
            title = updatedTitle,
            updatedAt = System.currentTimeMillis(),
            messages = sessions[idx].messages + userMsg + initialAssistantMsg
        )
        persistSessions()

        isGenerating = true
        val startTime = System.currentTimeMillis()
        val (plannedThinking, plannedReply) = buildLocalAssistantReply(prompt, selectedMode)

        generationJob = scope.launch {
            try {
                if (plannedThinking != null && settings.showThinking) {
                    delay(450)
                    val curIdx = sessions.indexOfFirst { it.id == targetSessionId }
                    if (curIdx >= 0) {
                        val elapsed = ((System.currentTimeMillis() - startTime) / 1000L).toInt().coerceAtLeast(1)
                        val updatedMsgs = sessions[curIdx].messages.map {
                            if (it.id == assistantMsgId) {
                                it.copy(
                                    thinkingText = plannedThinking,
                                    thinkingDurationSec = elapsed
                                )
                            } else it
                        }
                        sessions[curIdx] = sessions[curIdx].copy(messages = updatedMsgs)
                    }
                }

                if (settings.streaming) {
                    val chunkSize = 18
                    var pos = 0
                    while (pos < plannedReply.length) {
                        pos = (pos + chunkSize).coerceAtMost(plannedReply.length)
                        val partial = plannedReply.substring(0, pos)
                        val curIdx = sessions.indexOfFirst { it.id == targetSessionId }
                        if (curIdx >= 0) {
                            val elapsed = ((System.currentTimeMillis() - startTime) / 1000L).toInt().coerceAtLeast(1)
                            val updatedMsgs = sessions[curIdx].messages.map {
                                if (it.id == assistantMsgId) {
                                    it.copy(
                                        content = partial,
                                        thinkingDurationSec = it.thinkingDurationSec ?: elapsed
                                    )
                                } else it
                            }
                            sessions[curIdx] = sessions[curIdx].copy(
                                updatedAt = System.currentTimeMillis(),
                                messages = updatedMsgs
                            )
                        }
                        delay(35)
                    }
                } else {
                    delay(250)
                    val curIdx = sessions.indexOfFirst { it.id == targetSessionId }
                    if (curIdx >= 0) {
                        val elapsed = ((System.currentTimeMillis() - startTime) / 1000L).toInt().coerceAtLeast(1)
                        val updatedMsgs = sessions[curIdx].messages.map {
                            if (it.id == assistantMsgId) {
                                it.copy(
                                    content = plannedReply,
                                    thinkingDurationSec = it.thinkingDurationSec ?: elapsed
                                )
                            } else it
                        }
                        sessions[curIdx] = sessions[curIdx].copy(
                            updatedAt = System.currentTimeMillis(),
                            messages = updatedMsgs
                        )
                    }
                }
            } finally {
                isGenerating = false
                persistSessions()
            }
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        isGenerating = false
        persistSessions()
    }

    fun regenerateLastAssistant() {
        if (isGenerating) return
        val session = currentSession ?: return
        val lastUser = session.messages.lastOrNull { it.role == MessageRole.USER } ?: return
        val idx = sessions.indexOfFirst { it.id == session.id }
        if (idx < 0) return

        val trimmed = sessions[idx].messages.dropLastWhile { it.role == MessageRole.ASSISTANT }
        sessions[idx] = sessions[idx].copy(messages = trimmed)
        persistSessions()
        sendPrompt(lastUser.content)
    }

    fun toggleLike(messageId: String, value: Boolean) {
        val session = currentSession ?: return
        val idx = sessions.indexOfFirst { it.id == session.id }
        if (idx < 0) return
        val updated = sessions[idx].messages.map { msg ->
            if (msg.id == messageId) {
                msg.copy(liked = if (msg.liked == value) null else value)
            } else msg
        }
        sessions[idx] = sessions[idx].copy(messages = updated)
        persistSessions()
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(2200)
            statusBanner = null
        }
    }

    MaterialTheme(colorScheme = CortexDarkColors) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CortexBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                Surface(
                    color = CortexBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { drawerOpen = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.Menu,
                                    contentDescription = "Меню",
                                    tint = CortexText2
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = currentSession?.title?.ifBlank { "Cortex" } ?: "Cortex",
                                style = TextStyle(
                                    color = CortexText,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 220.dp)
                            )
                        }

                        IconButton(onClick = { startNewChat() }) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Новый чат",
                                tint = CortexText2
                            )
                        }
                    }
                }

                if (statusBanner != null) {
                    Surface(
                        color = CortexBgActive,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CortexLineStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = statusBanner.orEmpty(),
                            style = TextStyle(color = CortexText2, fontSize = 12.sp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CortexEmblem(animated = true, modifier = Modifier.size(44.dp))
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Чем я могу помочь?",
                                style = TextStyle(
                                    color = CortexText,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Режим ${selectedMode.label} · Локальное хранилище активно",
                                style = TextStyle(color = CortexText3, fontSize = 13.sp)
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isLastAssistant = msg.role == MessageRole.ASSISTANT &&
                                    messages.lastOrNull { it.role == MessageRole.ASSISTANT }?.id == msg.id
                                MessageBubble(
                                    message = msg,
                                    showThinking = settings.showThinking,
                                    compact = settings.compactDensity,
                                    isLastAssistant = isLastAssistant,
                                    isGenerating = isGenerating,
                                    onCopy = { copyToClipboard(it) },
                                    onLike = { id, liked -> toggleLike(id, liked) },
                                    onRegenerate = { regenerateLastAssistant() }
                                )
                            }
                        }
                    }
                }

                ComposerBar(
                    inputText = inputText,
                    onInputChange = { inputText = it },
                    selectedMode = selectedMode,
                    onModeChange = { selectedMode = it },
                    isGenerating = isGenerating,
                    onSend = { sendPrompt() },
                    onStop = { stopGeneration() },
                    onVoiceHint = { statusBanner = "Голосовой ввод появится в следующем обновлении" }
                )
            }

            AnimatedVisibility(
                visible = drawerOpen,
                enter = fadeIn(animationSpec = tween(180)),
                exit = fadeOut(animationSpec = tween(180))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .pointerInput(Unit) {
                            detectTapGestures { drawerOpen = false }
                        }
                )
            }

            AnimatedVisibility(
                visible = drawerOpen,
                enter = slideInHorizontally(animationSpec = tween(220)) { -it },
                exit = slideOutHorizontally(animationSpec = tween(200)) { -it }
            ) {
                DrawerContent(
                    sessions = sessions,
                    activeSessionId = currentSession?.id,
                    selectedTab = drawerTab,
                    onTabChange = { drawerTab = it },
                    onNewChat = { startNewChat() },
                    onSelectSession = { id ->
                        activeSessionId = id
                    },
                    onDeleteSession = { id ->
                        val removedIdx = sessions.indexOfFirst { it.id == id }
                        if (removedIdx >= 0) {
                            sessions.removeAt(removedIdx)
                            if (sessions.isEmpty()) {
                                val fallback = ChatSession(title = "Новый чат", folder = "Общее")
                                sessions.add(fallback)
                                activeSessionId = fallback.id
                            } else if (activeSessionId == id) {
                                activeSessionId = sessions.first().id
                            }
                            persistSessions()
                        }
                    },
                    onOpenSettings = {
                        drawerOpen = false
                        settingsOpen = true
                    },
                    onCloseDrawer = { drawerOpen = false }
                )
            }

            if (settingsOpen) {
                SettingsDialog(
                    initialSettings = settings,
                    onDismiss = { settingsOpen = false },
                    onSave = { updated ->
                        settings = updated
                        selectedMode = updated.mode
                        storage.saveSettings(updated)
                        settingsOpen = false
                        statusBanner = "Настройки сохранены"
                    },
                    onExportJson = {
                        exportSessionsJson()
                    }
                )
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val storage = CortexStorage(applicationContext)
        setContent {
            CortexApp(storage = storage)
        }
    }
}
