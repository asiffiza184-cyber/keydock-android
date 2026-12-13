package com.keydock.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Phase 1 local vault.
 * The complete credential payload is encrypted with AES-256-GCM. The AES key
 * is generated and held by Android Keystore and is never written to the vault file.
 */
class SecureVaultStore(context: Context) {
    private val appContext = context.applicationContext
    private val vaultFile = File(appContext.filesDir, "keydock-vault.enc")
    private val atomicVaultFile = AtomicFile(vaultFile)
    private val alias = "com.keydock.app.vault.aes.v1"

    @Synchronized
    fun load(): List<Credential> {
        if (!vaultFile.exists()) return emptyList()
        val envelope = JSONObject(atomicVaultFile.openRead().bufferedReader(StandardCharsets.UTF_8).use { it.readText() })
        val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
        val encrypted = Base64.decode(envelope.getString("data"), Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        val clear = cipher.doFinal(encrypted).toString(StandardCharsets.UTF_8)
        val array = JSONArray(clear)
        return buildList<Credential> {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                add(
                    Credential(
                        id = item.getString("id"),
                        provider = Provider.valueOf(item.getString("provider")),
                        label = item.getString("label"),
                        secret = item.getString("secret"),
                        createdAt = item.getLong("createdAt"),
                        verificationStatus = item.optString("verificationStatus", "NOT_VERIFIED"),
                        accountName = item.optString("accountName").takeIf { it.isNotBlank() && it != "null" },
                        accountLogin = item.optString("accountLogin").takeIf { it.isNotBlank() && it != "null" },
                        accountId = item.optString("accountId").takeIf { it.isNotBlank() && it != "null" },
                        accountDetails = item.optString("accountDetails").takeIf { it.isNotBlank() && it != "null" },
                        lastVerifiedAt = item.optLong("lastVerifiedAt").takeIf { item.has("lastVerifiedAt") && !item.isNull("lastVerifiedAt") && it > 0 },
                        primaryCount = item.optInt("primaryCount").takeIf { item.has("primaryCount") && !item.isNull("primaryCount") },
                        secondaryCount = item.optInt("secondaryCount").takeIf { item.has("secondaryCount") && !item.isNull("secondaryCount") },
                        tertiaryCount = item.optInt("tertiaryCount").takeIf { item.has("tertiaryCount") && !item.isNull("tertiaryCount") },
                        primaryLabel = item.optString("primaryLabel").takeIf { it.isNotBlank() && it != "null" },
                        secondaryLabel = item.optString("secondaryLabel").takeIf { it.isNotBlank() && it != "null" },
                        tertiaryLabel = item.optString("tertiaryLabel").takeIf { it.isNotBlank() && it != "null" },
                        permissions = item.optString("permissions").takeIf { it.isNotBlank() && it != "null" },
                        rateLimitRemaining = item.optInt("rateLimitRemaining").takeIf { item.has("rateLimitRemaining") && !item.isNull("rateLimitRemaining") },
                        rateLimitReset = item.optLong("rateLimitReset").takeIf { item.has("rateLimitReset") && !item.isNull("rateLimitReset") && it > 0 },
                        lastMessage = item.optString("lastMessage").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    @Synchronized
    fun save(credentials: List<Credential>) {
        val array = JSONArray()
        credentials.forEach { credential ->
            array.put(
                JSONObject()
                    .put("id", credential.id)
                    .put("provider", credential.provider.name)
                    .put("label", credential.label)
                    .put("secret", credential.secret)
                    .put("createdAt", credential.createdAt)
                    .put("verificationStatus", credential.verificationStatus)
                    .putNullable("accountName", credential.accountName)
                    .putNullable("accountLogin", credential.accountLogin)
                    .putNullable("accountId", credential.accountId)
                    .putNullable("accountDetails", credential.accountDetails)
                    .putNullable("lastVerifiedAt", credential.lastVerifiedAt)
                    .putNullable("primaryCount", credential.primaryCount)
                    .putNullable("secondaryCount", credential.secondaryCount)
                    .putNullable("tertiaryCount", credential.tertiaryCount)
                    .putNullable("primaryLabel", credential.primaryLabel)
                    .putNullable("secondaryLabel", credential.secondaryLabel)
                    .putNullable("tertiaryLabel", credential.tertiaryLabel)
                    .putNullable("permissions", credential.permissions)
                    .putNullable("rateLimitRemaining", credential.rateLimitRemaining)
                    .putNullable("rateLimitReset", credential.rateLimitReset)
                    .putNullable("lastMessage", credential.lastMessage)
            )
        }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(array.toString().toByteArray(StandardCharsets.UTF_8))
        val envelope = JSONObject()
            .put("version", 1)
            .put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .toString()

        var stream: java.io.FileOutputStream? = null
        try {
            stream = atomicVaultFile.startWrite()
            stream.write(envelope.toByteArray(StandardCharsets.UTF_8))
            atomicVaultFile.finishWrite(stream)
        } catch (error: Exception) {
            stream?.let { atomicVaultFile.failWrite(it) }
            throw error
        }
    }

    private fun JSONObject.putNullable(key: String, value: Any?): JSONObject {
        if (value == null) put(key, org.json.JSONObject.NULL) else put(key, value)
        return this
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
