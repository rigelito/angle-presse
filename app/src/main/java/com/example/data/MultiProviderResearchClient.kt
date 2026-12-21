package com.example.data

import com.example.model.ApiProvider
import com.example.model.DeepDiveErrorKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

interface MultiProviderResearchEngine : DeepDiveResearchEngine {
  suspend fun runWithProvider(
    provider: ApiProvider,
    apiKey: String,
    modelId: String,
    customEndpointUrl: String,
    prompt: String,
    onStageChanged: (String) -> Unit,
  ): ResearchResult
}

/**
 * Supports reader-supplied BYOK API keys across Gemini, OpenAI (ChatGPT), Anthropic (Claude),
 * and any HTTPS OpenAI-compatible API (Perplexity, Mistral, OpenRouter, Groq, etc.).
 * Keys are always transmitted via HTTP Authorization/API-key headers, never query parameters.
 */
class MultiProviderByokResearchClient(
  private val httpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(90, TimeUnit.SECONDS)
    .writeTimeout(20, TimeUnit.SECONDS)
    .build(),
  private val geminiClient: GeminiByokResearchClient = GeminiByokResearchClient(httpClient),
) : MultiProviderResearchEngine {

  override suspend fun runDeepDive(
    apiKey: String,
    modelId: String,
    prompt: String,
    onStageChanged: (String) -> Unit,
  ): ResearchResult = geminiClient.runDeepDive(apiKey, modelId, prompt, onStageChanged)

  override suspend fun runWithProvider(
    provider: ApiProvider,
    apiKey: String,
    modelId: String,
    customEndpointUrl: String,
    prompt: String,
    onStageChanged: (String) -> Unit,
  ): ResearchResult {
    return when (provider) {
      ApiProvider.GEMINI -> geminiClient.runDeepDive(apiKey, modelId, prompt, onStageChanged)
      ApiProvider.OPENAI -> callOpenAiResponses(apiKey, modelId, prompt, onStageChanged)
      ApiProvider.ANTHROPIC -> callAnthropicMessages(apiKey, modelId, prompt, onStageChanged)
      ApiProvider.CUSTOM_OPENAI -> callCustomOpenAiCompatible(
        endpointUrl = customEndpointUrl,
        apiKey = apiKey,
        modelId = modelId,
        prompt = prompt,
        onStageChanged = onStageChanged,
      )
    }
  }

  private suspend fun callOpenAiResponses(
    apiKey: String,
    modelId: String,
    prompt: String,
    onStageChanged: (String) -> Unit,
  ): ResearchResult = withContext(Dispatchers.IO) {
    val trimmedKey = apiKey.trim()
    if (trimmedKey.isEmpty()) {
      return@withContext missingKeyFailure("OpenAI")
    }
    onStageChanged("Recherche web via votre API OpenAI (ChatGPT)…")
    val model = modelId.trim()
    if (model.isEmpty()) return@withContext ResearchResult.Failure(
      kind = DeepDiveErrorKind.NOT_CONFIGURED,
      title = "Modèle OpenAI requis",
      message = "Choisissez un modèle dans Mon IA.",
    )
    val payload = JSONObject()
      .put("model", model)
      .put("input", prompt)
      .put("tools", JSONArray().put(JSONObject().put("type", "web_search")))

    val request = Request.Builder()
      .url("https://api.openai.com/v1/responses")
      .addHeader("Authorization", "Bearer $trimmedKey")
      .addHeader("Content-Type", "application/json")
      .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
      .build()

    executeAndParse(request, "OpenAI", onStageChanged, ::parseOpenAiResponsesBody)
  }

  private suspend fun callAnthropicMessages(
    apiKey: String,
    modelId: String,
    prompt: String,
    onStageChanged: (String) -> Unit,
  ): ResearchResult = withContext(Dispatchers.IO) {
    val trimmedKey = apiKey.trim()
    if (trimmedKey.isEmpty()) {
      return@withContext missingKeyFailure("Anthropic Claude")
    }
    onStageChanged("Recherche web via votre API Anthropic (Claude)…")
    val model = modelId.trim().ifEmpty { ApiProvider.ANTHROPIC.defaultModel }
    val payload = JSONObject()
      .put("model", model)
      .put("max_tokens", 4096)
      .put(
        "messages",
        JSONArray().put(
          JSONObject().put("role", "user").put("content", prompt)
        )
      )
      .put(
        "tools",
        JSONArray().put(
          JSONObject()
            .put("type", "web_search_20250305")
            .put("name", "web_search")
            .put("max_uses", 4)
        )
      )

    val request = Request.Builder()
      .url("https://api.anthropic.com/v1/messages")
      .addHeader("x-api-key", trimmedKey)
      .addHeader("anthropic-version", "2023-06-01")
      .addHeader("Content-Type", "application/json")
      .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
      .build()

    executeAndParse(request, "Anthropic Claude", onStageChanged, ::parseAnthropicMessagesBody)
  }

  private suspend fun callCustomOpenAiCompatible(
    endpointUrl: String,
    apiKey: String,
    modelId: String,
    prompt: String,
    onStageChanged: (String) -> Unit,
  ): ResearchResult = withContext(Dispatchers.IO) {
    val safeUrl = DossierJsonParser.sanitizeHttpUrl(endpointUrl)
    if (safeUrl == null || !safeUrl.startsWith("https://", ignoreCase = true)) {
      return@withContext ResearchResult.Failure(
        kind = DeepDiveErrorKind.INVALID_KEY,
        title = "URL d’API invalide",
        message = "L’endpoint personnalisé doit être une URL HTTPS valide (ex. https://api.perplexity.ai/chat/completions).",
      )
    }
    val trimmedKey = apiKey.trim()
    if (trimmedKey.isEmpty()) {
      return@withContext missingKeyFailure("API personnalisée")
    }
    onStageChanged("Requête vers votre fournisseur API personnel…")
    val model = modelId.trim().ifEmpty { ApiProvider.CUSTOM_OPENAI.defaultModel }
    val payload = JSONObject()
      .put("model", model)
      .put("temperature", 0.2)
      .put(
        "messages",
        JSONArray().put(
          JSONObject().put("role", "user").put("content", prompt)
        )
      )

    val request = Request.Builder()
      .url(safeUrl)
      .addHeader("Authorization", "Bearer $trimmedKey")
      .addHeader("Content-Type", "application/json")
      .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
      .build()

    executeAndParse(request, "API personnalisée", onStageChanged, ::parseOpenAiChatBody)
  }

  private fun executeAndParse(
    request: Request,
    providerLabel: String,
    onStageChanged: (String) -> Unit,
    parser: (String) -> ResearchResult,
  ): ResearchResult {
    val response = try {
      httpClient.newCall(request).execute()
    } catch (e: IOException) {
      return ResearchResult.Failure(
        kind = DeepDiveErrorKind.NETWORK,
        title = "Connexion impossible à $providerLabel",
        message = "La requête n’a pas abouti. La synthèse de base reste disponible ci-dessus et vous pouvez passer à votre app IA.",
        technicalHint = e.message,
      )
    }

    return response.use { res ->
      val body = res.body?.string().orEmpty()
      if (!res.isSuccessful) {
        mapProviderHttpError(providerLabel, res.code, body)
      } else {
        onStageChanged("Vérification du format JSON V1 et des liens cités…")
        parser(body)
      }
    }
  }

  fun parseOpenAiResponsesBody(bodyString: String): ResearchResult {
    val root = runCatching { JSONObject(bodyString) }.getOrNull()
      ?: return parseFailure("Réponse OpenAI illisible.")

    val textBuilder = StringBuilder()
    val citationUrls = mutableListOf<String>()

    val topOutputText = root.optString("output_text", "")
    if (topOutputText.isNotBlank()) textBuilder.append(topOutputText)

    val output = root.optJSONArray("output")
    if (output != null) {
      for (i in 0 until output.length()) {
        val item = output.optJSONObject(i) ?: continue
        val content = item.optJSONArray("content") ?: continue
        for (j in 0 until content.length()) {
          val part = content.optJSONObject(j) ?: continue
          if (topOutputText.isBlank() && part.optString("type") == "output_text") {
            textBuilder.append(part.optString("text", ""))
          }
          val annotations = part.optJSONArray("annotations") ?: continue
          for (k in 0 until annotations.length()) {
            val ann = annotations.optJSONObject(k) ?: continue
            val url = ann.optString("url", "")
            if (url.isNotBlank()) citationUrls += url
          }
        }
      }
    }

    return finalizeParsedDossier(textBuilder.toString(), citationUrls)
  }

  fun parseAnthropicMessagesBody(bodyString: String): ResearchResult {
    val root = runCatching { JSONObject(bodyString) }.getOrNull()
      ?: return parseFailure("Réponse Anthropic illisible.")

    val textBuilder = StringBuilder()
    val citationUrls = mutableListOf<String>()

    val content = root.optJSONArray("content")
    if (content != null) {
      for (i in 0 until content.length()) {
        val block = content.optJSONObject(i) ?: continue
        when (block.optString("type")) {
          "text" -> {
            textBuilder.append(block.optString("text", ""))
            val citations = block.optJSONArray("citations")
            if (citations != null) {
              for (j in 0 until citations.length()) {
                val url = citations.optJSONObject(j)?.optString("url", "").orEmpty()
                if (url.isNotBlank()) citationUrls += url
              }
            }
          }
          "web_search_tool_result" -> {
            val results = block.optJSONArray("content")
            if (results != null) {
              for (j in 0 until results.length()) {
                val url = results.optJSONObject(j)?.optString("url", "").orEmpty()
                if (url.isNotBlank()) citationUrls += url
              }
            }
          }
        }
      }
    }

    return finalizeParsedDossier(textBuilder.toString(), citationUrls)
  }

  fun parseOpenAiChatBody(bodyString: String): ResearchResult {
    val root = runCatching { JSONObject(bodyString) }.getOrNull()
      ?: return parseFailure("Réponse API personnalisée illisible.")

    val text = root.optJSONArray("choices")
      ?.optJSONObject(0)
      ?.optJSONObject("message")
      ?.optString("content", "")
      .orEmpty()

    val citations = mutableListOf<String>()
    val citationsArray = root.optJSONArray("citations")
    if (citationsArray != null) {
      for (i in 0 until citationsArray.length()) {
        val url = citationsArray.optString(i, "")
        if (url.isNotBlank()) citations += url
      }
    }

    return finalizeParsedDossier(text, citations)
  }

  private fun finalizeParsedDossier(text: String, retrievedUrls: List<String>): ResearchResult {
    return when (val parsed = DossierJsonParser.parse(text, retrievedUrls)) {
      is DossierJsonParser.ParseResult.Success -> ResearchResult.Success(parsed.dossier)
      is DossierJsonParser.ParseResult.Failure -> parseFailure(parsed.reason)
    }
  }

  private fun mapProviderHttpError(providerLabel: String, code: Int, body: String): ResearchResult.Failure {
    val apiMessage = runCatching {
      JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
    }.getOrDefault("").ifBlank { null }

    val errorCode = runCatching { JSONObject(body).optJSONObject("error")?.optString("code") }.getOrNull()
    if (providerLabel == "OpenAI" && (code == 404 || errorCode == "model_not_found")) {
      return ResearchResult.Failure(
        kind = DeepDiveErrorKind.NOT_CONFIGURED,
        title = "Modèle indisponible",
        message = "Votre projet n’a pas accès à ce modèle. Choisissez-en un autre dans Mon IA, sans effacer votre clé.",
      )
    }

    return when (code) {
      429 -> ResearchResult.Failure(
        kind = DeepDiveErrorKind.QUOTA_EXHAUSTED,
        title = "Quota $providerLabel épuisé",
        message = "Votre compte/projet $providerLabel a atteint sa limite (HTTP 429). Angle n’utilise jamais les crédits de son éditeur. La synthèse reste lisible et vous pouvez ouvrir votre application IA habituelle.",
        technicalHint = apiMessage,
      )
      401, 403 -> ResearchResult.Failure(
        kind = DeepDiveErrorKind.INVALID_KEY,
        title = "Clé $providerLabel refusée",
        message = "Vérifiez que votre clé API personnelle est active et autorisée sur votre compte $providerLabel. Sinon, utilisez le mode 1-clic vers votre application IA.",
        technicalHint = apiMessage,
      )
      else -> ResearchResult.Failure(
        kind = DeepDiveErrorKind.NETWORK,
        title = "Erreur $providerLabel (HTTP $code)",
        message = "La recherche n’a pas abouti. La synthèse de base reste visible ci-dessus.",
        technicalHint = apiMessage,
      )
    }
  }

  private fun missingKeyFailure(providerLabel: String) = ResearchResult.Failure(
    kind = DeepDiveErrorKind.NOT_CONFIGURED,
    title = "Aucune clé API $providerLabel configurée",
    message = "Ajoutez votre propre clé API ou lancez votre application IA habituelle en un clic.",
  )

  private fun parseFailure(reason: String) = ResearchResult.Failure(
    kind = DeepDiveErrorKind.PARSE_ERROR,
    title = "Dossier JSON V1 incomplet",
    message = "$reason La synthèse de base reste visible ci-dessus.",
  )

  companion object {
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
  }
}
