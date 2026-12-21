package jp.nuits.echomuse.protocol

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class PairingImportTest {

    private val mac = "02:11:22:33:44:55"
    private val token = "mgst_" + "A".repeat(42) + "A"

    private fun newStore(): GadgetStateStore {
        val dir = Files.createTempDirectory("pairing-import").toFile()
        return GadgetStateStore(dir)
    }

    private fun legacyPairingJson(): String = JSONObject().apply {
        put("access_token", "access-1")
        put("refresh_token", "refresh-1")
        put("token_type", "device")
        put("username", "someone")
        put("api_url", "https://api.example")
        put("api_url_v2", "https://api2.example")
        put("noise_host", "noise.example")
        put("access_token_saved_at", 123L)
    }.toString()

    @Test
    fun legacyLayoutIsConvertedWithDerivedNodeId() {
        val store = newStore()
        val result = PairingImport.importPairing(
            store,
            JSONObject().put("mac", mac).toString(),
            legacyPairingJson(),
            token,
        )
        assertTrue(result.isSuccess)
        val saved = store.loadPairing()
        assertNotNull(saved)
        // The pairing flow of this implementation stores the setup node
        // id, which is "gadget-" + the last 6 hex digits of the MAC.
        assertEquals("gadget-334455", saved!!.nodeId)
        assertEquals(GadgetStateStore.sdkTokenHint(token), saved.sdkTokenHint)
        assertEquals("access-1", saved.accessToken)
        assertEquals(mac, store.loadOrCreateIdentity().mac)
        assertEquals(token, store.loadSdkToken())
    }

    @Test
    fun echoMuseLayoutIsImportedAsIs() {
        val store = newStore()
        val pairing = JSONObject(legacyPairingJson()).apply {
            put("node_id", "gadget-334455")
            put("sdk_token_hint", "mgst_AAAAAAA")
            put("pairing_id", "pid-1")
        }.toString()
        val result = PairingImport.importPairing(
            store,
            JSONObject().put("mac", mac).toString(),
            pairing,
            token,
        )
        assertTrue(result.isSuccess)
        val saved = store.loadPairing()
        assertNotNull(saved)
        assertEquals("gadget-334455", saved!!.nodeId)
        assertEquals("mgst_AAAAAAA", saved.sdkTokenHint)
        assertEquals("pid-1", saved.pairingId)
    }

    @Test
    fun invalidTokenIsRejectedAndNothingIsWritten() {
        val store = newStore()
        val result = PairingImport.importPairing(
            store,
            JSONObject().put("mac", mac).toString(),
            legacyPairingJson(),
            "not-a-token",
        )
        assertTrue(result.isFailure)
        assertEquals(null, store.loadPairing())
        assertTrue(!File(store.dir, "identity.json").exists())
    }

    @Test
    fun pairingWithoutTokensIsRejected() {
        val store = newStore()
        val result = PairingImport.importPairing(
            store,
            JSONObject().put("mac", mac).toString(),
            JSONObject().put("username", "x").toString(),
            token,
        )
        assertTrue(result.isFailure)
        assertEquals(null, store.loadPairing())
    }

    @Test
    fun invalidMacIsRejected() {
        val store = newStore()
        val result = PairingImport.importPairing(
            store,
            JSONObject().put("mac", "zz:zz").toString(),
            legacyPairingJson(),
            token,
        )
        assertTrue(result.isFailure)
    }
}
