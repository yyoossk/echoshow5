package com.rusty.museecho.gadget

/**
 * Whether the blob's own little sounds may be heard, as far as the
 * front screen is concerned. The sounds are the character's voice:
 * its reaction chirps (a hop, a yawn, a startled squeak — see
 * [BlobSounds.forReaction]) and the soft UI ticks that belong to the
 * same family. Every one of them is played through the single choke
 * point GadgetService.playBlobSound, which consults this gate.
 *
 * The character lives on the muse-echo screen, so while the
 * dashboard (or anything else) is in front, its noises must not leak
 * onto a screen it isn't on — the user asked for exactly that.
 * Functional sounds are NOT this gate's business and never pass
 * through it: the thinking / error / pairing cues, timer and alarm
 * ringing, and spoken replies all play on their own paths and stay
 * audible whichever screen is showing (the dashboard conversation
 * keeps its voice).
 *
 * [museForeground] is VoiceGate's existing front-screen state — the
 * same one the wake-word gate reads — not a new flag: IntegratedRoot
 * maintains it as the root switches between the dashboard and the
 * muse screen.
 */
object BlobSoundGate {
    fun mayPlay(museForeground: Boolean): Boolean = museForeground
}
