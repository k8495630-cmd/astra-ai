package com.astra.ai.tools

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.astra.ai.network.AiKeys

/**
 * User ki apni (free) AI keys sirf phone par, encrypted SharedPreferences me.
 * APK me koi key hardcoded nahi hai. Keys na hon to Tools chat Astra backend use karta hai.
 */
class AiKeyStore(context: Context) {
    private val prefs: SharedPreferences = try {
        EncryptedSharedPreferences.create(
            "astra_ai_keys_secure",
            MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC),
            context,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Exception) {
        // Keystore problem wale devices par private prefs (allowBackup=false hai)
        context.getSharedPreferences("astra_ai_keys", Context.MODE_PRIVATE)
    }

    fun load(): AiKeys = AiKeys(
        geminiKey = prefs.getString(K_GEMINI, "").orEmpty(),
        groqKey = prefs.getString(K_GROQ, "").orEmpty(),
        mistralKey = prefs.getString(K_MISTRAL, "").orEmpty(),
        githubToken = prefs.getString(K_GITHUB, "").orEmpty(),
        geminiModel = prefs.getString(K_GEMINI_MODEL, "").orEmpty().ifBlank { AiKeys.DEFAULT_GEMINI_MODEL }
    )

    fun githubUser(): String = prefs.getString(K_GITHUB_USER, "").orEmpty()

    fun save(keys: AiKeys, githubUser: String) {
        prefs.edit()
            .putString(K_GEMINI, keys.geminiKey.trim())
            .putString(K_GROQ, keys.groqKey.trim())
            .putString(K_MISTRAL, keys.mistralKey.trim())
            .putString(K_GITHUB, keys.githubToken.trim())
            .putString(K_GEMINI_MODEL, keys.geminiModel.trim())
            .putString(K_GITHUB_USER, githubUser.trim())
            .apply()
    }

    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val K_GEMINI = "gemini_key"
        const val K_GROQ = "groq_key"
        const val K_MISTRAL = "mistral_key"
        const val K_GITHUB = "github_token"
        const val K_GEMINI_MODEL = "gemini_model"
        const val K_GITHUB_USER = "github_user"
    }
}
