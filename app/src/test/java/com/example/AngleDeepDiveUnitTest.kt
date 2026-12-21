package com.example

import com.example.data.AngleSampleCatalog
import com.example.data.ConsumerAiLauncher
import com.example.data.DeepDivePromptBuilder
import com.example.data.DeepDiveResearchEngine
import com.example.data.DossierJsonParser
import com.example.data.GeminiByokResearchClient
import com.example.data.MultiProviderByokResearchClient
import com.example.data.ReaderCredentialStore
import com.example.data.ResearchResult
import com.example.model.AiConfigState
import com.example.model.AiMode
import com.example.model.ApiProvider
import com.example.model.ConsumerAiApp
import com.example.model.DeepDiveDossier
import com.example.model.DeepDiveErrorKind
import com.example.model.DeepDiveUiState
import com.example.model.DossierDifference
import com.example.model.DossierSection
import com.example.model.DossierSource
import com.example.model.HandoffFormat
import com.example.model.InaccessibleSource
import com.example.model.VerifiedSourceDetail
import com.example.ui.AngleViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AngleDeepDiveUnitTest {

  private val dispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(dispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `catalog provides 23 countries and separate reading languages`() {
    assertEquals(23, AngleSampleCatalog.countries.size)
    assertTrue(AngleSampleCatalog.countries.all { it.flag.isNotBlank() && it.code.length == 2 })
    assertTrue(AngleSampleCatalog.readingLanguages.size >= 4)
  }

  @Test
  fun `prompt builder includes title edition date links language and strict rules`() {
    val story = AngleSampleCatalog.stories.first()
    val edition = AngleSampleCatalog.countryByCode(story.editionCode)
    val lang = AngleSampleCatalog.languageByCode("en")
    val prompt = DeepDivePromptBuilder.buildPrompt(story, edition, lang)

    assertTrue(prompt.contains(story.displayTitle("en")))
    assertTrue(prompt.contains(edition.code))
    assertTrue(prompt.contains(story.dateIso))
    assertTrue(prompt.contains("https://www.reuters.com/business/energy/"))
    assertTrue(prompt.contains("paywall", ignoreCase = true))
    assertTrue(prompt.contains("version"))
    assertTrue(prompt.contains("verifiedSources"))
    assertTrue(prompt.contains("inaccessibleSources"))
  }

  @Test
  fun `readable prompt omits JSON schema while keeping editorial rigor and links`() {
    val story = AngleSampleCatalog.stories.first()
    val edition = AngleSampleCatalog.countryByCode(story.editionCode)
    val lang = AngleSampleCatalog.languageByCode("fr")
    val prompt = DeepDivePromptBuilder.buildReadablePrompt(story, edition, lang)

    assertTrue(prompt.contains(story.displayTitle("fr")))
    assertTrue(prompt.contains(edition.code))
    assertTrue(prompt.contains(story.dateIso))
    assertTrue(prompt.contains("https://www.reuters.com/business/energy/"))
    assertTrue(prompt.contains("paywall", ignoreCase = true))
    assertTrue(prompt.contains("aucun bloc JSON", ignoreCase = true))
    assertFalse(prompt.contains("\"version\": 1"))
    assertFalse(prompt.contains("verifiedSources"))
  }

  @Test
  fun `view model defaults to readable article handoff and toggles to JSON V1`() = runTest {
    val vm = AngleViewModel(FakeCredentialStore(), FakeResearchEngine())
    val story = AngleSampleCatalog.stories.first()
    vm.openStory(story.id)

    assertEquals(HandoffFormat.READABLE, vm.uiState.value.aiConfig.handoffFormat)
    vm.onDeepDiveClicked(story)
    val readableLaunch = requireNotNull(vm.uiState.value.pendingLaunchEvent)
    assertFalse(readableLaunch.promptText.contains("\"version\": 1"))
    assertTrue(readableLaunch.promptText.contains("aucun bloc JSON", ignoreCase = true))
    vm.consumeLaunchEvent()

    vm.selectHandoffFormat(HandoffFormat.JSON_V1)
    assertEquals(HandoffFormat.JSON_V1, vm.uiState.value.aiConfig.handoffFormat)
    vm.onDeepDiveClicked(story)
    val jsonLaunch = requireNotNull(vm.uiState.value.pendingLaunchEvent)
    assertTrue(jsonLaunch.promptText.contains("\"version\": 1"))
    assertTrue(jsonLaunch.promptText.contains("verifiedSources"))
    vm.consumeLaunchEvent()
  }

  @Test
  fun `parser handles fenced legacy JSON V1 without inventing confirmations`() {
    val raw = """
      Voici le dossier demandé :
      ```json
      {
        "version": 1,
        "title": "Accord éolien Mer du Nord",
        "intro": "Trois sources publiques confirment la signature.",
        "sections": [
          { "heading": "Faits recoupés", "paragraphs": ["Un accord cadre a été signé."] }
        ],
        "differences": [
          { "source": "DW", "text": "Insiste sur le coût des câbles sous-marins." }
        ],
        "sources": [
          { "name": "Reuters", "url": "https://www.reuters.com/business/energy/" },
          { "name": "Danger", "url": "javascript:alert(1)" }
        ]
      }
      ```
    """.trimIndent()

    val result = DossierJsonParser.parse(raw)
    assertTrue(result is DossierJsonParser.ParseResult.Success)
    val dossier = (result as DossierJsonParser.ParseResult.Success).dossier
    assertEquals(1, dossier.version)
    assertEquals(1, dossier.sources.size)
    assertEquals("https://www.reuters.com/business/energy/", dossier.sources.first().url)
    assertTrue("Legacy V1 JSON must not fabricate verifiedSources", dossier.verifiedSources.isEmpty())
    assertTrue(dossier.hasFewerThanThreeSources)
  }

  @Test
  fun `gemini response parser merges grounding chunks and separates failed URLs`() {
    val geminiJson = """
      {
        "candidates": [
          {
            "content": {
              "parts": [
                {
                  "text": "{\"version\":1,\"title\":\"Bouées arctiques\",\"intro\":\"Seulement 2 sources accessibles.\",\"sections\":[{\"heading\":\"Faits recoupés\",\"paragraphs\":[\"48 bouées déployées.\"]}],\"differences\":[{\"source\":\"NRK\",\"text\":\"Mentionne la limite budgétaire 2029.\"}],\"sources\":[{\"name\":\"NRK\",\"url\":\"https://www.nrk.no/\"},{\"name\":\"OMM\",\"url\":\"https://public.wmo.int/\"}],\"verifiedSources\":[{\"name\":\"NRK\",\"url\":\"https://www.nrk.no/\",\"confirms\":\"Confirme le nombre de 48 bouées.\"},{\"name\":\"OMM\",\"url\":\"https://public.wmo.int/\",\"confirms\":\"Confirme le partage en libre accès.\"}],\"sourceCountNote\":\"Seulement 2 sources indépendantes accessibles.\"}"
                }
              ]
            },
            "groundingMetadata": {
              "groundingChunks": [
                { "web": { "uri": "https://www.nrk.no/" } }
              ]
            },
            "urlContextMetadata": {
              "urlMetadata": [
                { "retrievedUrl": "https://public.wmo.int/", "urlRetrievalStatus": "URL_RETRIEVAL_STATUS_SUCCESS" },
                { "retrievedUrl": "https://paywalled.example.org/article", "urlRetrievalStatus": "URL_RETRIEVAL_STATUS_PAYWALL" }
              ]
            }
          }
        ]
      }
    """.trimIndent()

    val client = GeminiByokResearchClient()
    val result = client.parseGeminiResponseBody(geminiJson)
    assertTrue(result is ResearchResult.Success)
    val dossier = (result as ResearchResult.Success).dossier
    assertEquals(2, dossier.accessibleSourceCount)
    assertTrue(dossier.hasFewerThanThreeSources)
    assertTrue(dossier.verifiedSources.all { it.isRetrievedByTool })
    assertEquals(1, dossier.inaccessibleSources.size)
    assertTrue(dossier.inaccessibleSources.first().reason.contains("payant", ignoreCase = true))
  }

  @Test
  fun `view model handles reader without AI and manual JSON V1 import`() = runTest {
    val vm = AngleViewModel(FakeCredentialStore(), FakeResearchEngine())
    val story = AngleSampleCatalog.stories.first()
    vm.openStory(story.id)
    vm.onDeepDiveClicked(story)

    val state = vm.uiState.value.currentDeepDiveState
    assertTrue(state is DeepDiveUiState.ManualPanelOpen)

    val sampleJson = """
      {"version":1,"title":"Dossier manuel","intro":"Intro","sections":[{"heading":"H1","paragraphs":["P1"]}],"differences":[],"sources":[{"name":"Reuters","url":"https://www.reuters.com/business/energy/"}]}
    """.trimIndent()
    vm.updateManualJsonInput(story.id, sampleJson)
    vm.importManualJson(story)

    val after = vm.uiState.value.currentDeepDiveState
    assertTrue(after is DeepDiveUiState.Success)
    assertEquals("Dossier manuel", (after as DeepDiveUiState.Success).dossier.title)
  }

  @Test
  fun `view model handles gemini configured, quota error, and consent revocation`() = runTest {
    val store = FakeCredentialStore()
    val engine = FakeResearchEngine(
      nextResult = ResearchResult.Failure(
        kind = DeepDiveErrorKind.QUOTA_EXHAUSTED,
        title = "Quota API Gemini épuisé",
        message = "Limite HTTP 429 atteinte sur votre projet personnel.",
      )
    )
    val vm = AngleViewModel(store, engine)
    val story = AngleSampleCatalog.stories.first()

    // Require explicit consent checkbox
    vm.saveGeminiKeyWithConsent("AIzaFakeReaderKey1234", consentChecked = false, modelId = "gemini-2.5-flash")
    assertFalse(vm.uiState.value.aiConfig.isGeminiReady)

    // Save with explicit consent
    vm.saveGeminiKeyWithConsent("AIzaFakeReaderKey1234", consentChecked = true, modelId = "gemini-2.5-flash")
    assertTrue(vm.uiState.value.aiConfig.isGeminiReady)

    // Quota error preserves fallback prompt
    vm.openStory(story.id)
    vm.onDeepDiveClicked(story)
    advanceUntilIdle()
    val errState = vm.uiState.value.currentDeepDiveState
    assertTrue(errState is DeepDiveUiState.Error)
    assertEquals(DeepDiveErrorKind.QUOTA_EXHAUSTED, (errState as DeepDiveUiState.Error).kind)
    assertTrue(errState.promptText.contains(story.title))

    // Successful run returns dossier
    engine.nextResult = ResearchResult.Success(sampleThreeSourceDossier())
    vm.onDeepDiveClicked(story)
    advanceUntilIdle()
    assertTrue(vm.uiState.value.currentDeepDiveState is DeepDiveUiState.Success)

    // Revoking wipes key and consent immediately
    vm.revokeAiConsentAndKey()
    assertFalse(vm.uiState.value.aiConfig.isGeminiReady)
    assertEquals(AiMode.MANUAL, vm.uiState.value.aiConfig.mode)
  }

  @Test
  fun `consumer AI launcher builds proper deep links and honest fallbacks`() {
    val prompt = "Vérifie l’accord éolien Mer du Nord"
    val chatGpt = ConsumerAiLauncher.buildTarget(ConsumerAiApp.CHATGPT, prompt)
    val chatGptUrl = requireNotNull(chatGpt.url)
    assertTrue(chatGptUrl.startsWith("https://chatgpt.com/?q="))
    assertTrue(chatGptUrl.contains("hints=search"))
    assertFalse(chatGpt.usedFallbackCopyOnly)

    val perplexity = ConsumerAiLauncher.buildTarget(ConsumerAiApp.PERPLEXITY, prompt)
    assertTrue(perplexity.url!!.startsWith("https://www.perplexity.ai/?q="))
    assertFalse(perplexity.usedFallbackCopyOnly)

    val claude = ConsumerAiLauncher.buildTarget(ConsumerAiApp.CLAUDE, prompt)
    assertTrue(claude.url!!.startsWith("https://claude.ai/new?q="))
    assertFalse(claude.usedFallbackCopyOnly)

    val gemini = ConsumerAiLauncher.buildTarget(ConsumerAiApp.GEMINI, prompt)
    assertEquals("https://gemini.google.com/app", gemini.url)
    assertTrue(gemini.usedFallbackCopyOnly)

    val share = ConsumerAiLauncher.buildTarget(ConsumerAiApp.ANDROID_SHARE, prompt)
    assertEquals(null, share.url)
  }

  @Test
  fun `multi provider client parses OpenAI Responses and Anthropic Messages web search JSON V1`() {
    val client = MultiProviderByokResearchClient()

    val openAiBody = """
      {
        "output": [
          {
            "type": "message",
            "content": [
              {
                "type": "output_text",
                "text": "{\"version\":1,\"title\":\"OpenAI dossier\",\"intro\":\"Intro\",\"sections\":[{\"heading\":\"Faits\",\"paragraphs\":[\"P1\"]}],\"differences\":[],\"sources\":[{\"name\":\"Reuters\",\"url\":\"https://www.reuters.com/business/energy/\"}],\"verifiedSources\":[{\"name\":\"Reuters\",\"url\":\"https://www.reuters.com/business/energy/\",\"confirms\":\"Confirme la signature.\"}]}",
                "annotations": [
                  { "type": "url_citation", "url": "https://www.reuters.com/business/energy/" }
                ]
              }
            ]
          }
        ]
      }
    """.trimIndent()
    val oaiResult = client.parseOpenAiResponsesBody(openAiBody)
    assertTrue(oaiResult is ResearchResult.Success)
    assertTrue((oaiResult as ResearchResult.Success).dossier.verifiedSources.first().isRetrievedByTool)

    val anthropicBody = """
      {
        "content": [
          {
            "type": "web_search_tool_result",
            "content": [
              { "type": "web_search_result", "url": "https://www.dw.com/en/energy/t-19061108" }
            ]
          },
          {
            "type": "text",
            "text": "{\"version\":1,\"title\":\"Claude dossier\",\"intro\":\"Intro\",\"sections\":[{\"heading\":\"Faits\",\"paragraphs\":[\"P1\"]}],\"differences\":[],\"sources\":[{\"name\":\"DW\",\"url\":\"https://www.dw.com/en/energy/t-19061108\"}],\"verifiedSources\":[{\"name\":\"DW\",\"url\":\"https://www.dw.com/en/energy/t-19061108\",\"confirms\":\"Confirme l’échéance 2032.\"}]}",
            "citations": [
              { "url": "https://www.dw.com/en/energy/t-19061108" }
            ]
          }
        ]
      }
    """.trimIndent()
    val claudeResult = client.parseAnthropicMessagesBody(anthropicBody)
    assertTrue(claudeResult is ResearchResult.Success)
    assertTrue((claudeResult as ResearchResult.Success).dossier.verifiedSources.first().isRetrievedByTool)
  }

  @Test
  fun `clipboard inspection detects valid JSON V1 and ignores random text`() = runTest {
    val vm = AngleViewModel(FakeCredentialStore(), FakeResearchEngine())
    val story = AngleSampleCatalog.stories.first()
    vm.openStory(story.id)

    vm.inspectClipboardForDossier("just a normal copied sentence")
    assertEquals(null, vm.uiState.value.pendingClipboardDossier)

    val validJson = """
      {"version":1,"title":"Retour de ChatGPT","intro":"Intro","sections":[{"heading":"H1","paragraphs":["P1"]}],"differences":[],"sources":[{"name":"Reuters","url":"https://www.reuters.com/business/energy/"}]}
    """.trimIndent()
    vm.inspectClipboardForDossier(validJson)
    assertEquals("Retour de ChatGPT", vm.uiState.value.pendingClipboardDossier?.dossier?.title)

    vm.importPendingClipboardDossier(story)
    assertEquals(null, vm.uiState.value.pendingClipboardDossier)
    assertTrue(vm.uiState.value.currentDeepDiveState is DeepDiveUiState.Success)
  }

  private fun sampleThreeSourceDossier() = DeepDiveDossier(
    version = 1,
    title = "Dossier complet Mer du Nord",
    intro = "Synthèse issue de 3 sources indépendantes.",
    sections = listOf(DossierSection("Faits recoupés", listOf("Accord signé par 9 États."))),
    differences = listOf(DossierDifference("DW", "Détail sur le calendrier 2032.")),
    sources = listOf(
      DossierSource("Reuters", "https://www.reuters.com/business/energy/"),
      DossierSource("Le Monde", "https://www.lemonde.fr/energies/"),
      DossierSource("DW", "https://www.dw.com/en/energy/t-19061108"),
    ),
    verifiedSources = listOf(
      VerifiedSourceDetail("Reuters", "https://www.reuters.com/business/energy/", "Confirme la signature.", true),
      VerifiedSourceDetail("Le Monde", "https://www.lemonde.fr/energies/", "Confirme la répartition des coûts.", true),
      VerifiedSourceDetail("DW", "https://www.dw.com/en/energy/t-19061108", "Confirme l’échéance 2032.", true),
    ),
    inaccessibleSources = listOf(
      InaccessibleSource("Presse abonnée", "https://locked.example.com/1", "Paywall non contourné")
    ),
  )
}

internal class FakeCredentialStore : ReaderCredentialStore {
  private var key: String? = null
  private var state: AiConfigState = AiConfigState()

  override fun loadState(): AiConfigState = state
  override fun readApiKey(): String? = if (state.hasConsent) key else null

  override fun saveConsumerAppChoice(app: ConsumerAiApp): AiConfigState {
    key = null
    state = state.copy(
      mode = AiMode.MANUAL,
      selectedConsumerApp = app,
      hasConsent = false,
      keySuffixHint = null,
    )
    return state
  }

  override fun saveHandoffFormat(format: HandoffFormat): AiConfigState {
    state = state.copy(handoffFormat = format)
    return state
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
    key = apiKey.trim()
    state = state.copy(
      mode = AiMode.GEMINI_BYOK,
      apiProvider = provider,
      customEndpointUrl = customEndpointUrl,
      hasConsent = true,
      keySuffixHint = "…${key!!.takeLast(4)}",
      modelId = modelId,
      consentTimestampMs = 1L,
    )
    return state
  }

  override fun updateModel(modelId: String): AiConfigState {
    if (state.isApiReady) state = state.copy(modelId = modelId)
    return state
  }

  override fun revokeAndWipe(): AiConfigState {
    key = null
    state = state.copy(
      mode = AiMode.MANUAL,
      hasConsent = false,
      keySuffixHint = null,
      consentTimestampMs = null,
    )
    return state
  }
}

internal class FakeResearchEngine(
  var nextResult: ResearchResult = ResearchResult.Failure(
    kind = DeepDiveErrorKind.NOT_CONFIGURED,
    title = "Non configuré",
    message = "Mode manuel",
  ),
) : DeepDiveResearchEngine {
  override suspend fun runDeepDive(
    apiKey: String,
    modelId: String,
    prompt: String,
    onStageChanged: (String) -> Unit,
  ): ResearchResult {
    onStageChanged("Recherche simulée pour test…")
    return nextResult
  }
}
