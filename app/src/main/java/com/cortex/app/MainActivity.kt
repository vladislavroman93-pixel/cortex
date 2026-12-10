package com.cortex.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val CortexBg = Color(0xFF0F0E0D)
private val CortexElev = Color(0xFF171513)
private val CortexHover = Color(0xFF1E1B18)
private val CortexActive = Color(0xFF27221E)
private val CortexUserBubble = Color(0xFF201B17)
private val CortexLine = Color(0x14F0EBE1)
private val CortexText = Color(0xFFF0EBE1)
private val CortexText2 = Color(0xFFBDB4A7)
private val CortexText3 = Color(0xFF7D756A)
private val CortexAccent = Color(0xFFCF6143)
private val CortexAccentWarm = Color(0xFFE07658)
private val CortexAccentSoft = Color(0x24CF6143)

private data class ChatTurn(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val reasoning: String? = null
)

private data class ChatThread(
    val id: String,
    val title: String,
    val messages: List<ChatTurn> = emptyList(),
    val systemPrompt: String = ""
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = CortexAccent,
                    onPrimary = Color.White,
                    background = CortexBg,
                    onBackground = CortexText,
                    surface = CortexElev,
                    onSurface = CortexText,
                    surfaceVariant = CortexHover,
                    onSurfaceVariant = CortexText2,
                    outline = CortexLine
                )
            ) {
                CortexNativeApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CortexNativeApp() {
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var chats by remember {
        mutableStateOf(
            listOf(
                ChatThread(
                    id = "chat-1",
                    title = "Новый чат",
                    messages = emptyList()
                )
            )
        )
    }
    var activeChatId by remember { mutableStateOf("chat-1") }
    var searchQuery by remember { mutableStateOf("") }
    var inputText by remember { mutableStateOf("") }
    var reasoningEnabled by remember { mutableStateOf(false) }
    var searchEnabled by remember { mutableStateOf(false) }
    var isGenerating by remember { mutableStateOf(false) }
    var showSysDialog by remember { mutableStateOf(false) }
    var sysDraft by remember { mutableStateOf("") }

    val activeChat = chats.firstOrNull { it.id == activeChatId } ?: chats.first()

    fun updateActiveChat(transform: (ChatThread) -> ChatThread) {
        chats = chats.map { if (it.id == activeChat.id) transform(it) else it }
    }

    fun startNewChat() {
        val nextId = "chat-${System.currentTimeMillis()}"
        val newThread = ChatThread(id = nextId, title = "Новый чат")
        chats = listOf(newThread) + chats
        activeChatId = nextId
        scope.launch { drawerState.close() }
    }

    fun sendPrompt(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || isGenerating) return

        val userTurn = ChatTurn(
            id = System.nanoTime(),
            isUser = true,
            text = text
        )
        val newTitle = if (activeChat.title == "Новый чат") {
            text.take(32).let { if (text.length > 32) "$it…" else it }
        } else {
            activeChat.title
        }

        updateActiveChat {
            it.copy(
                title = newTitle,
                messages = it.messages + userTurn
            )
        }
        inputText = ""
        isGenerating = true

        val sysNote = if (activeChat.systemPrompt.isNotBlank()) {
            "\nИнструкция: ${activeChat.systemPrompt.trim()}"
        } else {
            ""
        }
        val modes = buildList {
            if (reasoningEnabled) add("Рассуждение")
            if (searchEnabled) add("Поиск")
        }.joinToString(" + ").ifEmpty { "Стандарт" }

        scope.launch {
            delay(450)
            val reply = ChatTurn(
                id = System.nanoTime(),
                isUser = false,
                text = "Нативный экран Cortex принял запрос: «$text».\nРежим: $modes.$sysNote",
                reasoning = if (reasoningEnabled) {
                    "Разбираю запрос «$text» в нативном Kotlin/Compose UI."
                } else {
                    null
                }
            )
            updateActiveChat { it.copy(messages = it.messages + reply) }
            isGenerating = false
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = CortexElev,
                drawerContentColor = CortexText,
                modifier = Modifier.width(280.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(CortexAccent)
                            )
                            Text("cortex", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = { scope.launch { drawerState.close() } }) {
                            Text("✕", color = CortexText3)
                        }
                    }

                    OutlinedButton(
                        onClick = { startNewChat() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("＋  Новый чат", color = CortexText)
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = { Text("Поиск по чатам…", fontSize = 13.sp, color = CortexText3) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )

                    Text(
                        "ИСТОРИЯ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CortexText3,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                    )

                    val filteredChats = chats.filter {
                        searchQuery.isBlank() || it.title.contains(searchQuery.trim(), ignoreCase = true)
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredChats, key = { it.id }) { thread ->
                            val selected = thread.id == activeChat.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) CortexActive else Color.Transparent)
                                    .clickable {
                                        activeChatId = thread.id
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = thread.title,
                                    color = if (selected) CortexText else CortexText2,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (chats.size > 1) {
                                    Text(
                                        text = "✕",
                                        color = CortexText3,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .padding(start = 8.dp)
                                            .clickable {
                                                val remaining = chats.filterNot { it.id == thread.id }
                                                chats = remaining
                                                if (activeChatId == thread.id) {
                                                    activeChatId = remaining.first().id
                                                }
                                            }
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = CortexLine)
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isGenerating) Color(0xFFD6A24A) else Color(0xFF5EB383))
                        )
                        Text(
                            text = if (isGenerating) "Думает…" else "Готов к работе",
                            fontSize = 12.sp,
                            color = CortexText3
                        )
                    }
                }
            }
        }
    ) {
        Scaffold(
            containerColor = CortexBg,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = CortexBg,
                        titleContentColor = CortexText
                    ),
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Text("☰", color = CortexText2, fontSize = 16.sp)
                        }
                    },
                    title = {
                        Text(
                            text = activeChat.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        val hasSys = activeChat.systemPrompt.isNotBlank()
                        TextButton(
                            onClick = {
                                sysDraft = activeChat.systemPrompt
                                showSysDialog = true
                            }
                        ) {
                            Text(
                                text = "Инструкция",
                                fontSize = 12.sp,
                                color = if (hasSys) CortexAccentWarm else CortexText3
                            )
                        }
                    }
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CortexBg)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModeChip(
                            label = "Рассуждение",
                            selected = reasoningEnabled,
                            onClick = { reasoningEnabled = !reasoningEnabled }
                        )
                        ModeChip(
                            label = "Поиск",
                            selected = searchEnabled,
                            onClick = { searchEnabled = !searchEnabled }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(CortexElev)
                            .border(1.dp, CortexLine, RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Спросите cortex…", color = CortexText3, fontSize = 14.sp) },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedTextColor = CortexText,
                                unfocusedTextColor = CortexText,
                                cursorColor = CortexAccent
                            ),
                            maxLines = 4,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { sendPrompt(inputText) },
                            enabled = inputText.isNotBlank() && !isGenerating,
                            shape = CircleShape,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(34.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CortexAccent,
                                contentColor = Color.White,
                                disabledContainerColor = CortexActive,
                                disabledContentColor = CortexText3
                            )
                        ) {
                            Text("↑", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (activeChat.messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(CortexAccentSoft)
                                .border(1.dp, CortexAccent.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(CortexAccent)
                            )
                        }
                        Text("Чем могу помочь", fontSize = 26.sp, fontWeight = FontWeight.Medium, color = CortexText)
                        Text("сегодня?", fontSize = 26.sp, fontWeight = FontWeight.Medium, color = CortexAccentWarm)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(activeChat.messages, key = { it.id }) { msg ->
                        if (msg.isUser) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = 300.dp)
                                        .clip(RoundedCornerShape(16.dp, 16.dp, 5.dp, 16.dp))
                                        .background(CortexUserBubble)
                                        .border(1.dp, CortexLine, RoundedCornerShape(16.dp, 16.dp, 5.dp, 16.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(msg.text, color = CortexText, fontSize = 14.5.sp)
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!msg.reasoning.isNullOrBlank()) {
                                    Text(
                                        text = "Ход рассуждений: ${msg.reasoning}",
                                        color = CortexText3,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(CortexElev)
                                            .border(1.dp, CortexLine, RoundedCornerShape(10.dp))
                                            .padding(10.dp)
                                    )
                                }
                                Text(
                                    text = msg.text,
                                    color = CortexText,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSysDialog) {
        AlertDialog(
            onDismissRequest = { showSysDialog = false },
            containerColor = CortexElev,
            titleContentColor = CortexText,
            textContentColor = CortexText2,
            title = { Text("Системная инструкция чата", fontSize = 16.sp) },
            text = {
                OutlinedTextField(
                    value = sysDraft,
                    onValueChange = { sysDraft = it },
                    placeholder = { Text("Например: Отвечай кратко и по делу.", color = CortexText3) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        updateActiveChat { it.copy(systemPrompt = sysDraft.trim()) }
                        showSysDialog = false
                    }
                ) {
                    Text("Сохранить", color = CortexAccentWarm)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        updateActiveChat { it.copy(systemPrompt = "") }
                        showSysDialog = false
                    }
                ) {
                    Text("Очистить", color = CortexText3)
                }
            }
        )
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) CortexAccentSoft else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) CortexAccent.copy(alpha = 0.45f) else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) CortexAccentWarm else CortexText3
        )
    }
}
