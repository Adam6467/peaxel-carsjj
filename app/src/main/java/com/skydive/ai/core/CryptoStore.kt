package com.skydive.ai.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM encrypted vault for API keys & tool secrets.
 * Avoids deprecated Jetpack security-crypto while maintaining strong encryption at rest.
 */
class CryptoStore(private val context: Context) {

    private val keyAlias = "skydive_vault_master_key_v1"
    private val vaultFile = File(context.filesDir, "vault_secrets.enc")

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(keyAlias, null)
        if (existing is SecretKey) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    @Synchronized
    private fun loadMap(): MutableMap<String, String> {
        if (!vaultFile.exists()) return mutableMapOf()
        return runCatching {
            val raw = vaultFile.readBytes()
            if (raw.size < 13) return mutableMapOf()
            val ivLen = raw[0].toInt() and 0xFF
            val iv = raw.copyOfRange(1, 1 + ivLen)
            val cipherText = raw.copyOfRange(1 + ivLen, raw.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            val plain = cipher.doFinal(cipherText).toString(Charsets.UTF_8)
            val json = JSONObject(plain)
            val map = mutableMapOf<String, String>()
            json.keys().forEach { k -> map[k] = json.getString(k) }
            map
        }.getOrDefault(mutableMapOf())
    }

    @Synchronized
    private fun saveMap(map: Map<String, String>) {
        val json = JSONObject()
        map.forEach { (k, v) -> json.put(k, v) }
        val plain = json.toString().toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plain)
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        val tmp = File(context.filesDir, "vault_secrets.enc.tmp")
        tmp.writeBytes(combined)
        tmp.renameTo(vaultFile)
    }

    fun putSecret(key: String, value: String) {
        val map = loadMap()
        if (value.isBlank()) map.remove(key) else map[key] = value.trim()
        saveMap(map)
    }

    fun getSecret(key: String): String? = loadMap()[key]

    fun hasSecret(key: String): Boolean = !loadMap()[key].isNullOrBlank()

    fun deleteSecret(key: String) {
        val map = loadMap()
        if (map.remove(key) != null) saveMap(map)
    }

    fun maskSecret(key: String): String {
        val v = getSecret(key) ?: return ""
        if (v.length <= 8) return "••••••••"
        return "${v.take(4)}••••${v.takeLast(4)}"
    }

    fun allSecretKeys(): Set<String> = loadMap().keys.toSet()

    fun providerKeyId(providerId: String): String = "provider_$providerId"

    fun toolSecretId(toolId: String): String = "tool_$toolId"
}
