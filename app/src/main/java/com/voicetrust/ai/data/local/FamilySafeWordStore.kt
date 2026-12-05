package com.voicetrust.ai.data.local

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.voicetrust.ai.data.security.EncryptedSafeWordPayload
import com.voicetrust.ai.data.security.SafeWordCipher
import com.voicetrust.ai.utils.AppResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.Arrays

private val Context.familySafeWordDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "voicetrust_safe_word"
)

/**
 * Non-sensitive UI summary of the optional Family Safe Word.
 * Plaintext is NEVER held in this state object so it cannot leak into logs, notifications,
 * accessibility dumps, or public screens.
 */
data class FamilySafeWordMetadata(
    val isEnabled: Boolean = false,
    val characterLength: Int = 0,
    val updatedAtEpochMs: Long? = null,
    val protectionSummary: String = "Not configured"
) {
    val maskedPreview: String
        get() = if (!isEnabled || characterLength <= 0) {
            "Not set"
        } else {
            "\u2022".repeat(characterLength.coerceIn(6, 14))
        }
}

/**
 * Pure validation & masking rules for the optional Family Safe Word.
 */
object FamilySafeWordValidator {
    const val MIN_LENGTH = 3
    const val MAX_LENGTH = 64

    fun validate(rawInput: String): String? {
        val trimmed = rawInput.trim()
        return when {
            trimmed.isEmpty() ->
                "Enter a short word or phrase that your family agrees on in person or via a trusted chat."
            trimmed.length < MIN_LENGTH ->
                "Use at least $MIN_LENGTH characters so the phrase is harder to guess."
            trimmed.length > MAX_LENGTH ->
                "Keep your safe phrase under $MAX_LENGTH characters so everyone can remember it easily."
            trimmed.any { it.isISOControl() } ->
                "Use standard letters, numbers, spaces, or punctuation without line breaks."
            else -> null
        }
    }

    fun maskDisplay(phraseLength: Int): String {
        if (phraseLength <= 0) return "Not set"
        return "\u2022".repeat(phraseLength.coerceIn(6, 14))
    }
}

interface FamilySafeWordStore {
    val metadata: Flow<FamilySafeWordMetadata>
    suspend fun savePhrase(rawPhrase: String, nowEpochMs: Long = System.currentTimeMillis()): AppResult<FamilySafeWordMetadata>
    suspend fun revealPhrase(): AppResult<String>
    suspend fun disableAndErase(): AppResult<Unit>
}

class DataStoreFamilySafeWordStore(
    private val context: Context,
    private val cipher: SafeWordCipher
) : FamilySafeWordStore {

    private object Keys {
        val ENABLED = booleanPreferencesKey("safe_word_enabled")
        val CIPHERTEXT_B64 = stringPreferencesKey("safe_word_ciphertext_b64")
        val IV_B64 = stringPreferencesKey("safe_word_iv_b64")
        val CHAR_LENGTH = intPreferencesKey("safe_word_char_length")
        val UPDATED_AT_MS = longPreferencesKey("safe_word_updated_at_ms")
    }

    override val metadata: Flow<FamilySafeWordMetadata> = context.familySafeWordDataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs ->
            val enabled = prefs[Keys.ENABLED] == true &&
                !prefs[Keys.CIPHERTEXT_B64].isNullOrBlank() &&
                !prefs[Keys.IV_B64].isNullOrBlank()
            FamilySafeWordMetadata(
                isEnabled = enabled,
                characterLength = if (enabled) (prefs[Keys.CHAR_LENGTH] ?: 8) else 0,
                updatedAtEpochMs = if (enabled) prefs[Keys.UPDATED_AT_MS] else null,
                protectionSummary = if (enabled) cipher.protectionDescription else "Not configured"
            )
        }

    override suspend fun savePhrase(
        rawPhrase: String,
        nowEpochMs: Long
    ): AppResult<FamilySafeWordMetadata> {
        val validationError = FamilySafeWordValidator.validate(rawPhrase)
        if (validationError != null) {
            return AppResult.Error(validationError)
        }

        val normalized = rawPhrase.trim()
        val chars = normalized.toCharArray()
        return try {
            val encrypted = cipher.encrypt(chars)
            val cipherB64 = Base64.encodeToString(encrypted.ciphertext, Base64.NO_WRAP)
            val ivB64 = Base64.encodeToString(encrypted.iv, Base64.NO_WRAP)

            context.familySafeWordDataStore.edit { prefs ->
                prefs[Keys.ENABLED] = true
                prefs[Keys.CIPHERTEXT_B64] = cipherB64
                prefs[Keys.IV_B64] = ivB64
                prefs[Keys.CHAR_LENGTH] = chars.size
                prefs[Keys.UPDATED_AT_MS] = nowEpochMs
            }

            AppResult.Success(
                FamilySafeWordMetadata(
                    isEnabled = true,
                    characterLength = chars.size,
                    updatedAtEpochMs = nowEpochMs,
                    protectionSummary = cipher.protectionDescription
                )
            )
        } catch (error: Exception) {
            AppResult.Error(
                message = error.message
                    ?: "Could not securely store your Family Safe Word on this device.",
                cause = error
            )
        } finally {
            Arrays.fill(chars, '\u0000')
        }
    }

    override suspend fun revealPhrase(): AppResult<String> {
        return try {
            val prefs = context.familySafeWordDataStore.data.first()
            val enabled = prefs[Keys.ENABLED] == true
            val cipherB64 = prefs[Keys.CIPHERTEXT_B64]
            val ivB64 = prefs[Keys.IV_B64]
            if (!enabled || cipherB64.isNullOrBlank() || ivB64.isNullOrBlank()) {
                return AppResult.Error("No Family Safe Word is currently enabled.")
            }

            val payload = EncryptedSafeWordPayload(
                ciphertext = Base64.decode(cipherB64, Base64.NO_WRAP),
                iv = Base64.decode(ivB64, Base64.NO_WRAP)
            )
            val plainChars = cipher.decrypt(payload)
            try {
                AppResult.Success(String(plainChars))
            } finally {
                Arrays.fill(plainChars, '\u0000')
            }
        } catch (error: Exception) {
            AppResult.Error(
                message = error.message
                    ?: "Could not decrypt the stored Family Safe Word. Try replacing or disabling it.",
                cause = error
            )
        }
    }

    override suspend fun disableAndErase(): AppResult<Unit> {
        return try {
            context.familySafeWordDataStore.edit { prefs ->
                prefs.clear()
            }
            cipher.deleteKeyMaterial()
            AppResult.Success(Unit)
        } catch (error: Exception) {
            AppResult.Error(
                message = "Could not erase the saved Family Safe Word cleanly. Please retry.",
                cause = error
            )
        }
    }
}
