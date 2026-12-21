package com.example.data

import com.example.model.DeepDiveDossier
import com.example.model.DossierDifference
import com.example.model.DossierSection
import com.example.model.DossierSource
import com.example.model.InaccessibleSource
import com.example.model.VerifiedSourceDetail
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.URI

object DossierJsonParser {
  sealed interface ParseResult {
    data class Success(val dossier: DeepDiveDossier) : ParseResult
    data class Failure(val reason: String) : ParseResult
  }

  /** Strips optional ```json ... ``` markdown fences and extracts the outermost JSON object. */
  fun extractJsonObjectString(rawText: String): String {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) return ""

    val fenceRegex = Regex("```(?:json)?\\s*([\\s\\S]*?)\\s*```", RegexOption.IGNORE_CASE)
    val fenced = fenceRegex.find(trimmed)?.groupValues?.getOrNull(1)?.trim()
    val candidate = fenced ?: trimmed

    val start = candidate.indexOf('{')
    val end = candidate.lastIndexOf('}')
    return if (start in 0..<end) {
      candidate.substring(start, end + 1)
    } else {
      candidate
    }
  }

  /** Validates that a URL uses http or https only, blocking javascript:, data:, file:, etc. */
  fun sanitizeHttpUrl(rawUrl: String): String? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return null
    return try {
      val uri = URI(trimmed)
      val scheme = uri.scheme?.lowercase()
      if ((scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()) {
        uri.toString()
      } else {
        null
      }
    } catch (_: Exception) {
      null
    }
  }

  fun parse(
    rawInput: String,
    groundingRetrievedUrls: List<String> = emptyList(),
    toolFailedUrls: List<InaccessibleSource> = emptyList(),
  ): ParseResult {
    val jsonText = extractJsonObjectString(rawInput)
    if (jsonText.isBlank()) {
      return ParseResult.Failure("Aucun objet JSON trouvé dans la réponse.")
    }

    val obj = try {
      JSONObject(jsonText)
    } catch (e: JSONException) {
      return ParseResult.Failure("JSON invalide : ${e.message ?: "format incorrect"}.")
    }

    val version = obj.optInt("version", 1)
    if (version != 1) {
      return ParseResult.Failure("Version JSON non prise en charge ($version). Format attendu : version 1.")
    }

    val title = obj.optString("title", "").trim()
    val intro = obj.optString("intro", "").trim()
    if (title.isEmpty() || intro.isEmpty()) {
      return ParseResult.Failure("Champs obligatoires manquants : « title » et « intro » sont requis en V1.")
    }

    val sections = parseSections(obj.optJSONArray("sections"))
    if (sections.isEmpty()) {
      return ParseResult.Failure("Le dossier V1 doit contenir au moins une section dans « sections ».")
    }

    val differences = parseDifferences(obj.optJSONArray("differences"))
    val sources = parseSources(obj.optJSONArray("sources"))
    val normalizedGrounding = groundingRetrievedUrls.mapNotNull(::sanitizeHttpUrl).distinct()
    val groundingSet = normalizedGrounding.map { it.lowercase() }.toSet()

    val parsedVerified = parseVerifiedSources(obj.optJSONArray("verifiedSources"), groundingSet)
    val parsedInaccessible = parseInaccessibleSources(obj.optJSONArray("inaccessibleSources"))
    val mergedInaccessible = mergeInaccessibleSources(parsedInaccessible, toolFailedUrls)
    val uncertainties = parseStringList(obj.optJSONArray("uncertainties"))
    val rawNote = obj.optString("sourceCountNote", "").trim().ifEmpty { null }

    // Never invent verification details for legacy V1 JSON that only supplies sources[{name, url}]
    val effectiveVerified = if (parsedVerified.isNotEmpty()) {
      parsedVerified
    } else {
      emptyList()
    }

    return ParseResult.Success(
      DeepDiveDossier(
        version = version,
        title = title,
        intro = intro,
        sections = sections,
        differences = differences,
        sources = sources,
        verifiedSources = effectiveVerified,
        inaccessibleSources = mergedInaccessible,
        uncertainties = uncertainties,
        sourceCountNote = rawNote,
        groundingRetrievedUrls = normalizedGrounding,
      )
    )
  }

  private fun parseSections(array: JSONArray?): List<DossierSection> {
    if (array == null) return emptyList()
    val result = mutableListOf<DossierSection>()
    for (i in 0 until array.length()) {
      val item = array.optJSONObject(i) ?: continue
      val heading = item.optString("heading", "").trim()
      val paragraphs = parseStringList(item.optJSONArray("paragraphs"))
      if (heading.isNotEmpty() && paragraphs.isNotEmpty()) {
        result += DossierSection(heading = heading, paragraphs = paragraphs)
      }
    }
    return result
  }

  private fun parseDifferences(array: JSONArray?): List<DossierDifference> {
    if (array == null) return emptyList()
    val result = mutableListOf<DossierDifference>()
    for (i in 0 until array.length()) {
      val item = array.optJSONObject(i) ?: continue
      val source = item.optString("source", "").trim()
      val text = item.optString("text", "").trim()
      if (source.isNotEmpty() && text.isNotEmpty()) {
        result += DossierDifference(source = source, text = text)
      }
    }
    return result
  }

  private fun parseSources(array: JSONArray?): List<DossierSource> {
    if (array == null) return emptyList()
    val result = mutableListOf<DossierSource>()
    val seen = mutableSetOf<String>()
    for (i in 0 until array.length()) {
      val item = array.optJSONObject(i) ?: continue
      val name = item.optString("name", "").trim()
      val url = sanitizeHttpUrl(item.optString("url", "")) ?: continue
      if (name.isNotEmpty() && seen.add(url.lowercase())) {
        result += DossierSource(name = name, url = url)
      }
    }
    return result
  }

  private fun parseVerifiedSources(
    array: JSONArray?,
    groundingSet: Set<String>,
  ): List<VerifiedSourceDetail> {
    if (array == null) return emptyList()
    val result = mutableListOf<VerifiedSourceDetail>()
    val seen = mutableSetOf<String>()
    for (i in 0 until array.length()) {
      val item = array.optJSONObject(i) ?: continue
      val name = item.optString("name", "").trim()
      val url = sanitizeHttpUrl(item.optString("url", "")) ?: continue
      val confirms = item.optString("confirms", "").trim()
      if (name.isNotEmpty() && confirms.isNotEmpty() && seen.add(url.lowercase())) {
        result += VerifiedSourceDetail(
          name = name,
          url = url,
          confirms = confirms,
          isRetrievedByTool = groundingSet.contains(url.lowercase()),
        )
      }
    }
    return result
  }

  private fun parseInaccessibleSources(array: JSONArray?): List<InaccessibleSource> {
    if (array == null) return emptyList()
    val result = mutableListOf<InaccessibleSource>()
    for (i in 0 until array.length()) {
      val item = array.optJSONObject(i) ?: continue
      val name = item.optString("name", "").trim()
      val rawUrl = item.optString("url", "").trim()
      val safeUrl = sanitizeHttpUrl(rawUrl) ?: ""
      val reason = item.optString("reason", "Source inaccessible ou payante").trim()
      if (name.isNotEmpty() || safeUrl.isNotEmpty()) {
        result += InaccessibleSource(
          name = name.ifEmpty { safeUrl },
          url = safeUrl,
          reason = reason,
        )
      }
    }
    return result
  }

  private fun mergeInaccessibleSources(
    fromJson: List<InaccessibleSource>,
    fromTool: List<InaccessibleSource>,
  ): List<InaccessibleSource> {
    val result = mutableListOf<InaccessibleSource>()
    val seen = mutableSetOf<String>()
    (fromJson + fromTool).forEach { entry ->
      val key = entry.url.lowercase().ifEmpty { entry.name.lowercase() }
      if (seen.add(key)) {
        result += entry
      }
    }
    return result
  }

  private fun parseStringList(array: JSONArray?): List<String> {
    if (array == null) return emptyList()
    val result = mutableListOf<String>()
    for (i in 0 until array.length()) {
      val value = array.optString(i, "").trim()
      if (value.isNotEmpty()) result += value
    }
    return result
  }
}
