package com.example.model

import androidx.annotation.DrawableRes

enum class AngleTab(val labelResName: String, val label: String) {
  HEADLINES("tab_headlines", "À la une"),
  UNDERREPORTED("tab_underreported", "Peu relayés"),
  FAVORITES("tab_favorites", "Favoris"),
  FOR_YOU("tab_for_you", "Pour toi"),
}

data class CountryEdition(
  val code: String,
  val flag: String,
  val name: String,
  val region: String,
)

data class ReadingLanguage(
  val code: String,
  val nativeName: String,
  val shortLabel: String,
)

data class MediaLink(
  val name: String,
  val url: String,
  val outletType: String,
)

data class NewsCluster(
  val id: String,
  val title: String,
  val category: String,
  val dateIso: String,
  val dateLabel: String,
  val editionCode: String,
  val isUnderreported: Boolean,
  val isForYou: Boolean,
  @DrawableRes val imageRes: Int,
  val imageCredit: String,
  val summary: String,
  val sourceCount: Int,
  val mediaLinks: List<MediaLink>,
  val titlesByLang: Map<String, String> = emptyMap(),
  val summariesByLang: Map<String, String> = emptyMap(),
) {
  fun displayTitle(langCode: String): String = titlesByLang[langCode] ?: title
  fun displaySummary(langCode: String): String = summariesByLang[langCode] ?: summary
}

// --- JSON V1 Dossier schema (compatible with Angle's existing V1 importer) ---

data class DossierSection(
  val heading: String,
  val paragraphs: List<String>,
)

data class DossierDifference(
  val source: String,
  val text: String,
)

data class DossierSource(
  val name: String,
  val url: String,
)

data class VerifiedSourceDetail(
  val name: String,
  val url: String,
  val confirms: String,
  val isRetrievedByTool: Boolean = false,
)

data class InaccessibleSource(
  val name: String,
  val url: String,
  val reason: String,
)

data class DeepDiveDossier(
  val version: Int,
  val title: String,
  val intro: String,
  val sections: List<DossierSection>,
  val differences: List<DossierDifference>,
  val sources: List<DossierSource>,
  val verifiedSources: List<VerifiedSourceDetail> = emptyList(),
  val inaccessibleSources: List<InaccessibleSource> = emptyList(),
  val uncertainties: List<String> = emptyList(),
  val sourceCountNote: String? = null,
  val groundingRetrievedUrls: List<String> = emptyList(),
) {
  val accessibleSourceCount: Int
    get() {
      val urls = mutableSetOf<String>()
      if (verifiedSources.isNotEmpty()) {
        verifiedSources.forEach { if (it.url.isNotBlank()) urls += it.url.lowercase() }
      } else {
        sources.forEach { if (it.url.isNotBlank()) urls += it.url.lowercase() }
      }
      return urls.size
    }

  val hasFewerThanThreeSources: Boolean
    get() = accessibleSourceCount < 3
}

// --- Reader's own AI account choices (Consumer Handoff OR BYOK API) ---

enum class AiMode {
  /** One-tap launch into the reader's regular AI account (ChatGPT, Perplexity, Claude, Gemini, Share). */
  MANUAL,

  /** Zero-leaving automatic in-app dossier using the reader's own API key (BYOK). */
  GEMINI_BYOK,
}

enum class ConsumerAiApp(
  val displayName: String,
  val shortName: String,
  val prefillHint: String,
  val supportsPrefillUrl: Boolean,
) {
  CHATGPT(
    displayName = "ChatGPT",
    shortName = "ChatGPT",
    prefillHint = "Ouvre ChatGPT avec la consigne pré-remplie (recherche web activée) et copiée.",
    supportsPrefillUrl = true,
  ),
  PERPLEXITY(
    displayName = "Perplexity",
    shortName = "Perplexity",
    prefillHint = "Ouvre Perplexity et lance directement la recherche avec vos sources.",
    supportsPrefillUrl = true,
  ),
  CLAUDE(
    displayName = "Claude",
    shortName = "Claude",
    prefillHint = "Ouvre Claude avec la consigne pré-remplie dans la zone de saisie.",
    supportsPrefillUrl = true,
  ),
  GEMINI(
    displayName = "Gemini (app / web)",
    shortName = "Gemini",
    prefillHint = "Copie la consigne et ouvre Gemini (Google ne supporte pas le pré-remplissage URL sans extension).",
    supportsPrefillUrl = false,
  ),
  ANDROID_SHARE(
    displayName = "Autre IA installée (Partage Android)",
    shortName = "Autre IA",
    prefillHint = "Ouvre le menu de partage Android vers l’application IA de votre choix.",
    supportsPrefillUrl = false,
  ),
}

enum class ApiProvider(
  val displayName: String,
  val defaultModel: String,
  val keyLabel: String,
  val keyPlaceholder: String,
  val supportsBuiltInWebSearch: Boolean,
) {
  GEMINI(
    displayName = "Gemini API (Google AI Studio)",
    defaultModel = "",
    keyLabel = "Clé API Gemini (Google AI Studio)",
    keyPlaceholder = "AIza…",
    supportsBuiltInWebSearch = true,
  ),
  OPENAI(
    displayName = "OpenAI API (ChatGPT)",
    defaultModel = "",
    keyLabel = "Clé API OpenAI (platform.openai.com)",
    keyPlaceholder = "sk-…",
    supportsBuiltInWebSearch = true,
  ),
  ANTHROPIC(
    displayName = "Anthropic API (Claude)",
    defaultModel = "claude-sonnet-4-20250514",
    keyLabel = "Clé API Anthropic (console.anthropic.com)",
    keyPlaceholder = "sk-ant-…",
    supportsBuiltInWebSearch = true,
  ),
  CUSTOM_OPENAI(
    displayName = "API compatible OpenAI (Perplexity, Mistral, OpenRouter…)",
    defaultModel = "sonar-pro",
    keyLabel = "Clé API de votre fournisseur",
    keyPlaceholder = "pplx-… / sk-…",
    supportsBuiltInWebSearch = false,
  );

  val supportsModelDiscovery: Boolean
    get() = this == OPENAI || this == GEMINI

  val apiKeyUrl: String?
    get() = when (this) {
      OPENAI -> "https://platform.openai.com/api-keys"
      GEMINI -> "https://aistudio.google.com/apikey"
      ANTHROPIC -> "https://platform.claude.com/keys/api-keys"
      CUSTOM_OPENAI -> null
    }
}

enum class HandoffFormat(val shortLabel: String) {
  READABLE("Article lisible"),
  JSON_V1("JSON V1 (importer)"),
}

data class AiConfigState(
  val mode: AiMode = AiMode.MANUAL,
  val selectedConsumerApp: ConsumerAiApp = ConsumerAiApp.CHATGPT,
  val handoffFormat: HandoffFormat = HandoffFormat.READABLE,
  val apiProvider: ApiProvider = ApiProvider.GEMINI,
  val customEndpointUrl: String = DEFAULT_CUSTOM_ENDPOINT,
  val hasConsent: Boolean = false,
  val keySuffixHint: String? = null,
  val modelId: String = DEFAULT_GEMINI_MODEL,
  val consentTimestampMs: Long? = null,
) {
  val isApiReady: Boolean
    get() = mode == AiMode.GEMINI_BYOK && hasConsent && !keySuffixHint.isNullOrBlank()

  /** Backwards-compatible alias used in UI and tests. */
  val isGeminiReady: Boolean
    get() = isApiReady

  val activeShortLabel: String
    get() = if (isApiReady) {
      when (apiProvider) {
        ApiProvider.GEMINI -> "Gemini API"
        ApiProvider.OPENAI -> "OpenAI API"
        ApiProvider.ANTHROPIC -> "Claude API"
        ApiProvider.CUSTOM_OPENAI -> "API perso"
      }
    } else {
      selectedConsumerApp.shortName
    }

  companion object {
    const val DEFAULT_GEMINI_MODEL = ""
    const val DEFAULT_CUSTOM_ENDPOINT = "https://api.perplexity.ai/chat/completions"
  }
}

data class HandoffLaunchEvent(
  val id: Long,
  val storyId: String,
  val app: ConsumerAiApp,
  val promptText: String,
  val targetUrl: String?,
  val usedFallbackCopyOnly: Boolean,
)

data class PendingClipboardDossier(
  val dossier: DeepDiveDossier,
  val rawHash: Int,
)

enum class DeepDiveErrorKind {
  QUOTA_EXHAUSTED,
  INVALID_KEY,
  NETWORK,
  PARSE_ERROR,
  NOT_CONFIGURED,
}

sealed interface DeepDiveUiState {
  data object Idle : DeepDiveUiState

  data class ManualPanelOpen(
    val promptText: String,
    val promptCopied: Boolean = false,
    val launchedApp: ConsumerAiApp? = null,
    val launchNotice: String? = null,
    val jsonInput: String = "",
    val parseError: String? = null,
  ) : DeepDiveUiState

  data class Loading(val stage: String) : DeepDiveUiState

  data class Success(
    val dossier: DeepDiveDossier,
    val originLabel: String,
    val promptText: String,
  ) : DeepDiveUiState

  data class Error(
    val kind: DeepDiveErrorKind,
    val title: String,
    val message: String,
    val promptText: String,
    val technicalHint: String? = null,
  ) : DeepDiveUiState
}
