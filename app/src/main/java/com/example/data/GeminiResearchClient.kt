package com.example.data

import com.example.model.DeepDiveDossier
import com.example.model.DeepDiveErrorKind
import com.example.model.InaccessibleSource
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

sealed interface ResearchResult {
  data class Success(val dossier: DeepDiveDossier) : ResearchResult
  data class Failure(
    val kind: DeepDiveErrorKind,
    val title: String,
    val message: String,
    val technicalHint: String? = null,
  ) : ResearchResult
}

interface DeepDiveResearchEngine {
  suspend fun runDeepDive(
    apiKey: String,
    modelId: String,
    prompt: String,
    onStageChanged: (String) -> Unit,
  ): ResearchResult
}

/**
 * Calls the official Gemini Developer API using ONLY the reader's personal API key (BYOK),
 * sent via the x-goog-api-key header (never in URL query parameters).
 * Enables Google Search grounding and URL Context tools per official Gemini REST docs.
 */
class GeminiByokResearchClient(
  private val httpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(90, TimeUnit.SECONDS)
    .writeTimeout(20, TimeUnit.SECONDS)
    .build(),
  private val baseUrl: String = "https://generativelanguage.googleapis.com",
) : DeepDiveResearchEngine {

  override suspend fun runDeepDive(
    apiKey: String,
    modelId: String,
    prompt: String,
    onStageChanged: (String) -> Unit,
  ): ResearchResult = withContext(Dispatchers.IO) {
    val trimmedKey = apiKey.trim()
    if (trimmedKey.isEmpty()) {
      return@withContext ResearchResult.Failure(
        kind = DeepDiveErrorKind.NOT_CONFIGURED,
        title = "Aucune clé API Gemini configurée",
        message = "Configurez votre propre clé API Gemini (projet Google Cloud personnel) ou utilisez le mode manuel JSON V1.",
      )
    }

    val safeModel = modelId.trim()
    if (!Regex("[a-zA-Z0-9._-]{1,180}").matches(safeModel)) {
      return@withContext ResearchResult.Failure(
        kind = DeepDiveErrorKind.NOT_CONFIGURED,
        title = "Modèle Gemini requis",
        message = "Choisissez un modèle dans Mon IA.",
      )
    }
    val endpoint = "$baseUrl/v1beta/models/$safeModel:generateContent"

    onStageChanged("Recherche de sources indépendantes via votre API Gemini…")

    val payload = buildRequestPayload(prompt)
    val request = Request.Builder()
      .url(endpoint)
      .addHeader("x-goog-api-key", trimmedKey)
      .addHeader("Content-Type", "application/json")
      .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
      .build()

    val response = try {
      httpClient.newCall(request).execute()
    } catch (e: IOException) {
      return@withContext ResearchResult.Failure(
        kind = DeepDiveErrorKind.NETWORK,
        title = "Connexion impossible à l’API Gemini",
        message = "La requête n’a pas abouti. La synthèse de base reste disponible ci-dessus et vous pouvez réessayer ou utiliser le mode manuel.",
        technicalHint = e.message,
      )
    }

    response.use { res ->
      val bodyString = res.body?.string().orEmpty()
      if (!res.isSuccessful) {
        return@withContext mapHttpError(res.code, bodyString)
      }

      onStageChanged("Vérification du format JSON V1 et des liens consultés…")
      parseGeminiResponseBody(bodyString)
    }
  }

  private fun buildRequestPayload(prompt: String): JSONObject {
    val toolsArray = JSONArray()
      .put(JSONObject().put("google_search", JSONObject()))
      .put(JSONObject().put("url_context", JSONObject()))

    val partsArray = JSONArray().put(JSONObject().put("text", prompt))
    val contentsArray = JSONArray().put(
      JSONObject()
        .put("role", "user")
        .put("parts", partsArray)
    )

    return JSONObject()
      .put("contents", contentsArray)
      .put("tools", toolsArray)
  }

  private fun mapHttpError(code: Int, body: String): ResearchResult.Failure {
    val apiMessage = try {
      JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
    } catch (_: Exception) {
      ""
    }.ifBlank { null }

    if (code == 404) {
      return ResearchResult.Failure(
        kind = DeepDiveErrorKind.NOT_CONFIGURED,
        title = "Modèle indisponible",
        message = "Votre projet n’a pas accès à ce modèle. Choisissez-en un autre dans Mon IA, sans effacer votre clé.",
      )
    }

    return when (code) {
      429 -> ResearchResult.Failure(
        kind = DeepDiveErrorKind.QUOTA_EXHAUSTED,
        title = "Quota API Gemini épuisé",
        message = "Votre projet Google Cloud personnel a atteint sa limite de requêtes ou de budget (HTTP 429). Angle n’utilise jamais les crédits de son éditeur en secours. La synthèse de base reste lisible et vous pouvez continuer en mode manuel.",
        technicalHint = apiMessage,
      )
      401, 403 -> ResearchResult.Failure(
        kind = DeepDiveErrorKind.INVALID_KEY,
        title = "Clé API refusée ou accès non autorisé",
        message = "Vérifiez que votre clé API personnelle est valide, restreinte à l’API Generative Language et rattachée à un projet actif. Vous pouvez aussi retirer votre consentement et passer en mode manuel.",
        technicalHint = apiMessage,
      )
      else -> ResearchResult.Failure(
        kind = DeepDiveErrorKind.NETWORK,
        title = "Erreur de l’API Gemini (HTTP $code)",
        message = "La recherche n’a pas pu se terminer. La synthèse de base reste visible ci-dessus.",
        technicalHint = apiMessage,
      )
    }
  }

  /** Parses Gemini generateContent response + grounding metadata + url_context retrieval status. */
  fun parseGeminiResponseBody(bodyString: String): ResearchResult {
    val root = try {
      JSONObject(bodyString)
    } catch (_: Exception) {
      return ResearchResult.Failure(
        kind = DeepDiveErrorKind.PARSE_ERROR,
        title = "Réponse illisible",
        message = "L’API Gemini a renvoyé une réponse inattendue. Essayez de relancer ou passez au mode manuel.",
      )
    }

    val candidates = root.optJSONArray("candidates")
    val firstCandidate = candidates?.optJSONObject(0)
      ?: return ResearchResult.Failure(
        kind = DeepDiveErrorKind.PARSE_ERROR,
        title = "Aucun dossier retourné",
        message = "La réponse Gemini ne contient aucun résultat exploitable. La synthèse de base reste affichée.",
      )

    val textBuilder = StringBuilder()
    val parts = firstCandidate.optJSONObject("content")?.optJSONArray("parts")
    if (parts != null) {
      for (i in 0 until parts.length()) {
        val partText = parts.optJSONObject(i)?.optString("text", "").orEmpty()
        if (partText.isNotEmpty()) textBuilder.append(partText)
      }
    }

    val groundingUrls = mutableListOf<String>()
    val groundingChunks = firstCandidate
      .optJSONObject("groundingMetadata")
      ?.optJSONArray("groundingChunks")
    if (groundingChunks != null) {
      for (i in 0 until groundingChunks.length()) {
        val uri = groundingChunks.optJSONObject(i)?.optJSONObject("web")?.optString("uri", "").orEmpty()
        if (uri.isNotBlank()) groundingUrls += uri
      }
    }

    val toolFailedUrls = mutableListOf<InaccessibleSource>()
    val urlMetadata = firstCandidate
      .optJSONObject("urlContextMetadata")
      ?.optJSONArray("urlMetadata")
    if (urlMetadata != null) {
      for (i in 0 until urlMetadata.length()) {
        val entry = urlMetadata.optJSONObject(i) ?: continue
        val retrievedUrl = entry.optString("retrievedUrl", "")
        val status = entry.optString("urlRetrievalStatus", "")
        if (status == "URL_RETRIEVAL_STATUS_SUCCESS" && retrievedUrl.isNotBlank()) {
          groundingUrls += retrievedUrl
        } else if (status.isNotBlank() && retrievedUrl.isNotBlank()) {
          val safeUrl = DossierJsonParser.sanitizeHttpUrl(retrievedUrl).orEmpty()
          if (safeUrl.isNotEmpty()) {
            toolFailedUrls += InaccessibleSource(
              name = safeUrl,
              url = safeUrl,
              reason = if (status.contains("PAYWALL", ignoreCase = true)) {
                "Contenu payant ou protégé (non contourné)"
              } else {
                "Page inaccessible lors de la vérification ($status)"
              },
            )
          }
        }
      }
    }

    return when (val parsed = DossierJsonParser.parse(textBuilder.toString(), groundingUrls, toolFailedUrls)) {
      is DossierJsonParser.ParseResult.Success -> ResearchResult.Success(parsed.dossier)
      is DossierJsonParser.ParseResult.Failure -> ResearchResult.Failure(
        kind = DeepDiveErrorKind.PARSE_ERROR,
        title = "Dossier JSON V1 incomplet",
        message = "${parsed.reason} La synthèse de base reste visible ci-dessus et vous pouvez passer au mode manuel.",
      )
    }
  }

  companion object {
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
  }
}
