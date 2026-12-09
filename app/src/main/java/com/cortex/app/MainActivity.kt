package com.cortex.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

private const val BASE_API = "http://a1346218.xsph.ru:8000"

data class ChatItem(val id: String, val title: String)
data class ChatMessage(val role: String, val content: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                CortexNativeScreen()
            }
        }
    }
}

private suspend fun httpGet(path: String): String = withContext(Dispatchers.IO) {
    val conn = (URL("$BASE_API$path").openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15000
        readTimeout = 30000
    }
    try {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        BufferedReader(InputStreamReader(stream)).use { it.readText() }
    } finally {
        conn.disconnect()
    }
}

private suspend fun httpPostJson(path: String, jsonBody: String): String = withContext(Dispatchers.IO) {
    val conn = (URL("$BASE_API$path").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        doOutput = true
        connectTimeout = 15000
        readTimeout = 60000
        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
    }
    try {
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(jsonBody)
            writer.flush()
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        BufferedReader(InputStreamReader(stream)).use { it.readText() }
    } finally {
        conn.disconnect()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CortexNativeScreen() {
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var chats by remember { mutableStateOf<List<ChatItem>>(emptyList()) }
    var currentChatId by remember { mutableStateOf<String?>(null) }
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var inputText by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("готов") }
    var isSending by remember { mutableStateOf(false) }
    var reasoningEnabled by remember { mutableStateOf(false) }
    var searchEnabled by remember { mutableStateOf(false) }

    fun refreshChats() {
        scope.launch {
            try {
                val raw = httpGet("/chats")
                val arr = JSONArray(raw)
                val parsed = mutableListOf<ChatItem>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "chat_$i")
                    val title = obj.optString("title", id)
                    parsed.add(ChatItem(id = id, title = title))
                }
                chats = parsed
            } catch (_: Exception) {
            }
        }
    }

    fun selectChat(chatId: String?) {
        currentChatId = chatId
        if (chatId == null) {
            messages = emptyList()
            return
        }
        scope.launch {
            statusText = "загрузка..."
            try {
                val raw = httpGet("/chats/$chatId")
                val arr = JSONArray(raw)
                val loaded = mutableListOf<ChatMessage>()
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    loaded.add(
                        ChatMessage(
                            role = m.optString("role", "assistant"),
                            content = m.optString("content", "")
                        )
                    )
                }
                messages = loaded
                statusText = "готов"
            } catch (_: Exception) {
                statusText = "ошибка загрузки чата"
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshChats()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(modifier = Modifier.padding(16.dp).fillMaxHeight()) {
                    Text("Чаты Cortex", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            selectChat(null)
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ Новый чат")
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(chats) { chat ->
                            val selected = chat.id == currentChatId
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        selectChat(chat.id)
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(12.dp)
                            ) {
                                Text(chat.title, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Cortex", fontWeight = FontWeight.Bold)
                            Text(statusText, style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    navigationIcon = {
                        TextButton(onClick = { scope.launch { drawerState.open() } }) {
                            Text("Чаты")
                        }
                    },
                    actions = {
                        TextButton(onClick = { selectChat(null) }) {
                            Text("Новый")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = reasoningEnabled,
                        onClick = { reasoningEnabled = !reasoningEnabled },
                        label = { Text("Рассуждение") }
                    )
                    FilterChip(
                        selected = searchEnabled,
                        onClick = { searchEnabled = !searchEnabled },
                        label = { Text("Поиск") }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages) { msg ->
                        val isUser = msg.role == "user"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                color = if (isUser) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (isUser) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.widthIn(max = 310.dp)
                            ) {
                                Text(
                                    text = msg.content,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Сообщение...") },
                        modifier = Modifier.weight(1f),
                        maxLines = 4
                    )
                    Button(
                        enabled = !isSending && inputText.isNotBlank(),
                        onClick = {
                            val textToSend = inputText.trim()
                            inputText = ""
                            messages = messages + ChatMessage("user", textToSend)
                            isSending = true
                            statusText = "думает..."

                            scope.launch {
                                try {
                                    val payload = JSONObject().apply {
                                        if (currentChatId != null) put("chat_id", currentChatId)
                                        else put("chat_id", JSONObject.NULL)
                                        put("message", textToSend)
                                        put("reasoning", reasoningEnabled)
                                        put("search", searchEnabled)
                                    }
                                    val respRaw = httpPostJson("/chat", payload.toString())
                                    val data = JSONObject(respRaw)
                                    val newChatId = data.optString("chat_id", currentChatId ?: "")
                                    if (newChatId.isNotBlank()) currentChatId = newChatId
                                    val reply = data.optString("reply", "Пустой ответ от сервера.")
                                    messages = messages + ChatMessage("assistant", reply)
                                    refreshChats()
                                    statusText = "готов"
                                } catch (_: Exception) {
                                    messages = messages + ChatMessage(
                                        "assistant",
                                        "Ошибка связи с сервером Cortex."
                                    )
                                    statusText = "ошибка"
                                } finally {
                                    isSending = false
                                }
                            }
                        }
                    ) {
                        Text("Отпр.")
                    }
                }
            }
        }
    }
}
