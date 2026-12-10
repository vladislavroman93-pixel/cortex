package com.cortex.app

import android.content.Context

/** Все настройки лежат в приватных SharedPreferences приложения, в коде секретов нет. */
data class CortexSettings(
    val provider: String,
    val gigaKey: String,
    val gigaScope: String,
    val gigaModel: String,
    val gigaBaseUrl: String,
    val gigaAuthUrl: String,
    val localBaseUrl: String,
    val localModel: String,
    val localKey: String,
    val localVision: Boolean,
    val timeoutSec: Int,
    val temperature: Double,
    val maxTokens: Int
) {
    val isLocal: Boolean get() = provider == PROVIDER_LOCAL

    val configured: Boolean
        get() = if (isLocal) localBaseUrl.isNotBlank() && localModel.isNotBlank() else gigaKey.isNotBlank()

    val activeModel: String get() = if (isLocal) localModel else gigaModel

    companion object {
        const val PROVIDER_GIGA = "gigachat"
        const val PROVIDER_LOCAL = "local"
    }
}

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("cortex_settings", Context.MODE_PRIVATE)

    fun load(): CortexSettings = CortexSettings(
        provider = prefs.getString("provider", CortexSettings.PROVIDER_GIGA) ?: CortexSettings.PROVIDER_GIGA,
        gigaKey = prefs.getString("gigaKey", "") ?: "",
        gigaScope = prefs.getString("gigaScope", "GIGACHAT_API_PERS") ?: "GIGACHAT_API_PERS",
        gigaModel = prefs.getString("gigaModel", "GigaChat") ?: "GigaChat",
        gigaBaseUrl = prefs.getString("gigaBaseUrl", "https://gigachat.devices.sberbank.ru/api/v1")
            ?: "https://gigachat.devices.sberbank.ru/api/v1",
        gigaAuthUrl = prefs.getString("gigaAuthUrl", "https://ngw.devices.sberbank.ru:9443/api/v2/oauth")
            ?: "https://ngw.devices.sberbank.ru:9443/api/v2/oauth",
        // Лёгкая 3B-модель в 4-битном GGUF (Q4_K_M) за OpenAI-совместимым сервером
        // (llama.cpp llama-server / Ollama / LM Studio). Имя и адрес меняются в настройках.
        localBaseUrl = prefs.getString("localBaseUrl", "http://127.0.0.1:8080/v1") ?: "http://127.0.0.1:8080/v1",
        localModel = prefs.getString("localModel", "llama-3.2-3b-instruct-q4_k_m")
            ?: "llama-3.2-3b-instruct-q4_k_m",
        localKey = prefs.getString("localKey", "") ?: "",
        localVision = prefs.getBoolean("localVision", false),
        timeoutSec = prefs.getInt("timeoutSec", 120).coerceIn(10, 170),
        temperature = prefs.getFloat("temperature", 0.7f).toDouble(),
        maxTokens = prefs.getInt("maxTokens", 2048).coerceIn(64, 32768)
    )

    fun save(s: CortexSettings) {
        prefs.edit()
            .putString("provider", s.provider)
            .putString("gigaKey", s.gigaKey.trim())
            .putString("gigaScope", s.gigaScope.trim())
            .putString("gigaModel", s.gigaModel.trim())
            .putString("gigaBaseUrl", s.gigaBaseUrl.trim())
            .putString("gigaAuthUrl", s.gigaAuthUrl.trim())
            .putString("localBaseUrl", s.localBaseUrl.trim())
            .putString("localModel", s.localModel.trim())
            .putString("localKey", s.localKey.trim())
            .putBoolean("localVision", s.localVision)
            .putInt("timeoutSec", s.timeoutSec)
            .putFloat("temperature", s.temperature.toFloat())
            .putInt("maxTokens", s.maxTokens)
            .apply()
    }
}
