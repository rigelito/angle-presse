package com.example.data

import com.example.model.CountryEdition
import com.example.model.NewsCluster
import com.example.model.ReadingLanguage

object DeepDivePromptBuilder {
  /**
   * Clean editorial prompt for external consumer AI apps (ChatGPT, Perplexity, Claude, Gemini).
   * Produces a readable article with NO raw JSON blocks or code fences.
   */
  fun buildReadablePrompt(
    story: NewsCluster,
    edition: CountryEdition,
    readingLanguage: ReadingLanguage,
  ): String {
    val linksBlock = formatLinksBlock(story)

    return """
Tu es un journaliste d’investigation factuelle pour l’application Angle.
Rédige un dossier original, complet et agréable à lire directement en ${readingLanguage.nativeName} (${readingLanguage.code}), sans utiliser ni historique privé ni préférences personnelles du lecteur.
N’affiche aucun bloc JSON ni balise technique : réponds comme un vrai article de presse structuré avec des intertitres clairs.

Sujet à vérifier :
- Titre : ${story.displayTitle(readingLanguage.code)}
- Édition : ${edition.flag} ${edition.name} (${edition.code})
- Date : ${story.dateIso}
- Liens initiaux connus :
$linksBlock

Consignes méthodologiques strictes :
1. Identifie précisément l’événement à partir du titre, de la date et des liens initiaux.
2. Recherche et ouvre 3 à 4 sources publiques indépendantes si possible. Privilégie les documents d’origine (communiqués officiels, rapports, données publiques) et les médias ayant réalisé leur propre reportage.
3. Ne contourne aucun paywall. Signale toute source inaccessible ou payante dans une section séparée.
4. Ne compte pas les reprises d’une même dépêche (AFP/Reuters/AP) comme plusieurs confirmations indépendantes.
5. Si moins de 3 sources indépendantes accessibles sont disponibles (ex. seulement 2), dis-le explicitement dès l’introduction au lieu d’en inventer.
6. N’invente jamais ni consultation de page, ni confirmation, ni lien.

Structure attendue (en texte lisible) :
- Un titre neutre et une courte introduction précisant combien de sources indépendantes ont réellement été consultées.
- « Ce qui est recoupé » : les faits confirmés par plusieurs sources indépendantes.
- « Détails propres à une source et contexte » : éléments attribués clairement à une seule source.
- « Points encore incertains » : ce qui reste à confirmer publiquement.
- « Divergences entre sources » : différences de chiffres, d’angle ou de calendrier.
- « Sources vérifiées » : pour chaque lien réellement consulté, indique son nom, son URL complète et exactement ce qu’il confirme.
- « Sources inaccessibles ou payantes » (si applicable).
""".trimIndent()
  }

  /**
   * Structured JSON V1 prompt used for BYOK in-app API calls (where Angle renders the dossier
   * automatically without showing JSON) and for optional manual JSON V1 import.
   */
  fun buildPrompt(
    story: NewsCluster,
    edition: CountryEdition,
    readingLanguage: ReadingLanguage,
  ): String {
    val linksBlock = formatLinksBlock(story)

    return """
Tu es un journaliste d’investigation factuelle pour l’application Angle.
Rédige un dossier original, complet et rigoureux en ${readingLanguage.nativeName} (${readingLanguage.code}), sans utiliser ni historique privé ni préférences personnelles du lecteur.

Sujet à vérifier :
- Titre : ${story.displayTitle(readingLanguage.code)}
- Édition : ${edition.flag} ${edition.name} (${edition.code})
- Date : ${story.dateIso}
- Liens initiaux connus :
$linksBlock

Consignes méthodologiques strictes :
1. Identifie précisément l’événement à partir du titre, de la date et des liens initiaux.
2. Recherche et ouvre 3 à 4 sources publiques indépendantes si possible. Privilégie les documents d’origine (communiqués officiels, rapports, données publiques) et les médias ayant réalisé leur propre reportage.
3. Ne contourne aucun paywall. Liste toute source inaccessible ou payante à part dans "inaccessibleSources".
4. Ne compte pas les reprises d’une même dépêche (AFP/Reuters/AP) comme plusieurs confirmations indépendantes.
5. Si moins de 3 sources indépendantes accessibles sont disponibles (ex. seulement 2), dis-le explicitement dans "sourceCountNote" et dans l’intro au lieu d’en inventer.
6. N’invente jamais ni consultation de page, ni confirmation, ni URL. Toutes les URLs doivent provenir des sources réellement consultées.
7. Sépare clairement : les faits recoupés par plusieurs sources, les détails propres à une seule source, et ce qui reste incertain.

Réponds uniquement avec un objet JSON V1 valide respectant exactement cette structure :
{
  "version": 1,
  "title": "Titre neutre et précis du dossier",
  "intro": "Synthèse originale claire contextualisant l’événement et le nombre de sources indépendantes accessibles.",
  "sections": [
    {
      "heading": "Ce qui est recoupé",
      "paragraphs": ["Paragraphe factuel recoupé par plusieurs sources indépendantes."]
    },
    {
      "heading": "Éléments propres à une source et contexte",
      "paragraphs": ["Détails attribués explicitement à une seule source."]
    }
  ],
  "differences": [
    {
      "source": "Nom du média ou institution",
      "text": "Divergence de chiffre, de cadrage ou point spécifique signalé par cette source."
    }
  ],
  "sources": [
    {
      "name": "Nom du média",
      "url": "https://..."
    }
  ],
  "verifiedSources": [
    {
      "name": "Nom du média",
      "url": "https://...",
      "confirms": "Précisément quel fait ce lien réellement consulté confirme."
    }
  ],
  "inaccessibleSources": [
    {
      "name": "Nom du média",
      "url": "https://...",
      "reason": "Paywall / accès restreint / page introuvable"
    }
  ],
  "uncertainties": [
    "Point encore incertain ou non confirmé publiquement."
  ],
  "sourceCountNote": "Ex. : 3 sources indépendantes accessibles ou Seulement 2 sources indépendantes accessibles."
}
""".trimIndent()
  }

  private fun formatLinksBlock(story: NewsCluster): String = if (story.mediaLinks.isEmpty()) {
    "- Aucun lien initial fourni."
  } else {
    story.mediaLinks.joinToString("\n") { "- ${it.name} (${it.outletType}) : ${it.url}" }
  }
}
