package com.example.platform

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.domain.model.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "VoiceAssistantMgr"

sealed interface VoiceIoState {
    data object Idle : VoiceIoState
    data class Listening(val partialText: String = "") : VoiceIoState
    data object Speaking : VoiceIoState
    data class Error(val message: String) : VoiceIoState
}

@Singleton
class VoiceAssistantManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _state = MutableStateFlow<VoiceIoState>(VoiceIoState.Idle)
    val state: StateFlow<VoiceIoState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingUtterance: Pair<String, AppLanguage>? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var currentLanguage: AppLanguage = AppLanguage.ENGLISH

    fun initializeTts(language: AppLanguage) {
        currentLanguage = language
        if (tts == null) {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    applyLocale(currentLanguage)
                    pendingUtterance?.let { (pendingText, pendingLang) ->
                        pendingUtterance = null
                        applyLocale(pendingLang)
                        tts?.speak(pendingText, TextToSpeech.QUEUE_FLUSH, null, "tm_utt_${System.currentTimeMillis()}")
                    }
                } else {
                    Log.w(TAG, "TTS initialization status: $status")
                }
            }.apply {
                setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = VoiceIoState.Speaking
                    }

                    override fun onDone(utteranceId: String?) {
                        if (_state.value is VoiceIoState.Speaking) {
                            _state.value = VoiceIoState.Idle
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.value = VoiceIoState.Idle
                    }
                })
            }
        } else if (ttsReady) {
            applyLocale(language)
        }
    }

    private fun applyLocale(language: AppLanguage) {
        val locale = Locale.forLanguageTag(language.bcp47Locale)
        val res = tts?.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.language = Locale.forLanguageTag("en-IN")
        }
    }

    fun speak(text: String, language: AppLanguage) {
        val cleanText = text
            .replace(Regex("```[\\s\\S]*?```"), "")
            .replace(Regex("[#*_`>]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleanText.isBlank()) return
        currentLanguage = language
        if (!ttsReady) {
            pendingUtterance = cleanText to language
            initializeTts(language)
            return
        }
        applyLocale(language)
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "tm_utt_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        pendingUtterance = null
        tts?.stop()
        if (_state.value is VoiceIoState.Speaking) {
            _state.value = VoiceIoState.Idle
        }
    }

    fun startListening(
        language: AppLanguage,
        onFinalResult: (String) -> Unit
    ) {
        // Barge-in interruption: immediately silence TTS before opening mic
        stopSpeaking()
        currentLanguage = language

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = VoiceIoState.Error("On-device Speech Recognition is unavailable on this device. You can type or tap a quick chip below.")
            return
        }

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = VoiceIoState.Listening("")
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic to try again."
                        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        else -> "Voice input paused (code $error)."
                    }
                    _state.value = VoiceIoState.Error(msg)
                }

                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    _state.value = VoiceIoState.Idle
                    if (text.isNotBlank()) onFinalResult(text)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (partial.isNotBlank()) {
                        _state.value = VoiceIoState.Listening(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47Locale)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching {
            speechRecognizer?.startListening(intent)
        }.onFailure {
            _state.value = VoiceIoState.Error("Could not start microphone listener: ${it.localizedMessage}")
        }
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
        _state.value = VoiceIoState.Idle
    }

    fun shutdown() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }
}
