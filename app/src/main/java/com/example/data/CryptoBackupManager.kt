package com.example.data

import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object CryptoBackupManager {
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val ITERATIONS = 10_000
    private const val KEY_BITS = 256

    fun encryptJson(plainJson: String, gmailOrPassphrase: String): String {
        val salt = ByteArray(SALT_LEN).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(gmailOrPassphrase.trim().lowercase(), salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        val envelope = JSONObject().apply {
            put("app", "AlAmirPro")
            put("alg", "AES-256-GCM")
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("data", Base64.encodeToString(cipherBytes, Base64.NO_WRAP))
            put("createdAt", System.currentTimeMillis())
        }
        return envelope.toString()
    }

    fun decryptJson(encryptedEnvelope: String, gmailOrPassphrase: String): String {
        val obj = JSONObject(encryptedEnvelope)
        if (obj.optString("app") != "AlAmirPro") {
            throw IllegalArgumentException("ملف النسخة الاحتياطية غير صالح لهذا النظام")
        }
        val salt = Base64.decode(obj.getString("salt"), Base64.DEFAULT)
        val iv = Base64.decode(obj.getString("iv"), Base64.DEFAULT)
        val data = Base64.decode(obj.getString("data"), Base64.DEFAULT)
        val key = deriveKey(gmailOrPassphrase.trim().lowercase(), salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        val plainBytes = cipher.doFinal(data)
        return String(plainBytes, Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val secretInput = "AlAmirPro::$passphrase".toCharArray()
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(secretInput, salt, ITERATIONS, KEY_BITS)
        val tmp = factory.generateSecret(spec)
        return SecretKeySpec(tmp.encoded, "AES")
    }
}
