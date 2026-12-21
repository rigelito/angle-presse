package com.example.data

import com.example.model.ApiProvider
import java.math.BigDecimal
import java.math.RoundingMode

/** Illustrative USD cost for one standard API dossier; not a measured usage average. */
object ArticleCostEstimate {
  const val ASSUMPTIONS = "Exemple en $ US : 10 000 jetons d’entrée (sources et contexte inclus), 3 000 jetons de sortie facturés, 4 recherches web. Tarifs standard hors promos et taxes, relevés le 20/12/2026."
  const val GEMINI_ALLOWANCE = "Pour Gemini, la fourchette va de 0 à 4 recherches facturées, selon le quota inclus de votre projet."

  private data class TokenRate(val inputPerMillion: Double, val outputPerMillion: Double) {
    fun dossier() = 0.010 * inputPerMillion + 0.003 * outputPerMillion
  }

  private val openAi = mapOf(
    "gpt-6-luna" to TokenRate(0.10, 0.50),
    "gpt-6.2-sol" to TokenRate(2.00, 10.00),
    "gpt-6.3-astra" to TokenRate(8.00, 40.00),
  )
  private val gemini = mapOf(
    "gemini-4-carbon" to TokenRate(4.00, 20.00),
    "gemini-4-neon" to TokenRate(3.00, 15.00),
    "gemini-helium" to TokenRate(1.50, 7.50),
    "gemini-4-hydrogen" to TokenRate(1.50, 7.50),
    // Use regular pricing, not the temporary December discounts.
    "gemini-3.8-flash" to TokenRate(1.50, 7.50),
    "gemini-3.6-flash" to TokenRate(1.50, 7.50),
    "gemini-3.5-flash-lite" to TokenRate(0.30, 2.50),
    "gemini-3.1-pro-preview" to TokenRate(2.00, 12.00),
    "gemini-3.1-flash-lite" to TokenRate(0.25, 1.50),
    "gemini-3-flash-preview" to TokenRate(0.50, 3.00),
  )
  private val claude = mapOf(
    "claude-sonnet-4-20250514" to TokenRate(3.00, 15.00),
    "claude-sonnet-4-5" to TokenRate(3.00, 15.00),
    "claude-sonnet-4-5-20250929" to TokenRate(3.00, 15.00),
    "claude-sonnet-4-6" to TokenRate(3.00, 15.00),
  )

  fun pricingUrl(provider: ApiProvider): String? = when (provider) {
    ApiProvider.OPENAI -> "https://developers.openai.com/api/docs/pricing"
    ApiProvider.GEMINI -> "https://aistudio.google.com/docs/pricing"
    ApiProvider.ANTHROPIC -> "https://platform.claude.com/docs/en/about-claude/pricing"
    ApiProvider.CUSTOM_OPENAI -> null
  }

  fun label(provider: ApiProvider, modelId: String): String? {
    val id = modelId.trim().removePrefix("models/")
    val rate = when (provider) {
      ApiProvider.OPENAI -> openAi[id] ?: openAi[id.replace(Regex("""-\d{4}-\d{2}-\d{2}$"""), "")]
      ApiProvider.GEMINI -> gemini[id]
      ApiProvider.ANTHROPIC -> claude[id]
      ApiProvider.CUSTOM_OPENAI -> null
    } ?: return null

    val tokens = rate.dossier()
    return when (provider) {
      ApiProvider.GEMINI -> "${money(tokens)} à ${money(tokens + 4 * 0.014)} $ US / article (estim.)"
      else -> "≈ ${money(tokens + 4 * 0.01)} $ US / article"
    }
  }

  private fun money(value: Double): String =
    BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP)
      .setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',')
}
