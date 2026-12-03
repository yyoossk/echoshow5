package com.rusty.museecho.noise

/**
 * The responder side, for tests (a stand-in for the Muse VM).
 *
 * Round-12 lightweighting (item 5): this class lived in the main
 * source set (in NoiseXX.kt) although nothing in production ever
 * referenced it — the only caller is the test FakeVm's interop
 * vectors. It now lives in the test source set, in the same
 * package, so the tests keep compiling unchanged while the shipped
 * dex no longer carries it. It uses the main source set's
 * [SymmetricState] / [x25519] / DH/TAG lengths, which were widened
 * from file-private to internal for exactly this move.
 */
class NoiseXXResponder(
    private val payload: ByteArray = ByteArray(0),
    private val generateKey: () -> X25519KeyPair = X25519KeyPair::generate,
) {
    private val ss = SymmetricState().apply { initialize() }
    private var e: X25519KeyPair? = null

    fun readMessage1AndWriteMessage2(msg1: ByteArray): ByteArray {
        if (msg1.size < DH_LEN) throw NoiseProtocolError("NoiseXX: message 1 too short")
        val remoteE = msg1.copyOfRange(0, DH_LEN)
        ss.mixHash(remoteE)
        ss.decryptAndHash(msg1.copyOfRange(DH_LEN, msg1.size))
        val eph = generateKey().also { e = it }
        ss.mixHash(eph.publicKey)
        ss.mixKey(x25519(eph, remoteE))
        val s = generateKey()
        val encS = ss.encryptAndHash(s.publicKey)
        ss.mixKey(x25519(s, remoteE))
        return eph.publicKey + encS + ss.encryptAndHash(payload)
    }

    fun readMessage3(msg3: ByteArray) {
        val rs = ss.decryptAndHash(msg3.copyOfRange(0, DH_LEN + TAG_LEN))
        ss.mixKey(x25519(e!!, rs))
        ss.decryptAndHash(msg3.copyOfRange(DH_LEN + TAG_LEN, msg3.size))
    }

    /** Returns (send, receive) from the responder's point of view. */
    fun split(): Pair<CipherState, CipherState> = ss.split().let { (c1, c2) -> c2 to c1 }
}
