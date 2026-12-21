package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AngleSampleCatalog
import com.example.data.ConsumerAiLauncher
import com.example.data.DeepDivePromptBuilder
import com.example.data.DeepDiveResearchEngine
import com.example.data.DossierJsonParser
import com.example.data.MultiProviderByokResearchClient
import com.example.data.MultiProviderResearchEngine
import com.example.data.HttpProviderModelCatalog
import com.example.data.ModelCatalogResult
import com.example.data.ProviderModelCatalog
import com.example.data.ReaderCredentialStore
import com.example.data.ResearchResult
import com.example.model.AiConfigState
import com.example.model.AngleTab
import com.example.model.ApiProvider
import com.example.model.ConsumerAiApp
import com.example.model.CountryEdition
import com.example.model.DeepDiveUiState
import com.example.model.HandoffFormat
import com.example.model.HandoffLaunchEvent
import com.example.model.NewsCluster
import com.example.model.PendingClipboardDossier
import com.example.model.ReadingLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AngleUiState(
  val selectedTab: AngleTab = AngleTab.HEADLINES,
  val selectedCountry: CountryEdition = AngleSampleCatalog.countryByCode("FR"),
  val selectedLanguage: ReadingLanguage = AngleSampleCatalog.languageByCode("fr"),
  val stories: List<NewsCluster> = AngleSampleCatalog.stories,
  val favoriteIds: Set<String> = emptySet(),
  val openStoryId: String? = null,
  val aiConfig: AiConfigState = AiConfigState(),
  val deepDiveByStoryId: Map<String, DeepDiveUiState> = emptyMap(),
  val pendingLaunchEvent: HandoffLaunchEvent? = null,
  val pendingClipboardDossier: PendingClipboardDossier? = null,
  val dismissedClipboardHash: Int? = null,
  val filterBySelectedCountry: Boolean = false,
  val showCountryPicker: Boolean = false,
  val showLanguagePicker: Boolean = false,
  val showMyAiSheet: Boolean = false,
  val aiConfigError: String? = null,
) {
  val openStory: NewsCluster?
    get() = openStoryId?.let { id -> stories.firstOrNull { it.id == id } }

  val currentDeepDiveState: DeepDiveUiState
    get() = openStoryId?.let { deepDiveByStoryId[it] } ?: DeepDiveUiState.Idle

  val visibleStories: List<NewsCluster>
    get() {
      val byTab = when (selectedTab) {
        AngleTab.HEADLINES -> stories
        AngleTab.UNDERREPORTED -> stories.filter { it.isUnderreported }
        AngleTab.FAVORITES -> stories.filter { it.id in favoriteIds }
        AngleTab.FOR_YOU -> stories.filter { it.isForYou }
      }
      return if (filterBySelectedCountry && selectedTab != AngleTab.FAVORITES) {
        val exact = byTab.filter { it.editionCode == selectedCountry.code }
        exact.ifEmpty { byTab }
      } else {
        byTab
      }
    }
}

class AngleViewModel(
  private val credentialStore: ReaderCredentialStore,
  private val researchEngine: DeepDiveResearchEngine,
  private val modelCatalog: ProviderModelCatalog = HttpProviderModelCatalog(),
) : ViewModel() {

  private val _uiState = MutableStateFlow(
    AngleUiState(aiConfig = credentialStore.loadState())
  )
  val uiState: StateFlow<AngleUiState> = _uiState.asStateFlow()

  private var nextEventId = 1L

  fun selectTab(tab: AngleTab) {
    _uiState.update { it.copy(selectedTab = tab, openStoryId = null) }
  }

  fun openStory(storyId: String) {
    _uiState.update { it.copy(openStoryId = storyId) }
  }

  fun closeStory() {
    _uiState.update { it.copy(openStoryId = null) }
  }

  fun toggleFavorite(storyId: String) {
    _uiState.update { state ->
      val updated = if (storyId in state.favoriteIds) {
        state.favoriteIds - storyId
      } else {
        state.favoriteIds + storyId
      }
      state.copy(favoriteIds = updated)
    }
  }

  fun toggleCountryFilter() {
    _uiState.update { it.copy(filterBySelectedCountry = !it.filterBySelectedCountry) }
  }

  fun setShowCountryPicker(visible: Boolean) {
    _uiState.update { it.copy(showCountryPicker = visible) }
  }

  fun selectCountry(country: CountryEdition) {
    _uiState.update {
      it.copy(
        selectedCountry = country,
        showCountryPicker = false,
      )
    }
  }

  fun setShowLanguagePicker(visible: Boolean) {
    _uiState.update { it.copy(showLanguagePicker = visible) }
  }

  fun selectLanguage(language: ReadingLanguage) {
    _uiState.update {
      it.copy(
        selectedLanguage = language,
        showLanguagePicker = false,
      )
    }
  }

  fun setShowMyAiSheet(visible: Boolean) {
    _uiState.update { it.copy(showMyAiSheet = visible, aiConfigError = null) }
  }

  fun selectConsumerAiApp(app: ConsumerAiApp) {
    val updated = credentialStore.saveConsumerAppChoice(app)
    _uiState.update {
      it.copy(
        aiConfig = updated,
        aiConfigError = null,
      )
    }
  }

  fun selectHandoffFormat(format: HandoffFormat) {
    val updated = credentialStore.saveHandoffFormat(format)
    _uiState.update { it.copy(aiConfig = updated) }
  }

  fun saveGeminiKeyWithConsent(apiKey: String, consentChecked: Boolean, modelId: String) {
    saveProviderKeyWithConsent(
      provider = ApiProvider.GEMINI,
      apiKey = apiKey,
      consentChecked = consentChecked,
      modelId = modelId,
      customEndpointUrl = AiConfigState.DEFAULT_CUSTOM_ENDPOINT,
    )
  }

  fun saveProviderKeyWithConsent(
    provider: ApiProvider,
    apiKey: String,
    consentChecked: Boolean,
    modelId: String,
    customEndpointUrl: String,
  ) {
    if (!consentChecked) {
      _uiState.update {
        it.copy(aiConfigError = "Cochez la case d’accord explicite pour utiliser votre propre clé API.")
      }
      return
    }
    if (apiKey.trim().length < 10) {
      _uiState.update {
        it.copy(aiConfigError = "Saisissez une clé API valide provenant de votre compte ${provider.displayName}.")
      }
      return
    }
    if (!isValidModelId(provider, normalizeModelId(provider, modelId))) {
      _uiState.update { it.copy(aiConfigError = "Choisissez un modèle ou saisissez son identifiant API exact.") }
      return
    }
    if (provider == ApiProvider.CUSTOM_OPENAI) {
      val safeUrl = DossierJsonParser.sanitizeHttpUrl(customEndpointUrl)
      if (safeUrl == null || !safeUrl.startsWith("https://", ignoreCase = true)) {
        _uiState.update {
          it.copy(aiConfigError = "Saisissez une URL HTTPS valide pour l’API compatible OpenAI.")
        }
        return
      }
    }
    val updated = credentialStore.saveProviderKeyAndConsent(
      provider = provider,
      apiKey = apiKey,
      modelId = normalizeModelId(provider, modelId),
      customEndpointUrl = customEndpointUrl,
    )
    _uiState.update {
      it.copy(
        aiConfig = updated,
        aiConfigError = null,
        showMyAiSheet = false,
      )
    }
  }

  suspend fun listApiModels(provider: ApiProvider, draftKey: String?, consentChecked: Boolean): ModelCatalogResult {
    val saved = _uiState.value.aiConfig
    val key = if (draftKey == null) {
      if (saved.isApiReady && saved.apiProvider == provider) credentialStore.readApiKey() else null
    } else if (consentChecked) draftKey.trim() else null
    if (key.isNullOrBlank()) {
      return ModelCatalogResult.Unavailable("Une clé API et votre accord sont nécessaires.")
    }
    return modelCatalog.list(provider, key)
  }

  fun changeSavedApiModel(modelId: String) {
    val config = _uiState.value.aiConfig
    if (!config.isApiReady) return
    val normalized = normalizeModelId(config.apiProvider, modelId)
    if (!isValidModelId(config.apiProvider, normalized)) {
      _uiState.update { it.copy(aiConfigError = "Saisissez un identifiant de modèle API valide.") }
      return
    }
    val updated = credentialStore.updateModel(normalized)
    _uiState.update { it.copy(aiConfig = updated, aiConfigError = null) }
  }

  private fun normalizeModelId(provider: ApiProvider, modelId: String): String =
    if (provider == ApiProvider.GEMINI) modelId.trim().removePrefix("models/") else modelId.trim()

  private fun isValidModelId(provider: ApiProvider, modelId: String): Boolean =
    (if (provider == ApiProvider.GEMINI) Regex("[a-zA-Z0-9._-]{1,180}")
    else Regex("[a-zA-Z0-9._:/-]{1,180}")).matches(modelId)

  fun revokeAiConsentAndKey() {
    val cleared = credentialStore.revokeAndWipe()
    _uiState.update { state ->
      state.copy(
        aiConfig = cleared,
        aiConfigError = null,
      )
    }
  }

  /**
   * Main single-tap action on "Approfondir":
   * - If the reader configured their own API key (Gemini, OpenAI, Claude, Custom), fetches
   *   the dossier directly inside Angle right below the synthesis.
   * - Otherwise, immediately copies the prompt AND launches the reader's chosen consumer AI
   *   account (ChatGPT, Perplexity, Claude, Gemini, or any Android AI app via Share sheet).
   */
  fun onDeepDiveClicked(story: NewsCluster) {
    val state = _uiState.value
    val apiKey = if (state.aiConfig.isApiReady) credentialStore.readApiKey() else null
    if (apiKey.isNullOrBlank()) {
      val handoffPrompt = buildPromptForHandoff(story, state.selectedLanguage, state.aiConfig.handoffFormat)
      launchConsumerAiHandoff(story, state.aiConfig.selectedConsumerApp, handoffPrompt)
      return
    }

    val prompt = DeepDivePromptBuilder.buildPrompt(
      story = story,
      edition = AngleSampleCatalog.countryByCode(story.editionCode),
      readingLanguage = state.selectedLanguage,
    )

    setDeepDiveState(
      story.id,
      DeepDiveUiState.Loading(stage = "Recherche de sources indépendantes via ${state.aiConfig.activeShortLabel}…"),
    )

    val provider = state.aiConfig.apiProvider
    val modelId = state.aiConfig.modelId
    val customEndpoint = state.aiConfig.customEndpointUrl
    viewModelScope.launch {
      val result = if (researchEngine is MultiProviderResearchEngine) {
        researchEngine.runWithProvider(
          provider = provider,
          apiKey = apiKey,
          modelId = modelId,
          customEndpointUrl = customEndpoint,
          prompt = prompt,
          onStageChanged = { stage ->
            setDeepDiveState(story.id, DeepDiveUiState.Loading(stage = stage))
          },
        )
      } else {
        researchEngine.runDeepDive(
          apiKey = apiKey,
          modelId = modelId,
          prompt = prompt,
          onStageChanged = { stage ->
            setDeepDiveState(story.id, DeepDiveUiState.Loading(stage = stage))
          },
        )
      }

      when (result) {
        is ResearchResult.Success -> {
          setDeepDiveState(
            story.id,
            DeepDiveUiState.Success(
              dossier = result.dossier,
              originLabel = "${state.aiConfig.activeShortLabel} personnelle ($modelId)",
              promptText = prompt,
            ),
          )
        }
        is ResearchResult.Failure -> {
          setDeepDiveState(
            story.id,
            DeepDiveUiState.Error(
              kind = result.kind,
              title = result.title,
              message = result.message,
              promptText = prompt,
              technicalHint = result.technicalHint,
            ),
          )
        }
      }
    }
  }

  /** Launches the reader's selected consumer AI account immediately with the structured prompt. */
  fun launchConsumerAiHandoff(
    story: NewsCluster,
    app: ConsumerAiApp = _uiState.value.aiConfig.selectedConsumerApp,
    providedPrompt: String? = null,
  ) {
    val state = _uiState.value
    val prompt = providedPrompt ?: buildPromptForHandoff(story, state.selectedLanguage, state.aiConfig.handoffFormat)
    val built = ConsumerAiLauncher.buildTarget(app, prompt)
    val event = HandoffLaunchEvent(
      id = nextEventId++,
      storyId = story.id,
      app = app,
      promptText = prompt,
      targetUrl = built.url,
      usedFallbackCopyOnly = built.usedFallbackCopyOnly,
    )
    setDeepDiveState(
      story.id,
      DeepDiveUiState.ManualPanelOpen(
        promptText = prompt,
        promptCopied = true,
        launchedApp = app,
        launchNotice = built.statusMessage,
      ),
    )
    _uiState.update { it.copy(pendingLaunchEvent = event) }
  }

  fun consumeLaunchEvent() {
    _uiState.update { it.copy(pendingLaunchEvent = null) }
  }

  fun openManualModeForStory(story: NewsCluster) {
    val state = _uiState.value
    val existingPrompt = when (val current = state.deepDiveByStoryId[story.id]) {
      is DeepDiveUiState.Error -> current.promptText
      is DeepDiveUiState.Success -> current.promptText
      is DeepDiveUiState.ManualPanelOpen -> current.promptText
      else -> DeepDivePromptBuilder.buildPrompt(
        story = story,
        edition = AngleSampleCatalog.countryByCode(story.editionCode),
        readingLanguage = state.selectedLanguage,
      )
    }
    setDeepDiveState(story.id, DeepDiveUiState.ManualPanelOpen(promptText = existingPrompt))
  }

  fun markPromptCopied(storyId: String) {
    val current = _uiState.value.deepDiveByStoryId[storyId] as? DeepDiveUiState.ManualPanelOpen ?: return
    setDeepDiveState(storyId, current.copy(promptCopied = true))
  }

  fun updateManualJsonInput(storyId: String, json: String) {
    val current = _uiState.value.deepDiveByStoryId[storyId] as? DeepDiveUiState.ManualPanelOpen ?: return
    setDeepDiveState(storyId, current.copy(jsonInput = json, parseError = null))
  }

  fun importManualJson(story: NewsCluster) {
    val current = _uiState.value.deepDiveByStoryId[story.id] as? DeepDiveUiState.ManualPanelOpen ?: return
    when (val parsed = DossierJsonParser.parse(current.jsonInput)) {
      is DossierJsonParser.ParseResult.Success -> {
        setDeepDiveState(
          story.id,
          DeepDiveUiState.Success(
            dossier = parsed.dossier,
            originLabel = "Dossier JSON V1 importé manuellement",
            promptText = current.promptText,
          ),
        )
      }
      is DossierJsonParser.ParseResult.Failure -> {
        setDeepDiveState(
          story.id,
          current.copy(parseError = parsed.reason),
        )
      }
    }
  }

  /**
   * Called on ON_RESUME when the reader switches back from ChatGPT/Claude/Perplexity/Gemini.
   * Silently detects whether the clipboard holds a valid Angle JSON V1 dossier and offers
   * a 1-tap banner to display it right below the synthesis without manual pasting.
   */
  fun inspectClipboardForDossier(rawClipboard: String?) {
    if (rawClipboard.isNullOrBlank()) {
      _uiState.update { it.copy(pendingClipboardDossier = null) }
      return
    }
    val openId = _uiState.value.openStoryId ?: return
    // Quick pre-check to avoid parsing arbitrary non-JSON text
    if (!rawClipboard.contains("{") || !rawClipboard.contains("\"sections\"")) return
    val hash = rawClipboard.hashCode()
    if (hash == _uiState.value.dismissedClipboardHash) return

    val parsed = DossierJsonParser.parse(rawClipboard)
    if (parsed is DossierJsonParser.ParseResult.Success) {
      val current = _uiState.value.deepDiveByStoryId[openId]
      val alreadyDisplayed = current is DeepDiveUiState.Success && current.dossier.title == parsed.dossier.title
      if (!alreadyDisplayed) {
        _uiState.update {
          it.copy(
            pendingClipboardDossier = PendingClipboardDossier(
              dossier = parsed.dossier,
              rawHash = hash,
            )
          )
        }
      }
    }
  }

  fun importPendingClipboardDossier(story: NewsCluster) {
    val pending = _uiState.value.pendingClipboardDossier ?: return
    val existingPrompt = (_uiState.value.deepDiveByStoryId[story.id] as? DeepDiveUiState.ManualPanelOpen)?.promptText
      ?: DeepDivePromptBuilder.buildPrompt(
        story = story,
        edition = AngleSampleCatalog.countryByCode(story.editionCode),
        readingLanguage = _uiState.value.selectedLanguage,
      )
    val origin = if (_uiState.value.aiConfig.isApiReady) {
      "Dossier JSON V1 détecté (presse-papiers)"
    } else {
      "Dossier importé depuis ${_uiState.value.aiConfig.selectedConsumerApp.displayName}"
    }
    setDeepDiveState(
      story.id,
      DeepDiveUiState.Success(
        dossier = pending.dossier,
        originLabel = origin,
        promptText = existingPrompt,
      ),
    )
    _uiState.update {
      it.copy(
        pendingClipboardDossier = null,
        dismissedClipboardHash = pending.rawHash,
      )
    }
  }

  fun importRawClipboardDirectly(story: NewsCluster, rawClipboard: String?) {
    if (rawClipboard.isNullOrBlank()) return
    val current = _uiState.value.deepDiveByStoryId[story.id] as? DeepDiveUiState.ManualPanelOpen
    when (val parsed = DossierJsonParser.parse(rawClipboard)) {
      is DossierJsonParser.ParseResult.Success -> {
        setDeepDiveState(
          story.id,
          DeepDiveUiState.Success(
            dossier = parsed.dossier,
            originLabel = "Dossier importé depuis ${_uiState.value.aiConfig.selectedConsumerApp.displayName}",
            promptText = current?.promptText.orEmpty(),
          ),
        )
        _uiState.update { it.copy(pendingClipboardDossier = null, dismissedClipboardHash = rawClipboard.hashCode()) }
      }
      is DossierJsonParser.ParseResult.Failure -> {
        if (current != null) {
          setDeepDiveState(
            story.id,
            current.copy(parseError = "Aucun JSON V1 valide trouvé dans le presse-papiers : ${parsed.reason}"),
          )
        }
      }
    }
  }

  fun dismissPendingClipboardDossier() {
    val hash = _uiState.value.pendingClipboardDossier?.rawHash
    _uiState.update { it.copy(pendingClipboardDossier = null, dismissedClipboardHash = hash) }
  }

  fun clearDeepDive(storyId: String) {
    setDeepDiveState(storyId, DeepDiveUiState.Idle)
  }

  private fun setDeepDiveState(storyId: String, newState: DeepDiveUiState) {
    _uiState.update { state ->
      state.copy(deepDiveByStoryId = state.deepDiveByStoryId + (storyId to newState))
    }
  }

  private fun buildPromptForHandoff(
    story: NewsCluster,
    language: ReadingLanguage,
    format: HandoffFormat,
  ): String {
    val edition = AngleSampleCatalog.countryByCode(story.editionCode)
    return when (format) {
      HandoffFormat.READABLE -> DeepDivePromptBuilder.buildReadablePrompt(story, edition, language)
      HandoffFormat.JSON_V1 -> DeepDivePromptBuilder.buildPrompt(story, edition, language)
    }
  }

  class Factory(
    private val credentialStore: ReaderCredentialStore,
    private val researchEngine: DeepDiveResearchEngine = MultiProviderByokResearchClient(),
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return AngleViewModel(credentialStore, researchEngine) as T
    }
  }
}
