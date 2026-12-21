package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.AngleSampleCatalog
import com.example.data.ResearchResult
import com.example.model.DeepDiveDossier
import com.example.model.DeepDiveErrorKind
import com.example.model.DossierDifference
import com.example.model.DossierSection
import com.example.model.DossierSource
import com.example.model.InaccessibleSource
import com.example.model.VerifiedSourceDetail
import com.example.ui.AngleApp
import com.example.ui.AngleViewModel
import com.example.ui.theme.AngleTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AngleRobolectricUiTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `android UI shows four tabs, flags, language picker and manual deep dive flow`() {
    val vm = AngleViewModel(FakeCredentialStore(), FakeResearchEngine())
    composeTestRule.setContent {
      AngleTheme { AngleApp(viewModel = vm) }
    }
    composeTestRule.waitForIdle()

    // 4 tabs visible
    composeTestRule.onNodeWithTag("nav_tab_headlines").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_underreported").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_favorites").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_for_you").assertIsDisplayed()
    composeTestRule.onNodeWithTag("country_edition_picker").assertIsDisplayed()
    composeTestRule.onNodeWithTag("language_picker").assertIsDisplayed()

    // Open Mon IA sheet -> no fake Google Sign-In button
    composeTestRule.onNodeWithTag("my_ai_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("my_ai_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithText("Trois choses distinctes chez Google").performScrollTo().assertIsDisplayed()
    val fakeSignInButtons = composeTestRule.onAllNodes(
      hasText("Se connecter avec Google", substring = true) and hasClickAction()
    )
    assertTrue("No fake Google Sign-In button should exist", fakeSignInButtons.fetchSemanticsNodes().isEmpty())
    vm.setShowMyAiSheet(false)
    composeTestRule.waitForIdle()

    // Reader without AI opens story -> basic synthesis visible -> manual Approfondir -> import JSON V1
    val story = AngleSampleCatalog.stories.first()
    composeTestRule.onNodeWithTag("story_card_${story.id}").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("basic_synthesis_card").assertIsDisplayed()

    composeTestRule.onNodeWithTag("deep_dive_cta_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("deep_dive_manual_panel").assertExists()

    val manualJson = """
      {"version":1,"title":"Dossier V1 importé","intro":"2 sources indépendantes.","sections":[{"heading":"Faits","paragraphs":["Accord signé."]}],"differences":[{"source":"DW","text":"Focus coûts."}],"sources":[{"name":"Reuters","url":"https://www.reuters.com/business/energy/"},{"name":"DW","url":"https://www.dw.com/en/energy/t-19061108"}]}
    """.trimIndent()
    composeTestRule.onNodeWithTag("manual_json_input").performScrollTo().performTextInput(manualJson)
    composeTestRule.onNodeWithTag("import_json_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("deep_dive_dossier_view").assertExists()
    composeTestRule.onNodeWithTag("source_count_notice").assertExists()
    composeTestRule.onNodeWithTag("verified_sources_heading").assertExists()
    composeTestRule.onNodeWithTag("divergences_heading").assertExists()
    composeTestRule.onNodeWithTag("basic_synthesis_card").assertExists()
  }

  @Test
  fun `switching consumer AI app and auto-detected clipboard JSON banner work in one tap`() {
    val vm = AngleViewModel(FakeCredentialStore(), FakeResearchEngine())
    composeTestRule.setContent {
      AngleTheme { AngleApp(viewModel = vm) }
    }
    composeTestRule.waitForIdle()

    val story = AngleSampleCatalog.stories.first()
    composeTestRule.onNodeWithTag("story_card_${story.id}").performClick()
    composeTestRule.waitForIdle()

    // Reader picks Perplexity right inside the article
    composeTestRule.onNodeWithTag("quick_ai_chip_perplexity").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Approfondir avec Perplexity").assertExists()

    // Format chips default to readable article and switch to JSON V1 cleanly
    composeTestRule.onNodeWithTag("inline_format_chip_readable").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("inline_format_chip_json_v1").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("copie la consigne JSON V1", substring = true).assertExists()
    composeTestRule.onNodeWithTag("inline_format_chip_readable").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("avec un article lisible", substring = true).assertExists()

    // Simulate returning to Angle with valid JSON V1 in clipboard
    val json = """
      {"version":1,"title":"Dossier Perplexity","intro":"3 sources.","sections":[{"heading":"Faits","paragraphs":["Confirmé."]}],"differences":[],"sources":[{"name":"Reuters","url":"https://www.reuters.com/business/energy/"},{"name":"Le Monde","url":"https://www.lemonde.fr/energies/"},{"name":"DW","url":"https://www.dw.com/en/energy/t-19061108"}]}
    """.trimIndent()
    vm.inspectClipboardForDossier(json)
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("clipboard_dossier_banner").assertExists()
    composeTestRule.onNodeWithTag("import_detected_clipboard_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("deep_dive_dossier_view").assertExists()
    composeTestRule.onNodeWithText("Dossier Perplexity").assertExists()
  }

  @Test
  fun `gemini configured displays inline dossier with fewer than three sources and inaccessible list`() {
    val store = FakeCredentialStore().apply {
      saveGeminiKeyAndConsent("AIzaTestReaderKey9876", "gemini-2.5-flash")
    }
    val twoSourceDossier = DeepDiveDossier(
      version = 1,
      title = "Dossier deux sources vérifiées",
      intro = "Seulement deux sources publiques indépendantes étaient accessibles.",
      sections = listOf(DossierSection("Faits recoupés", listOf("Déploiement de 48 bouées."))),
      differences = listOf(DossierDifference("NRK", "Incertitude sur le financement après 2029.")),
      sources = listOf(
        DossierSource("NRK", "https://www.nrk.no/"),
        DossierSource("OMM", "https://public.wmo.int/"),
      ),
      verifiedSources = listOf(
        VerifiedSourceDetail("NRK", "https://www.nrk.no/", "Confirme les 48 bouées.", true),
        VerifiedSourceDetail("OMM", "https://public.wmo.int/", "Confirme le libre accès météo.", true),
      ),
      inaccessibleSources = listOf(
        InaccessibleSource("Revue payante", "https://paywall.example.org/doc", "Paywall non contourné")
      ),
      sourceCountNote = "Seulement 2 sources indépendantes accessibles.",
    )
    val vm = AngleViewModel(store, FakeResearchEngine(ResearchResult.Success(twoSourceDossier)))

    composeTestRule.setContent {
      AngleTheme { AngleApp(viewModel = vm) }
    }
    composeTestRule.waitForIdle()

    val story = AngleSampleCatalog.stories.first()
    composeTestRule.onNodeWithTag("story_card_${story.id}").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("deep_dive_cta_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("deep_dive_dossier_view").assertExists()
    composeTestRule.onNodeWithTag("source_count_notice").assertExists()
    composeTestRule.onNodeWithTag("inaccessible_sources_card").assertExists()
    composeTestRule.onNodeWithTag("verified_sources_heading").assertExists()
    composeTestRule.onNodeWithTag("divergences_heading").assertExists()
    composeTestRule.onNodeWithTag("clickable_source_links").assertExists()
  }

  @Test
  fun `quota exhausted error keeps basic synthesis visible and offers manual fallback`() {
    val store = FakeCredentialStore().apply {
      saveGeminiKeyAndConsent("AIzaTestReaderKey4290", "gemini-2.5-flash")
    }
    val quotaFailure = ResearchResult.Failure(
      kind = DeepDiveErrorKind.QUOTA_EXHAUSTED,
      title = "Quota API Gemini épuisé",
      message = "Votre projet Google Cloud personnel a atteint sa limite (HTTP 429).",
    )
    val vm = AngleViewModel(store, FakeResearchEngine(quotaFailure))

    composeTestRule.setContent {
      AngleTheme { AngleApp(viewModel = vm) }
    }
    composeTestRule.waitForIdle()

    val story = AngleSampleCatalog.stories.first()
    composeTestRule.onNodeWithTag("story_card_${story.id}").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("deep_dive_cta_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Basic synthesis MUST remain rendered and readable above even on HTTP 429 quota exhaustion
    composeTestRule.onNodeWithTag("deep_dive_error_card").assertExists()
    composeTestRule.onNodeWithTag("error_switch_manual_button").assertExists()
    composeTestRule.onNodeWithTag("error_retry_button").assertExists()
    composeTestRule.onNodeWithTag("basic_synthesis_card").performScrollTo().assertIsDisplayed()
  }
}
