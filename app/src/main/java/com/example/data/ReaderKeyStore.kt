package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.model.AiConfigState
import com.example.model.AiMode
import com.example.model.ApiProvider
import com.example.model.ConsumerAiApp
import com.example.model.HandoffFormat
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the reader's preferred consumer AI app (for 1-tap handoff with zero API key)
 * OR the reader's personal API key (BYOK) encrypted via Android Keystore.
 * Never holds or falls back to Angle owner credentials.
 */
interface ReaderCredentialStore {
  fun loadState(): AiConfigState
  fun readApiKey(): String?
  fun saveConsumerAppChoice(app: ConsumerAiApp): AiConfigState
  fun saveHandoffFormat(format: HandoffFormat): AiConfigState
  fun saveGeminiKeyAndConsent(apiKey: String, modelId: String): AiConfigState
  fun saveProviderKeyAndConsent(
    provider: ApiProvider,
    apiKey: String,
    modelId: String,
    customEndpointUrl: String = AiConfigState.DEFAULT_CUSTOM_ENDPOINT,
  ): AiConfigState
  fun updateModel(modelId: String): AiConfigState
  fun revokeAndWipe(): AiConfigState
}

/**
 * On-device encrypted storage backed by Android Keystore AES-256-GCM.
 * Plaintext API keys are never persisted or logged.
 */
class AndroidKeystoreCredentialStore(context: Context) : ReaderCredentialStore {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  override fun loadState(): AiConfigState {
    val consumerApp = runCatching {
      ConsumerAiApp.valueOf(prefs.getString(KEY_CONSUMER_APP, ConsumerAiApp.CHATGPT.name).orEmpty())
    }.getOrDefault(ConsumerAiApp.CHATGPT)

    val provider = runCatching {
      ApiProvider.valueOf(prefs.getString(KEY_API_PROVIDER, ApiProvider.GEMINI.name).orEmpty())
    }.getOrDefault(ApiProvider.GEMINI)

    val customEndpoint = prefs.getString(KEY_CUSTOM_ENDPOINT, AiConfigState.DEFAULT_CUSTOM_ENDPOINT)
      ?: AiConfigState.DEFAULT_CUSTOM_ENDPOINT

    val hasConsent = prefs.getBoolean(KEY_CONSENT, false)
    val cipherText = prefs.getString(KEY_CIPHERTEXT, null)
    val suffix = prefs.getString(KEY_SUFFIX_HINT, null)
    val modelId = prefs.getString(KEY_MODEL_ID, provider.defaultModel) ?: provider.defaultModel
    val timestamp = if (prefs.contains(KEY_CONSENT_TS)) prefs.getLong(KEY_CONSENT_TS, 0L) else null
    val savedMode = runCatching {
      AiMode.valueOf(prefs.getString(KEY_MODE, AiMode.MANUAL.name).orEmpty())
    }.getOrDefault(AiMode.MANUAL)

    val handoffFormat = runCatching {
      HandoffFormat.valueOf(prefs.getString(KEY_HANDOFF_FORMAT, HandoffFormat.READABLE.name).orEmpty())
    }.getOrDefault(HandoffFormat.READABLE)

    val hasKey = !cipherText.isNullOrBlank()
    return if (savedMode == AiMode.GEMINI_BYOK && hasConsent && hasKey) {
      AiConfigState(
        mode = AiMode.GEMINI_BYOK,
        selectedConsumerApp = consumerApp,
        handoffFormat = handoffFormat,
        apiProvider = provider,
        customEndpointUrl = customEndpoint,
        hasConsent = true,
        keySuffixHint = suffix,
        modelId = modelId,
        consentTimestampMs = timestamp,
      )
    } else {
      AiConfigState(
        mode = AiMode.MANUAL,
        selectedConsumerApp = consumerApp,
        handoffFormat = handoffFormat,
        apiProvider = provider,
        customEndpointUrl = customEndpoint,
        modelId = modelId,
      )
    }
  }

  override fun readApiKey(): String? {
    if (!prefs.getBoolean(KEY_CONSENT, false)) return null
    val encodedCipher = prefs.getString(KEY_CIPHERTEXT, null) ?: return null
    val encodedIv = prefs.getString(KEY_IV, null) ?: return null
    return try {
      val cipher = Cipher.getInstance(TRANSFORMATION)
      val iv = Base64.decode(encodedIv, Base64.NO_WRAP)
      cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
      val plainBytes = cipher.doFinal(Base64.decode(encodedCipher, Base64.NO_WRAP))
      String(plainBytes, Charsets.UTF_8).trim().ifEmpty { null }
    } catch (_: Exception) {
      null
    }
  }

  override fun saveConsumerAppChoice(app: ConsumerAiApp): AiConfigState {
    prefs.edit()
      .putString(KEY_MODE, AiMode.MANUAL.name)
      .putString(KEY_CONSUMER_APP, app.name)
      .apply()
    return loadState()
  }

  override fun saveHandoffFormat(format: HandoffFormat): AiConfigState {
    prefs.edit()
      .putString(KEY_HANDOFF_FORMAT, format.name)
      .apply()
    return loadState()
  }

  override fun saveGeminiKeyAndConsent(apiKey: String, modelId: String): AiConfigState {
    return saveProviderKeyAndConsent(ApiProvider.GEMINI, apiKey, modelId)
  }

  override fun saveProviderKeyAndConsent(
    provider: ApiProvider,
    apiKey: String,
    modelId: String,
    customEndpointUrl: String,
  ): AiConfigState {
    val trimmedKey = apiKey.trim()
    require(trimmedKey.isNotEmpty()) { "La clé API personnelle est vide." }
    val normalizedModel = modelId.trim().ifEmpty { provider.defaultModel }
    val normalizedEndpoint = customEndpointUrl.trim().ifEmpty { AiConfigState.DEFAULT_CUSTOM_ENDPOINT }
    val suffix = if (trimmedKey.length > 4) "…${trimmedKey.takeLast(4)}" else "…${trimmedKey.takeLast(2)}"
    val now = System.currentTimeMillis()

    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
    val encryptedBytes = cipher.doFinal(trimmedKey.toByteArray(Charsets.UTF_8))

    prefs.edit()
      .putString(KEY_MODE, AiMode.GEMINI_BYOK.name)
      .putString(KEY_API_PROVIDER, provider.name)
      .putString(KEY_CUSTOM_ENDPOINT, normalizedEndpoint)
      .putBoolean(KEY_CONSENT, true)
      .putString(KEY_CIPHERTEXT, Base64.encodeToString(encryptedBytes, Base64.NO_WRAP))
      .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
      .putString(KEY_SUFFIX_HINT, suffix)
      .putString(KEY_MODEL_ID, normalizedModel)
      .putLong(KEY_CONSENT_TS, now)
      .apply()

    return loadState()
  }

  override fun updateModel(modelId: String): AiConfigState {
    val current = loadState()
    if (!current.isApiReady || modelId.isBlank()) return current
    prefs.edit().putString(KEY_MODEL_ID, modelId.trim()).apply()
    return loadState()
  }

  override fun revokeAndWipe(): AiConfigState {
    prefs.edit()
      .putString(KEY_MODE, AiMode.MANUAL.name)
      .remove(KEY_CONSENT)
      .remove(KEY_CIPHERTEXT)
      .remove(KEY_IV)
      .remove(KEY_SUFFIX_HINT)
      .remove(KEY_CONSENT_TS)
      .remove(KEY_MODEL_ID)
      .apply()
    return loadState()
  }

  private fun getOrCreateSecretKey(): SecretKey {
    val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
    val spec = KeyGenParameterSpec.Builder(
      KEY_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    generator.init(spec)
    return generator.generateKey()
  }

  companion object {
    private const val PREFS_NAME = "angle_reader_ai_prefs"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "angle_reader_gemini_byok_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private const val KEY_MODE = "ai_mode"
    private const val KEY_CONSUMER_APP = "consumer_ai_app"
    private const val KEY_HANDOFF_FORMAT = "handoff_format"
    private const val KEY_API_PROVIDER = "api_provider"
    private const val KEY_CUSTOM_ENDPOINT = "custom_endpoint_url"
    private const val KEY_CONSENT = "has_consent"
    private const val KEY_CIPHERTEXT = "api_key_ciphertext"
    private const val KEY_IV = "api_key_iv"
    private const val KEY_SUFFIX_HINT = "api_key_suffix"
    private const val KEY_MODEL_ID = "gemini_model_id"
    private const val KEY_CONSENT_TS = "consent_timestamp"
  }
}
