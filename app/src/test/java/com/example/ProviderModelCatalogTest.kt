package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AndroidKeystoreCredentialStore
import com.example.data.ArticleCostEstimate
import com.example.data.HttpProviderModelCatalog
import com.example.data.ModelCatalogResult
import com.example.data.ProviderModel
import com.example.data.ProviderModelCatalog
import com.example.model.ApiProvider
import com.example.ui.AngleViewModel
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProviderModelCatalogTest {
  @Test
  fun openAiOffersOnlyListedKnownSearchModels() = runTest {
    val catalog = fakeHttp { request ->
      assertEquals("GET", request.method)
      assertEquals("https://api.openai.com/v1/models", request.url.toString())
      assertEquals("Bearer fake-openai-1234", request.header("Authorization"))
      json(request, """{"data":[{"id":"gpt-6.2-sol"},{"id":"gpt-6.3-astra"},{"id":"gpt-6-luna","shutdown_date":"2027-01-01"},{"id":"gpt-4o"},{"id":"gpt-realtime-2.1"},{"id":"text-embedding-3-small"}]}""")
    }
    val result = catalog.list(ApiProvider.OPENAI, "fake-openai-1234") as ModelCatalogResult.Available
    assertEquals(setOf("gpt-6.2-sol", "gpt-6.3-astra"), result.models.map { it.id }.toSet())
  }

  @Test
  fun geminiUsesHeaderAndPaginatesWithoutMixingInNonGeneratingModels() = runTest {
    var count = 0
    val catalog = fakeHttp { request ->
      count++
      assertEquals("GET", request.method)
      assertEquals("generativelanguage.googleapis.com", request.url.host)
      assertEquals("/v1beta/models", request.url.encodedPath)
      assertEquals("fake-gemini-1234", request.header("x-goog-api-key"))
      assertFalse(request.url.toString().contains("fake-gemini"))
      if (count == 1) {
        json(request, """{"models":[{"name":"models/gemini-helium","displayName":"Helium","supportedGenerationMethods":["generateContent"]},{"name":"models/gemini-4-carbon","supportedGenerationMethods":["embedContent"]}],"nextPageToken":"page two"}""")
      } else {
        assertEquals("page two", request.url.queryParameter("pageToken"))
        json(request, """{"models":[{"name":"models/gemini-4-hydrogen","supportedGenerationMethods":["generateContent"]}]}""")
      }
    }
    val result = catalog.list(ApiProvider.GEMINI, "fake-gemini-1234") as ModelCatalogResult.Available
    assertEquals(setOf("gemini-helium", "gemini-4-hydrogen"), result.models.map { it.id }.toSet())
    assertEquals(2, count)
  }

  @Test
  fun failureDoesNotDisplayProviderBodyOrSendDraftWithoutConsent() = runTest {
    val catalog = fakeHttp { request -> json(request, "fake-key-leaked-in-body", 403) }
    val store = FakeCredentialStore()
    val vm = AngleViewModel(store, FakeResearchEngine(), catalog)
    val blocked = vm.listApiModels(ApiProvider.OPENAI, "fake-key-leaked-in-body", false)
    assertEquals(ModelCatalogResult.Unavailable("Une clé API et votre accord sont nécessaires."), blocked)
    val result = vm.listApiModels(ApiProvider.OPENAI, "fake-key-leaked-in-body", true) as ModelCatalogResult.Unavailable
    assertTrue(result.message.contains("Accès refusé"))
    assertFalse(result.message.contains("fake-key"))
    assertFalse(store.loadState().hasConsent)
  }

  @Test
  fun changeModelUpdatesNeitherKeyNorConsentAndRejectsBlank() = runTest {
    val store = FakeCredentialStore()
    store.saveProviderKeyAndConsent(ApiProvider.OPENAI, "fake-reader-key-1234", "gpt-4o")
    val vm = AngleViewModel(store, FakeResearchEngine(), object : ProviderModelCatalog {
      override suspend fun list(provider: ApiProvider, apiKey: String): ModelCatalogResult {
        assertEquals(ApiProvider.OPENAI, provider)
        assertEquals("fake-reader-key-1234", apiKey)
        return ModelCatalogResult.Available(listOf(ProviderModel("gpt-6.2-sol")))
      }
    })
    assertTrue(vm.listApiModels(ApiProvider.OPENAI, null, true) is ModelCatalogResult.Available)
    assertTrue(vm.listApiModels(ApiProvider.GEMINI, null, true) is ModelCatalogResult.Unavailable)
    vm.changeSavedApiModel(" ")
    assertEquals("gpt-4o", store.loadState().modelId)
    vm.changeSavedApiModel(" gpt-6.2-sol ")
    assertEquals("gpt-6.2-sol", store.loadState().modelId)
    assertEquals("fake-reader-key-1234", store.readApiKey())
    assertEquals(1L, store.loadState().consentTimestampMs)
  }

  @Test
  fun realStoreUpdatesModelWithoutRewritingEncryptedKeyMetadata() {
    val context = ApplicationProvider.getApplicationContext<Application>()
    val prefs = context.getSharedPreferences("angle_reader_ai_prefs", Context.MODE_PRIVATE)
    prefs.edit().putString("ai_mode", "GEMINI_BYOK")
      .putString("api_provider", "OPENAI")
      .putBoolean("has_consent", true)
      .putString("api_key_ciphertext", "test-ciphertext-marker")
      .putString("api_key_iv", "test-iv-marker")
      .putString("api_key_suffix", "…1234")
      .putString("gemini_model_id", "gpt-4o")
      .putLong("consent_timestamp", 1234L).commit()
    val before = prefs.all
    val updated = AndroidKeystoreCredentialStore(context).updateModel("gpt-6.2-sol")
    assertEquals("gpt-6.2-sol", updated.modelId)
    assertEquals(before + ("gemini_model_id" to "gpt-6.2-sol"), prefs.all)
    assertEquals("gpt-6.2-sol", AndroidKeystoreCredentialStore(context).loadState().modelId)
  }

  @Test
  fun articleEstimateUsesOfficialExampleRatesAndDoesNotGuessCustomPrices() {
    assertEquals("≈ 0,04 $ US / article", ArticleCostEstimate.label(ApiProvider.OPENAI, "gpt-6-luna"))
    assertEquals("≈ 0,09 $ US / article", ArticleCostEstimate.label(ApiProvider.OPENAI, "gpt-6.2-sol"))
    assertEquals("≈ 0,24 $ US / article", ArticleCostEstimate.label(ApiProvider.OPENAI, "gpt-6.3-astra"))
    assertEquals("0,10 à 0,16 $ US / article (estim.)", ArticleCostEstimate.label(ApiProvider.GEMINI, "models/gemini-4-carbon"))
    assertEquals("≈ 0,12 $ US / article", ArticleCostEstimate.label(ApiProvider.ANTHROPIC, "claude-sonnet-4-20250514"))
    assertEquals(null, ArticleCostEstimate.label(ApiProvider.CUSTOM_OPENAI, "sonar-pro"))
  }

  private fun fakeHttp(reply: (Request) -> Response): HttpProviderModelCatalog =
    HttpProviderModelCatalog(OkHttpClient.Builder().addInterceptor { reply(it.request()) }.build())

  private fun json(request: Request, body: String, code: Int = 200): Response = Response.Builder()
    .request(request).protocol(Protocol.HTTP_1_1).code(code).message("mock")
    .body(body.toResponseBody()).build()
}
