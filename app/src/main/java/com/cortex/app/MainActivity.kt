package com.cortex.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class ChatMessage(
    val id: Long,
    val role: String,
    val text: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CortexComposeApp()
        }
    }
}

@Composable
fun CortexComposeApp() {
    var prompt by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Готов к работе") }
    var nextId by remember { mutableLongStateOf(1L) }
    val messages = remember {
        mutableStateListOf(
            ChatMessage(0L, "Cortex", "Нативный экран на Jetpack Compose запущен. Удерживайте кнопку для голоса или введите запрос.")
        )
    }

    val holdScale by animateFloatAsState(
        targetValue = if (isRecording) 1.06f else 1f,
        label = "holdScale"
    )
    val holdColor by animateColorAsState(
        targetValue = if (isRecording) Color(0xFFD9534F) else Color(0xFF2B303A),
        label = "holdColor"
    )

    fun sendCurrentPrompt() {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        messages.add(ChatMessage(nextId++, "Вы", clean))
        messages.add(ChatMessage(nextId++, "Cortex", "Запрос принят: «$clean». Следующим шагом подключим реальный API ИИ."))
        prompt = ""
        statusText = "Ответ сформирован"
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0E1116)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text(
                text = "CORTEX",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = statusText,
                color = Color(0xFF9AA4B2),
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isUser = msg.role == "Вы"
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = if (isUser) Color(0xFF1E293B) else Color(0xFF161B22),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Column {
                            Text(
                                text = msg.role,
                                color = if (isUser) Color(0xFF7DD3FC) else Color(0xFFA7F3D0),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = msg.text,
                                color = Color(0xFFE6EDF3),
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Введите сообщение...", color = Color(0xFF6E7681)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF58A6FF),
                        unfocusedBorderColor = Color(0xFF30363D)
                    )
                )

                Button(
                    onClick = { sendCurrentPrompt() },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Отправить")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .scale(holdScale)
                    .background(color = holdColor, shape = RoundedCornerShape(14.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                isRecording = true
                                statusText = "Удержание: запись голоса активна..."
                                tryAwaitRelease()
                                isRecording = false
                                statusText = "Отпущено: голос зафиксирован"
                                messages.add(
                                    ChatMessage(
                                        nextId++,
                                        "Система",
                                        "Событие hold-to-talk отработало (нажатие и отпускание)."
                                    )
                                )
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isRecording) "ОТПУСТИТЕ ДЛЯ ЗАВЕРШЕНИЯ" else "УДЕРЖИВАЙТЕ ДЛЯ ГОЛОСА",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}
