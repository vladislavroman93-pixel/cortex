package com.cortex.app

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.Closeable
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyStore
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.UUID
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

class CancelledException : IOException("cancelled")

class LlmHttpException(val code: Int, val body: String) : IOException("HTTP $code")

/** Токен отмены: закрывает сетевое соединение, чтобы разблокировать чтение стрима. */
class CancelToken {
    @Volatile
    var cancelled: Boolean = false
        private set
    private var onCancel: (() -> Unit)? = null

    fun cancel() {
        var cb: (() -> Unit)? = null
        synchronized(this) {
            cancelled = true
            cb = onCancel
        }
        try {
            cb?.invoke()
        } catch (ignored: Exception) {
        }
    }

    fun bind(cb: () -> Unit) {
        var runNow = false
        synchronized(this) {
            onCancel = cb
            runNow = cancelled
        }
        if (runNow) {
            try {
                cb()
            } catch (ignored: Exception) {
            }
        }
    }
}

data class LlmEvent(val delta: String, val reasoning: String)

/** Потоковый ответ chat/completions (SSE). */
class LlmStream(private val conn: HttpURLConnection, private val reader: BufferedReader) : Closeable {
    private fun str(o: JSONObject, key: String): String =
        if (o.isNull(key)) "" else o.optString(key, "")

    /** Следующее событие с текстом, либо null в конце потока. */
    fun next(): LlmEvent? {
        while (true) {
            val line = reader.readLine() ?: return null
            val t = line.trim()
            if (t.isEmpty() || !t.startsWith("data:")) continue
            val payload = t.substring(5).trim()
            if (payload == "[DONE]") return null
            val obj = try {
                JSONObject(payload)
            } catch (ignored: Exception) {
                continue
            }
            if (obj.has("error") && !obj.isNull("error")) {
                val e = obj.opt("error")
                val msg = if (e is JSONObject) e.optString("message", e.toString()) else e.toString()
                throw IOException(msg)
            }
            val choices = obj.optJSONArray("choices") ?: continue
            if (choices.length() == 0) continue
            val choice = choices.optJSONObject(0) ?: continue
            val delta = choice.optJSONObject("delta") ?: choice.optJSONObject("message") ?: continue
            val content = str(delta, "content")
            var reasoning = str(delta, "reasoning_content")
            if (reasoning.isEmpty()) reasoning = str(delta, "reasoning")
            if (content.isNotEmpty() || reasoning.isNotEmpty()) return LlmEvent(content, reasoning)
        }
    }

    override fun close() {
        try {
            reader.close()
        } catch (ignored: Exception) {
        }
        try {
            conn.disconnect()
        } catch (ignored: Exception) {
        }
    }
}

/**
 * Единый клиент для двух провайдеров с одним форматом chat/completions:
 *  - GigaChat API (OAuth-токен, кэшируется и обновляется сам);
 *  - любой OpenAI-совместимый сервер с лёгкой 3B Q4-моделью (llama.cpp / Ollama / LM Studio).
 */
class LlmClient(context: Context) {
    private val appContext = context.applicationContext
    private val tokenLock = Any()
    private var gigaToken: String? = null
    private var gigaExpiresAt: Long = 0L
    private var gigaTokenKey: String = ""

    private val sslFactory: SSLSocketFactory? by lazy { buildSslFactory() }

    fun open(s: CortexSettings, messages: List<JSONObject>, cancel: CancelToken): LlmStream {
        var lastIo: IOException? = null
        var refreshed = false
        var attempt = 0
        while (attempt < 3) {
            if (cancel.cancelled) throw CancelledException()
            val startedAt = System.currentTimeMillis()
            try {
                return openOnce(s, messages, cancel)
            } catch (e: LlmHttpException) {
                if (e.code == 401 && !s.isLocal && !refreshed) {
                    refreshed = true
                    invalidateToken()
                } else {
                    throw e
                }
            } catch (e: CancelledException) {
                throw e
            } catch (e: IOException) {
                if (cancel.cancelled) throw CancelledException()
                lastIo = e
                // долгое ожидание (таймаут чтения) повторно не ждём: повторяем только быстрые сбои соединения
                if (System.currentTimeMillis() - startedAt > 20000L) break
                if (attempt == 0) {
                    try {
                        Thread.sleep(700)
                    } catch (ignored: InterruptedException) {
                    }
                } else {
                    break
                }
            }
            attempt++
        }
        throw lastIo ?: IOException("unknown error")
    }

    private fun openOnce(s: CortexSettings, messages: List<JSONObject>, cancel: CancelToken): LlmStream {
        val base = (if (s.isLocal) s.localBaseUrl else s.gigaBaseUrl).trim().trimEnd('/')
        val conn = connect(URL(base + "/chat/completions"), s)
        cancel.bind { conn.disconnect() }
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("Accept", "text/event-stream")
            conn.setRequestProperty("Accept-Encoding", "identity") // gzip буферизует SSE и ломает потоковый вывод
            if (s.isLocal) {
                if (s.localKey.isNotBlank()) conn.setRequestProperty("Authorization", "Bearer " + s.localKey)
            } else {
                conn.setRequestProperty("Authorization", "Bearer " + gigaAccessToken(s))
            }

            val arr = JSONArray()
            for (m in messages) arr.put(m)
            val body = JSONObject()
                .put("model", s.activeModel)
                .put("messages", arr)
                .put("stream", true)
                .put("temperature", s.temperature)
                .put("max_tokens", s.maxTokens)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code !in 200..299) {
                val err = try {
                    conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                } catch (ignored: Exception) {
                    ""
                }
                conn.disconnect()
                throw LlmHttpException(code, err.take(4000))
            }
            return LlmStream(conn, BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)))
        } catch (e: Exception) {
            conn.disconnect()
            if (cancel.cancelled) throw CancelledException()
            throw e
        }
    }

    private fun connect(url: URL, s: CortexSettings): HttpURLConnection {
        val c = url.openConnection() as HttpURLConnection
        if (c is HttpsURLConnection) {
            sslFactory?.let { c.sslSocketFactory = it }
        }
        c.connectTimeout = 15000
        c.readTimeout = s.timeoutSec * 1000
        c.useCaches = false
        c.instanceFollowRedirects = true
        return c
    }

    fun invalidateToken() {
        synchronized(tokenLock) {
            gigaToken = null
            gigaExpiresAt = 0L
        }
    }

    private fun gigaAccessToken(s: CortexSettings): String {
        val token: String = synchronized(tokenLock) {
            val now = System.currentTimeMillis()
            val cached = gigaToken
            if (cached != null && gigaTokenKey == s.gigaKey && now < gigaExpiresAt - 60000L) {
                cached
            } else {
                val fresh = fetchGigaToken(s)
                gigaToken = fresh.first
                gigaExpiresAt = fresh.second
                gigaTokenKey = s.gigaKey
                fresh.first
            }
        }
        return token
    }

    private fun fetchGigaToken(s: CortexSettings): Pair<String, Long> {
        var key = s.gigaKey.trim()
        if (key.startsWith("Basic ", ignoreCase = true)) key = key.substring(6).trim()
        val basic = if (key.contains(":")) Base64.encodeToString(key.toByteArray(Charsets.UTF_8), Base64.NO_WRAP) else key

        val conn = connect(URL(s.gigaAuthUrl.trim()), s)
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Authorization", "Basic " + basic)
            conn.setRequestProperty("RqUID", UUID.randomUUID().toString())
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.setRequestProperty("Accept", "application/json")
            val form = "scope=" + URLEncoder.encode(s.gigaScope.trim(), "UTF-8")
            conn.outputStream.use { it.write(form.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = try {
                    conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                } catch (ignored: Exception) {
                    ""
                }
                throw LlmHttpException(code, err.take(2000))
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(text)
            val tok = json.optString("access_token", "")
            if (tok.isEmpty()) throw IOException("GigaChat: пустой access_token")
            var exp = json.optLong("expires_at", 0L)
            if (exp < 1000000000000L) exp = System.currentTimeMillis() + 25L * 60L * 1000L
            return Pair(tok, exp)
        } finally {
            conn.disconnect()
        }
    }

    /** Проверка подключения для кнопки «Проверить» в настройках. Бросает исключение при ошибке. */
    fun ping(s: CortexSettings): String {
        if (!s.isLocal) {
            invalidateToken()
            gigaAccessToken(s)
            return "GigaChat: токен получен, модель «" + s.gigaModel + "»"
        }
        val base = s.localBaseUrl.trim().trimEnd('/')
        val conn = connect(URL(base + "/models"), s)
        try {
            if (s.localKey.isNotBlank()) conn.setRequestProperty("Authorization", "Bearer " + s.localKey)
            val code = conn.responseCode
            if (code !in 200..299) throw LlmHttpException(code, "")
            return "Сервер отвечает (HTTP " + code + "), модель «" + s.localModel + "»"
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Сертификаты НУЦ Минцифры (нужны для GigaChat) кладутся в app/src/main/assets/certs/*.pem|crt|cer.
     * Они добавляются к системному хранилищу, а не заменяют его.
     */
    private fun buildSslFactory(): SSLSocketFactory? {
        return try {
            val names = appContext.assets.list("certs") ?: return null
            val ks = KeyStore.getInstance(KeyStore.getDefaultType())
            ks.load(null, null)
            val cf = CertificateFactory.getInstance("X.509")
            var count = 0
            for (n in names) {
                val low = n.lowercase()
                if (!(low.endsWith(".pem") || low.endsWith(".crt") || low.endsWith(".cer"))) continue
                appContext.assets.open("certs/" + n).use { input ->
                    for (cert in cf.generateCertificates(input)) {
                        ks.setCertificateEntry("cx" + count, cert)
                        count++
                    }
                }
            }
            if (count == 0) return null

            val defFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            defFactory.init(null as KeyStore?)
            val customFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            customFactory.init(ks)
            val def = defFactory.trustManagers.filterIsInstance<X509TrustManager>().first()
            val custom = customFactory.trustManagers.filterIsInstance<X509TrustManager>().first()

            val composite = object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {
                    def.checkClientTrusted(chain, authType)
                }

                override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
                    try {
                        def.checkServerTrusted(chain, authType)
                    } catch (ignored: CertificateException) {
                        custom.checkServerTrusted(chain, authType)
                    }
                }

                override fun getAcceptedIssuers(): Array<X509Certificate> =
                    def.acceptedIssuers + custom.acceptedIssuers
            }
            val ctx = SSLContext.getInstance("TLS")
            ctx.init(null, arrayOf<TrustManager>(composite), null)
            ctx.socketFactory
        } catch (ignored: Exception) {
            null
        }
    }
}
