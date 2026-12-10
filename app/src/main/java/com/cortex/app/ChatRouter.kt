package com.cortex.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLDecoder

interface ResponseSink {
    fun head(status: Int, contentType: String)
    fun chunk(text: String)
    fun end()
    fun fail(message: String)
}

/**
 * Реализация серверного контракта Cortex поверх локального хранилища и LLM-клиента:
 *   GET /chats, GET /chats/:id, PATCH /chats/:id, DELETE /chats/:id, POST /chat (SSE-стрим).
 * Ответ 404/502/503/504 клиент трактует как «сервер недоступен» и переходит в локальный режим.
 */
class ChatRouter(
    private val store: ChatStore,
    private val settings: SettingsStore,
    private val llm: LlmClient
) {
    private class Guarded(private val inner: ResponseSink) : ResponseSink {
        @Volatile var headSent = false
        @Volatile var finished = false
        override fun head(status: Int, contentType: String) {
            if (headSent) return
            headSent = true
            inner.head(status, contentType)
        }
        override fun chunk(text: String) {
            if (headSent && !finished) inner.chunk(text)
        }
        override fun end() {
            if (finished) return
            finished = true
            inner.end()
        }
        override fun fail(message: String) {
            if (finished) return
            finished = true
            inner.fail(message)
        }
    }

    fun handle(method: String, rawPath: String, body: String, out: ResponseSink, cancel: CancelToken) {
        val sink = Guarded(out)
        try {
            route(method.uppercase(), rawPath, body, sink, cancel)
            if (!sink.finished) sink.end()
        } catch (ignored: CancelledException) {
            if (!sink.finished) sink.end()
        } catch (e: Throwable) {
            if (cancel.cancelled) {
                if (!sink.finished) sink.end()
            } else if (!sink.headSent) {
                json(sink, 500, JSONObject().put("detail", e.message ?: e.javaClass.simpleName))
                sink.end()
            } else {
                sink.fail(e.message ?: "ошибка")
            }
        }
    }

    private fun route(method: String, rawPath: String, body: String, sink: Guarded, cancel: CancelToken) {
        val path = rawPath.substringBefore('?').substringBefore('#')
        val seg = path.split('/').filter { it.isNotEmpty() }
        if (seg.isEmpty()) {
            json(sink, 404, JSONObject().put("detail", "not found"))
            return
        }
        when {
            seg.size == 1 && seg[0] == "chat" && method == "POST" -> handleChat(body, sink, cancel)
            seg.size == 1 && seg[0] == "chats" && method == "GET" -> json(sink, 200, store.list())
            seg.size == 2 && seg[0] == "chats" -> {
                val id = URLDecoder.decode(seg[1], "UTF-8")
                when (method) {
                    "GET" -> {
                        val c = store.get(id)
                        if (c == null) json(sink, 404, JSONObject().put("detail", "chat not found"))
                        else json(sink, 200, c)
                    }
                    "PATCH" -> {
                        val title = try {
                            JSONObject(body).optString("title", "")
                        } catch (ignored: Exception) {
                            ""
                        }
                        if (title.isBlank()) json(sink, 400, JSONObject().put("detail", "title required"))
                        else if (store.rename(id, title)) json(sink, 200, JSONObject().put("ok", true))
                        else json(sink, 404, JSONObject().put("detail", "chat not found"))
                    }
                    "DELETE" -> {
                        if (store.delete(id)) json(sink, 200, JSONObject().put("ok", true))
                        else json(sink, 404, JSONObject().put("detail", "chat not found"))
                    }
                    else -> json(sink, 405, JSONObject().put("detail", "method not allowed"))
                }
            }
            else -> json(sink, 404, JSONObject().put("detail", "not found"))
        }
    }

    private fun json(sink: Guarded, status: Int, payload: Any) {
        sink.head(status, "application/json; charset=utf-8")
        sink.chunk(payload.toString())
        sink.end()
    }

    private fun sse(obj: JSONObject): String = "data: " + obj.toString() + "\n\n"

    /** Сообщение пользователю в виде обычного ответа ассистента (без записи в историю). */
    private fun notice(sink: Guarded, text: String) {
        sink.head(200, "text/event-stream; charset=utf-8")
        sink.chunk(sse(JSONObject().put("delta", text)))
        sink.chunk("data: [DONE]\n\n")
        sink.end()
    }

    private fun friendlyHttp(s: CortexSettings, e: LlmHttpException): String {
        val who = if (s.isLocal) "Локальная модель" else "GigaChat"
        val hint = when (e.code) {
            401, 403 -> if (s.isLocal) "Проверь ключ API в настройках." else "Проверь Authorization key и scope в настройках (долгое нажатие на «cortex»)."
            404 -> "Проверь адрес сервера и имя модели в настройках."
            429 -> "Слишком много запросов, повтори позже."
            else -> ""
        }
        val details = e.body.trim().replace(Regex("\\s+"), " ").take(300)
        val sb = StringBuilder("⚠️ ").append(who).append(": HTTP ").append(e.code).append('.')
        if (hint.isNotEmpty()) sb.append(' ').append(hint)
        if (details.isNotEmpty()) sb.append("\n\n").append(details)
        return sb.toString()
    }

    private fun handleChat(body: String, sink: Guarded, cancel: CancelToken) {
        val req = JSONObject(body)
        val text = req.optString("message", "").trim()
        val atts = req.optJSONArray("attachments") ?: JSONArray()
        val sys = req.optString("system_prompt", "").trim()
        val wantReasoning = req.optBoolean("reasoning", false)
        val chatIdIn = if (req.isNull("chat_id")) "" else req.optString("chat_id", "").trim()
        val s = settings.load()

        if (!s.configured) {
            notice(
                sink,
                "⚙️ Cortex ещё не настроен. Удерживай слово «cortex» в боковом меню (или статус внизу), " +
                    "чтобы открыть настройки: ключ GigaChat либо адрес локальной 3B Q4-модели."
            )
            return
        }

        val msgs = ArrayList<JSONObject>()
        val systemText = StringBuilder()
        if (sys.isNotEmpty()) systemText.append(sys)
        if (wantReasoning) {
            if (systemText.isNotEmpty()) systemText.append("\n\n")
            systemText.append(
                "Если вопрос требует размышления, сначала кратко опиши ход мысли внутри тегов <think>…</think>, " +
                    "затем дай итоговый ответ вне тегов."
            )
        }
        if (systemText.isNotEmpty()) msgs.add(JSONObject().put("role", "system").put("content", systemText.toString()))

        // История: последние сообщения в пределах ~24k символов (контекст у 3B-модели небольшой)
        val past = if (chatIdIn.isNotEmpty()) store.history(chatIdIn) else emptyList()
        val picked = ArrayList<JSONObject>()
        var budget = 24000
        for (i in past.indices.reversed()) {
            val m = past[i]
            val role = m.optString("role")
            val content = m.optString("content", "")
            if ((role != "user" && role != "assistant") || content.isEmpty()) continue
            if (budget - content.length < 0 && picked.isNotEmpty()) break
            budget -= content.length
            picked.add(JSONObject().put("role", role).put("content", content))
            if (picked.size >= 24) break
        }
        picked.reverse()
        msgs.addAll(picked)
        msgs.add(buildUserMessage(text, atts, s))

        val stream = try {
            llm.open(s, msgs, cancel)
        } catch (e: CancelledException) {
            return
        } catch (e: LlmHttpException) {
            notice(sink, friendlyHttp(s, e))
            return
        } catch (e: IOException) {
            // сеть/таймаут: 503 → клиент включает локальный резервный режим
            json(sink, 503, JSONObject().put("detail", e.message ?: "network error"))
            return
        }

        val title = when {
            text.isNotEmpty() -> if (text.length > 34) text.take(34) + "…" else text
            atts.length() > 0 -> atts.optJSONObject(0)?.optString("name", "вложение") ?: "вложение"
            else -> "новый чат"
        }
        val chatId = store.getOrCreate(chatIdIn.ifEmpty { null }, title)
        store.append(chatId, JSONObject().put("role", "user").put("content", text).put("attachments", compactAttachments(atts)))

        sink.head(200, "text/event-stream; charset=utf-8")
        sink.chunk(sse(JSONObject().put("chat_id", chatId)))

        val reply = StringBuilder()
        val reasoning = StringBuilder()
        try {
            while (!cancel.cancelled) {
                val ev = stream.next() ?: break
                val o = JSONObject()
                if (ev.delta.isNotEmpty()) {
                    reply.append(ev.delta)
                    o.put("delta", ev.delta)
                }
                if (ev.reasoning.isNotEmpty()) {
                    reasoning.append(ev.reasoning)
                    o.put("reasoning_delta", ev.reasoning)
                }
                sink.chunk(sse(o))
            }
        } catch (e: IOException) {
            if (!cancel.cancelled) {
                val msg = if (e is java.net.SocketTimeoutException) "таймаут ожидания ответа модели" else (e.message ?: "обрыв соединения")
                sink.chunk(sse(JSONObject().put("delta", "\n\n⚠️ Ответ прерван: " + msg)))
            }
        } finally {
            stream.close()
        }

        if (reply.isNotEmpty() || reasoning.isNotEmpty()) {
            store.append(
                chatId,
                JSONObject().put("role", "assistant").put("content", reply.toString())
                    .put("reasoning", reasoning.toString()).put("sources", JSONArray())
            )
        }
        sink.chunk("data: [DONE]\n\n")
        sink.end()
    }

    private fun buildUserMessage(text: String, atts: JSONArray, s: CortexSettings): JSONObject {
        val textPart = StringBuilder(text)
        val images = ArrayList<String>()
        for (i in 0 until atts.length()) {
            val a = atts.optJSONObject(i) ?: continue
            val name = a.optString("name", "файл")
            val type = a.optString("type", "")
            val tc = if (a.isNull("textContent")) "" else a.optString("textContent", "")
            val dataUrl = if (a.isNull("dataUrl")) "" else a.optString("dataUrl", "")
            if (tc.isNotEmpty()) {
                textPart.append("\n\n--- Файл: ").append(name).append(" ---\n").append(tc.take(20000))
                if (tc.length > 20000) textPart.append("\n[…обрезано…]")
            } else if (type.startsWith("image/") && dataUrl.startsWith("data:")) {
                if (s.isLocal && s.localVision) images.add(dataUrl)
                else textPart.append("\n\n[Вложено изображение «").append(name).append("»: эта модель не получает картинки]")
            } else {
                textPart.append("\n\n[Вложение «").append(name).append("» (").append(type).append(") не передаётся модели]")
            }
        }
        val content = textPart.toString().ifBlank { "(пустое сообщение)" }
        if (images.isEmpty()) return JSONObject().put("role", "user").put("content", content)
        val parts = JSONArray().put(JSONObject().put("type", "text").put("text", content))
        for (u in images) {
            parts.put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", u)))
        }
        return JSONObject().put("role", "user").put("content", parts)
    }

    private fun compactAttachments(atts: JSONArray): JSONArray {
        val out = JSONArray()
        for (i in 0 until atts.length()) {
            val a = atts.optJSONObject(i) ?: continue
            out.put(
                JSONObject().put("name", a.optString("name")).put("type", a.optString("type"))
                    .put("size", a.optLong("size", 0L))
            )
        }
        return out
    }
}
