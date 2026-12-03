package com.rusty.museecho.gadget

/**
 * Round-9 lightweighting (item 10): when a dead system TTS
 * engine earns one rebind. [Speaker] holds one TextToSpeech for
 * its whole life; if the engine process dies mid-life every
 * speak() call fails and nothing ever recovers. The policy: on a
 * wholesale speak failure (the platform's ERROR result), rebind
 * ONCE and retry the queue ONCE — a second failure is a real
 * outage, reported through the ordinary silent/captions path,
 * not retried forever. The ERROR value is mirrored as a literal
 * (-1, android.speech.tts.TextToSpeech.ERROR) so this stays
 * plain-JVM testable, the same convention as [MemoryStages].
 * Pure and unit-tested.
 */
object TtsRebindPolicy {
    /** android.speech.tts.TextToSpeech.ERROR, mirrored. */
    const val SPEAK_ERROR = -1

    fun shouldRebind(alreadyRetried: Boolean, speakResult: Int): Boolean =
        !alreadyRetried && speakResult == SPEAK_ERROR
}
