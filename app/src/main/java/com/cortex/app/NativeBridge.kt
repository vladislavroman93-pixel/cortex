package com.cortex.app

import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.Toast
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Мост JS ↔ Kotlin. Каждый вызов проверяет одноразовый токен страницы, поэтому
 * iframe предпросмотра кода (sandbox) не может им пользоваться.
 */
class NativeBridge(
    private val activity: MainActivity,
    private val webView: WebView,
    private val token: String,
    private val router: ChatRouter
) {
    private val pool: ExecutorService = Executors.newCachedThreadPool()
    private val jobs = ConcurrentHashMap<String, CancelToken>()
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var destroyed = false
    lateinit var speech: SpeechController

    private fun q(s: String): String = JSONObject.quote(s)

    private fun eval(js: String) {
        main.post { if (!destroyed) webView.evaluateJavascript(js, null) }
    }

    fun emitSpeech(type: String, text: String) {
        eval("window.__cx&&window.__cx.sr(" + q(type) + "," + q(text) + ")")
    }

    /** Буферизует кусочки стрима и отдаёт в WebView пачками, чтобы длинные ответы не забивали UI-поток. */
    private inner class JsSink(private val id: String) : ResponseSink {
        private val lock = Any()
        private val buf = StringBuilder()
        private var scheduled = false

        private fun flushLocked() {
            if (buf.isEmpty()) return
            val t = buf.toString()
            buf.setLength(0)
            eval("window.__cx.chunk(" + q(id) + "," + q(t) + ")")
        }

        override fun head(status: Int, contentType: String) {
            synchronized(lock) {
                flushLocked()
                eval("window.__cx.head(" + q(id) + "," + status + "," + q(contentType) + ")")
            }
        }

        override fun chunk(text: String) {
            synchronized(lock) {
                buf.append(text)
                if (buf.length > 4096) {
                    flushLocked()
                } else if (!scheduled) {
                    scheduled = true
                    main.postDelayed({
                        synchronized(lock) {
                            scheduled = false
                            flushLocked()
                        }
                    }, 35)
                }
            }
        }

        override fun end() {
            synchronized(lock) {
                flushLocked()
                eval("window.__cx.end(" + q(id) + ")")
            }
        }

        override fun fail(message: String) {
            synchronized(lock) {
                flushLocked()
                eval("window.__cx.fail(" + q(id) + "," + q(message) + ")")
            }
        }
    }

    private fun ok(tok: String?): Boolean = !destroyed && tok == token

    @JavascriptInterface
    fun request(tok: String, id: String, method: String, path: String, body: String) {
        if (!ok(tok)) return
        val cancel = CancelToken()
        jobs[id] = cancel
        val sink = JsSink(id)
        try {
            pool.execute {
                try {
                    router.handle(method, path, body, sink, cancel)
                } finally {
                    jobs.remove(id)
                }
            }
        } catch (e: Exception) {
            jobs.remove(id)
            sink.fail("bridge closed")
        }
    }

    @JavascriptInterface
    fun cancel(tok: String, id: String) {
        if (!ok(tok)) return
        jobs.remove(id)?.cancel()
    }

    @JavascriptInterface
    fun openSettings(tok: String) {
        if (!ok(tok)) return
        main.post { activity.showSettings() }
    }

    @JavascriptInterface
    fun speechStart(tok: String, lang: String) {
        if (!ok(tok)) return
        main.post { speech.start(if (lang.isBlank()) "ru-RU" else lang) }
    }

    @JavascriptInterface
    fun speechStop(tok: String) {
        if (!ok(tok)) return
        main.post { speech.stop() }
    }

    @JavascriptInterface
    fun speechAbort(tok: String) {
        if (!ok(tok)) return
        main.post { speech.abort() }
    }

    /** Сохранение .md / кода в «Загрузки» (blob-ссылки в WebView сами по себе не скачиваются). */
    @JavascriptInterface
    fun saveFile(tok: String, name: String, mime: String, base64: String) {
        if (!ok(tok)) return
        pool.execute {
            val safe = name.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").ifBlank { "cortex.txt" }
            val message = try {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safe)
                        put(MediaStore.Downloads.MIME_TYPE, mime.substringBefore(';').ifBlank { "application/octet-stream" })
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val resolver = activity.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("MediaStore insert failed")
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: throw IllegalStateException("нет доступа к файлу")
                } else {
                    val dir = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: activity.filesDir
                    dir.mkdirs()
                    File(dir, safe).writeBytes(bytes)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Сохранено в «Загрузки»: " + safe
                else "Сохранено в папку приложения: " + safe
            } catch (e: Exception) {
                "Не удалось сохранить: " + (e.message ?: safe)
            }
            main.post { Toast.makeText(activity, message, Toast.LENGTH_LONG).show() }
        }
    }

    fun destroy() {
        destroyed = true
        for (c in jobs.values) c.cancel()
        jobs.clear()
        pool.shutdownNow()
    }
}
