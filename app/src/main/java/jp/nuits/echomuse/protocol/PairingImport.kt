package jp.nuits.echomuse.protocol

import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Imports a finished pairing that was produced on another device.
 *
 * The whole gadget state is three plain files in the store directory
 * (identity.json, pairing.json, sdk_token): the identity is just a MAC
 * string, the pairing is a set of OAuth tokens, and the Noise key pairs
 * are generated per handshake and never persisted. Nothing is bound to
 * the Android Keystore or to device-specific hardware, so a pairing
 * completed elsewhere can be moved here by copying the three files.
 *
 * Two layouts are accepted:
 *  - the echo-muse layout, taken as-is;
 *  - the legacy muse-echo layout (the same three file names, written by
 *    the older app and by the Linux SDK), whose pairing.json has no
 *    node_id / sdk_token_hint. A pairing made by this implementation
 *    always stores node_id = the identity's setup node id
 *    ("gadget-" + the MAC suffix, see AndroidBlePairingServer), and the
 *    hint is derived from the SDK token, so both fields are filled in
 *    deterministically during import.
 */
object PairingImport {
    const val IDENTITY_FILE = "identity.json"
    const val PAIRING_FILE = "pairing.json"
    const val SDK_TOKEN_FILE = "sdk_token"

    fun importPairing(
        store: GadgetStateStore,
        identityText: String,
        pairingText: String,
        sdkTokenText: String,
    ): Result<SavedPairing> {
        return try {
            val token = sdkTokenText.trim()
            GadgetStateStore.validateSdkToken(token)

            val mac = JSONObject(identityText).optString("mac", "").trim()
            require(GadgetIdentity.isValidMac(mac)) {
                "identity.json の MAC アドレスが不正です"
            }

            val pairObj = JSONObject(pairingText)
            val nodeId = pairObj.optString("node_id", "").trim()
            if (!GadgetIdentity.NODE_ID_RE.matches(nodeId)) {
                pairObj.put("node_id", GadgetIdentity(mac).setupNodeId)
            }
            if (pairObj.optString("sdk_token_hint", "").isBlank()) {
                pairObj.put("sdk_token_hint", GadgetStateStore.sdkTokenHint(token))
            }
            val record = SavedPairing.fromJson(pairObj)
                ?: throw IllegalArgumentException(
                    "pairing.json の内容が不正です（access_token と refresh_token が必要です）",
                )

            // Write order matters: the pairing record is the commit
            // point, so it lands last, after identity and token.
            writeAtomic(
                File(store.dir, IDENTITY_FILE),
                JSONObject().put("mac", mac).toString(2),
            )
            store.saveSdkToken(token)
            store.saveNewPairing(record)
            Result.success(store.loadPairing() ?: record)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeAtomic(target: File, content: String) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, ".${target.name}.${UUID.randomUUID()}.tmp")
        try {
            FileOutputStream(tmp).use { fos ->
                fos.write(content.toByteArray(Charsets.UTF_8))
                fos.flush()
                fos.fd.sync()
            }
            if (!tmp.renameTo(target)) {
                target.delete()
                if (!tmp.renameTo(target)) {
                    throw IllegalStateException("Failed to move ${tmp.name} to ${target.name}")
                }
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }
}
