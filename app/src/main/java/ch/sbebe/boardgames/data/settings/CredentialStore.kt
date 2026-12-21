package ch.sbebe.boardgames.data.settings

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Device-local API credentials. The legacy file is only opened on upgrade.
 * A failed migration leaves the existing file intact for a later retry.
 */
@Suppress("DEPRECATION")
internal class CredentialStore(context: Context, names: List<String>) {
    private val prefs = context.getSharedPreferences("vault_credentials", Context.MODE_PRIVATE)
    private val key by lazy {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.getKey(ALIAS, null) as? SecretKey ?: KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore"
        ).apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setKeySize(256)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
        }.generateKey()
    }
    private val values = mutableMapOf<String, String>()
    var unavailable = false
        private set

    init {
        try {
            for (name in names) {
                prefs.getString(name, null)?.let { values[name] = decrypt(name, it) }
            }
            if (context.getSharedPreferences(LEGACY, Context.MODE_PRIVATE).all.isNotEmpty()) {
                val old = EncryptedSharedPreferences.create(
                    context, LEGACY, MasterKey.Builder(context)
                        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
                val imported = names.mapNotNull { name -> old.getString(name, null)?.let { name to it } }.toMap()
                for ((name, value) in imported) values.putIfAbsent(name, value)
                val editor = prefs.edit()
                for ((name, value) in values) editor.putString(name, encrypt(name, value))
                check(editor.commit())
                check(values.all { (name, value) -> decrypt(name, checkNotNull(prefs.getString(name, null))) == value })
                check(context.deleteSharedPreferences(LEGACY))
            }
        } catch (_: Exception) {
            unavailable = true
        }
    }

    @Synchronized
    fun get(name: String) = values[name]

    @Synchronized
    fun set(name: String, value: String?): Boolean {
        if (unavailable) return false
        return runCatching {
            val trimmed = value?.trim()?.takeIf { it.isNotEmpty() }
            val editor = prefs.edit()
            if (trimmed == null) editor.remove(name) else editor.putString(name, encrypt(name, trimmed))
            check(editor.commit())
            if (trimmed == null) values.remove(name) else values[name] = trimmed
            true
        }.getOrDefault(false)
    }

    private fun encrypt(name: String, value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(name.toByteArray())
        check(cipher.iv.size == IV_SIZE)
        return Base64.encodeToString(cipher.iv + cipher.doFinal(value.toByteArray()), Base64.NO_WRAP)
    }

    private fun decrypt(name: String, value: String): String {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, IV_SIZE))
        cipher.updateAAD(name.toByteArray())
        return cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE).decodeToString()
    }

    private companion object {
        const val ALIAS = "game_vault_credentials_v1"
        const val LEGACY = "secure_settings"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }
}
