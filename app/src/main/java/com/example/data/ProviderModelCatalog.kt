package com.example.data

import com.example.model.ApiProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ProviderModel(val id: String, val label: String = id)

sealed interface ModelCatalogResult {
  data class Available(val models: List<ProviderModel>) : ModelCatalogResult
  data class Unavailable(val message: String) : ModelCatalogResult
}

interface ProviderModelCatalog {
  suspend fun list(provider: ApiProvider, apiKey: String): ModelCatalogResult
}

/** Only explicit list requests; keys go in headers to fixed first-party endpoints. */
class HttpProviderModelCatalog(
  client: OkHttpClient = OkHttpClient(),
) : ProviderModelCatalog {
  private val http = client.newBuilder()
    .followRedirects(false)
    .followSslRedirects(false)
    .callTimeout(12, TimeUnit.SECONDS)
    .build()

  override suspend fun list(provider: ApiProvider, apiKey: String): ModelCatalogResult =
    withContext(Dispatchers.IO) {
      val key = apiKey.trim()
      if (key.isEmpty()) return@withContext ModelCatalogResult.Unavailable("Saisissez votre clé API.")
      if (!provider.supportsModelDiscovery) {
        return@withContext ModelCatalogResult.Unavailable("Saisissez l’identifiant du modèle manuellement.")
      }

      val models = linkedMapOf<String, ProviderModel>()
      val visited = mutableSetOf<String>()
      var token: String? = null
      try {
        do {
          ensureActive()
          if (visited.size >= 10 || !visited.add(token.orEmpty())) {
            return@withContext ModelCatalogResult.Unavailable("Liste incomplète. Réessayez ou saisissez un modèle.")
          }
          val request = Request.Builder().get()
          when (provider) {
            ApiProvider.OPENAI -> request
              .url("https://api.openai.com/v1/models")
              .header("Authorization", "Bearer $key")
            ApiProvider.GEMINI -> request
              .url("https://generativelanguage.googleapis.com/v1beta/models".toHttpUrl().newBuilder()
                .addQueryParameter("pageSize", "100")
                .apply { token?.let { addQueryParameter("pageToken", it) } }
                .build())
              .header("x-goog-api-key", key)
            else -> error("Unsupported provider")
          }
          http.newCall(request.build()).execute().use { response ->
            if (!response.isSuccessful) {
              val message = when (response.code) {
                401, 403 -> "Accès refusé. Vérifiez la clé et les droits de son projet."
                429 -> "Limite du fournisseur atteinte. Réessayez plus tard."
                else -> "Impossible de charger les modèles (HTTP ${response.code})."
              }
              return@withContext ModelCatalogResult.Unavailable(message)
            }
            val json = JSONObject(response.body?.string().orEmpty())
            val array = json.getJSONArray(if (provider == ApiProvider.OPENAI) "data" else "models")
            for (i in 0 until array.length()) {
              val item = array.optJSONObject(i) ?: continue
              val model = if (provider == ApiProvider.OPENAI) openAiModel(item) else geminiModel(item)
              if (model != null) models.putIfAbsent(model.id, model)
            }
            token = if (provider == ApiProvider.GEMINI) json.optString("nextPageToken", "").ifBlank { null } else null
          }
        } while (token != null)
        ModelCatalogResult.Available(models.values.sortedBy { it.label.lowercase() })
      } catch (_: IOException) {
        ModelCatalogResult.Unavailable("Connexion au fournisseur impossible. Réessayez ou saisissez un modèle.")
      } catch (_: JSONException) {
        ModelCatalogResult.Unavailable("Liste de modèles illisible. Réessayez ou saisissez un modèle.")
      } catch (_: IllegalArgumentException) {
        ModelCatalogResult.Unavailable("Vérifiez le format de la clé API.")
      }
    }

  private fun openAiModel(item: JSONObject): ProviderModel? {
    val id = item.optString("id")
    // List Models does not expose tool capabilities. Show documented web-search models only.
    val family = openAiWebSearchFamilies.entries.firstOrNull { (base, _) ->
      id == base || (id.startsWith("$base-") && dateSuffix.matches(id.removePrefix("$base-")))
    } ?: return null
    val shutdown = item.optString("shutdown_date", "")
    if (!item.isNull("shutdown_date") && shutdown.isNotBlank()) return null
    return ProviderModel(id, if (id == family.key) family.value else "${family.value} · ${id.removePrefix("${family.key}-")}")
  }

  private fun geminiModel(item: JSONObject): ProviderModel? {
    val id = item.optString("name").removePrefix("models/")
    val methods = item.optJSONArray("supportedGenerationMethods") ?: return null
    if ((0 until methods.length()).none { methods.optString(it) == "generateContent" }) return null
    // Require documented support for both Google Search and URL Context.
    if (id !in geminiSearchAndUrlModels) return null
    return ProviderModel(id, item.optString("displayName").ifBlank { id })
  }

  companion object {
    private val dateSuffix = Regex("""\d{4}-\d{2}-\d{2}""")
    private val openAiWebSearchFamilies = mapOf(
      "gpt-6-luna" to "GPT-6 Luna",
      "gpt-6.2-sol" to "GPT-6.2 Sol",
      "gpt-6.3-astra" to "GPT-6.3 Astra",
    )
    private val geminiSearchAndUrlModels = setOf(
      "gemini-4-carbon", "gemini-4-neon", "gemini-helium", "gemini-4-hydrogen",
      "gemini-3.8-flash", "gemini-3.6-flash", "gemini-3.5-flash-lite",
      "gemini-3.1-pro-preview", "gemini-3.1-flash-lite", "gemini-3-flash-preview",
    )
  }
}
