package com.xappuep.familybudget.ui.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
/**
 * Thin wrapper around Android SpeechRecognizer (ru-RU).
 * Does not log transcripts. Offline ASR is not guaranteed.
 */
class SpeechCaptureController(
    private val context: Context,
    private val callbacks: Callbacks,
) {
    interface Callbacks {
        fun onState(state: SpeechUiState)

        fun onPartial(text: String)

        fun onFinal(text: String)

        fun onError(messageRu: String)
    }

    enum class SpeechUiState {
        Idle,
        Listening,
        Processing,
    }

    private var recognizer: SpeechRecognizer? = null
    private var running = false

    fun isRecognitionAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(preferOffline: Boolean) {
        if (running) return
        if (!isRecognitionAvailable()) {
            callbacks.onError("Служба распознавания речи недоступна на этом устройстве.")
            return
        }
        stopInternal()
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = sr
        sr.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    callbacks.onState(SpeechUiState.Listening)
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) = Unit

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    callbacks.onState(SpeechUiState.Processing)
                }

                override fun onError(error: Int) {
                    running = false
                    callbacks.onState(SpeechUiState.Idle)
                    callbacks.onError(mapError(error))
                }

                override fun onResults(results: Bundle?) {
                    running = false
                    callbacks.onState(SpeechUiState.Idle)
                    val texts =
                        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val best = texts.firstOrNull().orEmpty().trim()
                    if (best.isEmpty()) {
                        callbacks.onError("Речь не распознана. Повторите или введите вручную.")
                    } else {
                        callbacks.onFinal(best)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val texts =
                        partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            .orEmpty()
                    val best = texts.firstOrNull().orEmpty().trim()
                    if (best.isNotEmpty()) callbacks.onPartial(best)
                }

                override fun onEvent(
                    eventType: Int,
                    params: Bundle?,
                ) = Unit
            },
        )
        val intent =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                if (preferOffline) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
        running = true
        callbacks.onState(SpeechUiState.Listening)
        try {
            sr.startListening(intent)
        } catch (t: Throwable) {
            running = false
            callbacks.onState(SpeechUiState.Idle)
            callbacks.onError(t.message ?: "Не удалось запустить распознавание.")
        }
    }

    fun cancel() {
        stopInternal()
        callbacks.onState(SpeechUiState.Idle)
    }

    fun release() {
        stopInternal()
    }

    private fun stopInternal() {
        running = false
        try {
            recognizer?.cancel()
        } catch (_: Throwable) {
        }
        try {
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        recognizer = null
    }

    private fun mapError(code: Int): String =
        when (code) {
            SpeechRecognizer.ERROR_AUDIO -> "Ошибка записи аудио."
            SpeechRecognizer.ERROR_CLIENT -> "Ошибка клиента распознавания."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "Нет разрешения на микрофон."
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            ->
                "Нет сети или сетевой тайм-аут. Локальное распознавание может быть недоступно."
            SpeechRecognizer.ERROR_NO_MATCH -> "Речь не распознана."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Распознавание занято. Повторите."
            SpeechRecognizer.ERROR_SERVER ->
                "Ошибка службы распознавания. Проверьте языковой пакет RU."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Тайм-аут: речь не обнаружена."
            // API 31+: LANGUAGE_UNAVAILABLE=13, LANGUAGE_NOT_SUPPORTED=14
            13, 14 ->
                "Русский языковой пакет распознавания недоступен."
            else -> "Ошибка распознавания (код $code)."
        }
}
