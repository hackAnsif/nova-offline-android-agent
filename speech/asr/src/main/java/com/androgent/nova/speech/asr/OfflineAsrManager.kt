package com.androgent.nova.speech.asr

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AsrState(
    val isListening: Boolean = false,
    val partialText: String = "",
    val finalText: String = "",
    val backend: String = "Android Offline SpeechRecognizer (sherpa-onnx pack pluggable)",
    val statusMessage: String = "Idle — tap mic to speak"
)

/**
 * Push-to-talk offline speech recognition controller.
 * Explicitly requests EXTRA_PREFER_OFFLINE=true and never records silently in background.
 * For full offline Malayalam/Manglish ASR, integrate sherpa-onnx ONNX packs (see docs/MODEL_RESEARCH.md).
 */
class OfflineAsrManager(private val context: Context) {
    private val _state = MutableStateFlow(AsrState())
    val state: StateFlow<AsrState> = _state.asStateFlow()

    private var recognizer: SpeechRecognizer? = null

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(languageTag: String = "en-IN", onFinalResult: (String) -> Unit) {
        if (!isAvailable()) {
            _state.value = _state.value.copy(
                isListening = false,
                statusMessage = "No on-device speech recognizer installed. Install an offline voice pack or sherpa-onnx model."
            )
            return
        }
        stopListening()
        val rec = SpeechRecognizer.createSpeechRecognizer(context).also { recognizer = it }
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = _state.value.copy(isListening = true, partialText = "", statusMessage = "Listening offline ($languageTag)…")
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                _state.value = _state.value.copy(isListening = false, statusMessage = "Processing…")
            }
            override fun onError(error: Int) {
                _state.value = _state.value.copy(
                    isListening = false,
                    statusMessage = "Offline ASR error code $error (verify offline language pack is downloaded)."
                )
            }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                _state.value = _state.value.copy(isListening = false, finalText = text, statusMessage = if (text.isNotBlank()) "Captured" else "No speech detected")
                if (text.isNotBlank()) onFinalResult(text)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                _state.value = _state.value.copy(partialText = partial)
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        rec.startListening(intent)
    }

    fun stopListening() {
        runCatching { recognizer?.stopListening(); recognizer?.destroy() }
        recognizer = null
        _state.value = _state.value.copy(isListening = false)
    }
}
