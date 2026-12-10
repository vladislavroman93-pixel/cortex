package com.cortex.app

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/** Нативное распознавание речи для полифила webkitSpeechRecognition. Все методы вызываются с главного потока. */
class SpeechController(
    private val activity: MainActivity,
    private val emit: (String, String) -> Unit
) {
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var ended = true
    private var generation = 0

    fun start(lang: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(activity)) {
            emit("error", "service-not-allowed")
            emit("end", "")
            return
        }
        activity.withAudioPermission { granted ->
            if (!granted) {
                emit("error", "not-allowed")
                emit("end", "")
            } else {
                begin(lang)
            }
        }
    }

    private fun begin(lang: String) {
        destroy()
        generation++
        val gen = generation
        ended = false
        val r = SpeechRecognizer.createSpeechRecognizer(activity)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                if (gen != generation || ended) return
                val t = firstText(partialResults)
                if (t.isNotEmpty()) emit("partial", t)
            }

            override fun onResults(results: Bundle?) {
                if (gen != generation || ended) return
                val t = firstText(results)
                if (t.isNotEmpty()) emit("final", t)
                finish(gen)
            }

            override fun onError(error: Int) {
                if (gen != generation || ended) return
                val code = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "no-speech"
                    SpeechRecognizer.ERROR_AUDIO -> "audio-capture"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "not-allowed"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "network"
                    SpeechRecognizer.ERROR_CLIENT -> "aborted"
                    else -> "service-not-allowed"
                }
                emit("error", code)
                finish(gen)
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, activity.packageName)
        }
        try {
            r.startListening(intent)
            emit("start", "")
        } catch (e: Exception) {
            emit("error", "audio-capture")
            finish(gen)
        }
    }

    private fun firstText(b: Bundle?): String {
        val list = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        return if (list != null && list.isNotEmpty()) list[0].trim() else ""
    }

    private fun finish(gen: Int) {
        if (gen != generation || ended) return
        ended = true
        emit("end", "")
        main.post { if (gen == generation) destroy() }
    }

    fun stop() {
        try {
            recognizer?.stopListening()
        } catch (ignored: Exception) {
        }
    }

    fun abort() {
        val gen = generation
        try {
            recognizer?.cancel()
        } catch (ignored: Exception) {
        }
        finish(gen)
    }

    private fun destroy() {
        try {
            recognizer?.destroy()
        } catch (ignored: Exception) {
        }
        recognizer = null
    }

    fun release() {
        generation++
        ended = true
        destroy()
    }
}
