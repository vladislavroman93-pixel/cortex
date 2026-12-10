package com.cortex.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Серверная часть истории: чаты хранятся в приватном файле приложения (атомарная запись). */
class ChatStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "cortex_chats.json")
    private val lock = Any()
    private var chats: JSONArray = readFile()

    private fun readFile(): JSONArray {
        return try {
            if (!file.exists()) JSONArray()
            else JSONObject(file.readText(Charsets.UTF_8)).optJSONArray("chats") ?: JSONArray()
        } catch (ignored: Exception) {
            JSONArray()
        }
    }

    private fun persist() {
        try {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(JSONObject().put("chats", chats).toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (ignored: Exception) {
        }
    }

    private fun find(id: String): JSONObject? {
        for (i in 0 until chats.length()) {
            val c = chats.optJSONObject(i) ?: continue
            if (c.optString("id") == id) return c
        }
        return null
    }

    fun list(): JSONArray = synchronized(lock) {
        val items = ArrayList<JSONObject>()
        for (i in 0 until chats.length()) {
            val c = chats.optJSONObject(i) ?: continue
            items.add(
                JSONObject()
                    .put("id", c.optString("id"))
                    .put("title", c.optString("title"))
                    .put("updated", c.optLong("updated"))
            )
        }
        items.sortByDescending { it.optLong("updated") }
        val out = JSONArray()
        for (o in items) out.put(o)
        out
    }

    fun get(id: String): JSONObject? = synchronized(lock) {
        val c = find(id) ?: return@synchronized null
        JSONObject(c.toString())
    }

    fun history(id: String): List<JSONObject> = synchronized(lock) {
        val c = find(id) ?: return@synchronized emptyList<JSONObject>()
        val arr = c.optJSONArray("messages") ?: JSONArray()
        val out = ArrayList<JSONObject>()
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out.add(JSONObject(it.toString())) }
        out
    }

    /** Возвращает существующий чат или создаёт новый (id можно задать, чтобы совпасть с ключом клиентского кэша). */
    fun getOrCreate(id: String?, title: String): String = synchronized(lock) {
        if (!id.isNullOrBlank()) {
            if (find(id) != null) return@synchronized id
        }
        val newId = if (!id.isNullOrBlank()) id else "c" + java.lang.Long.toString(System.currentTimeMillis(), 36) +
            java.lang.Integer.toString((Math.random() * 1679616).toInt(), 36)
        chats.put(
            JSONObject()
                .put("id", newId)
                .put("title", title)
                .put("updated", System.currentTimeMillis())
                .put("messages", JSONArray())
        )
        persist()
        newId
    }

    fun append(id: String, message: JSONObject) {
        synchronized(lock) {
            val c = find(id) ?: return
            val arr = c.optJSONArray("messages") ?: JSONArray().also { c.put("messages", it) }
            arr.put(message)
            c.put("updated", System.currentTimeMillis())
            persist()
        }
    }

    fun rename(id: String, title: String): Boolean = synchronized(lock) {
        val c = find(id) ?: return@synchronized false
        c.put("title", title.trim().take(120))
        persist()
        true
    }

    fun delete(id: String): Boolean = synchronized(lock) {
        for (i in 0 until chats.length()) {
            val c = chats.optJSONObject(i) ?: continue
            if (c.optString("id") == id) {
                val next = JSONArray()
                for (j in 0 until chats.length()) if (j != i) next.put(chats.get(j))
                chats = next
                persist()
                return@synchronized true
            }
        }
        false
    }
}
