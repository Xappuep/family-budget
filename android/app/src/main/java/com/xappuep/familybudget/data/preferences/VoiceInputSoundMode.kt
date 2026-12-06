package com.xappuep.familybudget.data.preferences

/**
 * Controls **app-generated** voice-input feedback sounds only.
 * System / MIUI SpeechRecognizer beeps are outside app control (no public mute API).
 */
enum class VoiceInputSoundMode {
    /** App would play feedback at normal level (we currently emit none). */
    NORMAL,

    /** Quieter app feedback (reserved). */
    QUIET,

    /** Default: no app-generated voice sounds. */
    MUTE,
    ;

    fun labelRu(): String =
        when (this) {
            NORMAL -> "Обычная громкость"
            QUIET -> "Тихий звук"
            MUTE -> "Без звука"
        }

    companion object {
        fun fromStorage(raw: String?): VoiceInputSoundMode =
            entries.firstOrNull { it.name == raw } ?: MUTE
    }
}
