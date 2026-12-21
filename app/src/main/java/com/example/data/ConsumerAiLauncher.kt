package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.model.ConsumerAiApp
import java.net.URLEncoder

data class BuiltHandoffTarget(
  val url: String?,
  val usedFallbackCopyOnly: Boolean,
  val statusMessage: String,
)

/**
 * Launches the reader's chosen consumer AI account (ChatGPT, Perplexity, Claude, Gemini, or
 * any installed Android AI app via ACTION_SEND) the moment they tap "Approfondir".
 * Zero API key and zero billing required.
 */
object ConsumerAiLauncher {
  // Keep URL safely under mobile browser/server URI limits (~6000 chars encoded)
  private const val MAX_ENCODED_QUERY_LENGTH = 5500

  fun buildTarget(app: ConsumerAiApp, prompt: String): BuiltHandoffTarget {
    if (app == ConsumerAiApp.ANDROID_SHARE) {
      return BuiltHandoffTarget(
        url = null,
        usedFallbackCopyOnly = false,
        statusMessage = "Menu de partage Android ouvert : choisissez votre application IA, puis copiez le JSON V1 renvoyé et revenez dans Angle.",
      )
    }

    if (app == ConsumerAiApp.GEMINI) {
      return BuiltHandoffTarget(
        url = "https://gemini.google.com/app",
        usedFallbackCopyOnly = true,
        statusMessage = "Consigne copiée ! Gemini (web/app) n’accepte pas le pré-remplissage par URL : collez-la dans Gemini, puis copiez le JSON V1 et revenez ici.",
      )
    }

    val encoded = URLEncoder.encode(prompt, "UTF-8")
    if (encoded.length > MAX_ENCODED_QUERY_LENGTH) {
      val fallbackHome = when (app) {
        ConsumerAiApp.CHATGPT -> "https://chatgpt.com/?hints=search"
        ConsumerAiApp.PERPLEXITY -> "https://www.perplexity.ai/"
        ConsumerAiApp.CLAUDE -> "https://claude.ai/new"
        ConsumerAiApp.GEMINI -> "https://gemini.google.com/app"
        ConsumerAiApp.ANDROID_SHARE -> null
      }
      return BuiltHandoffTarget(
        url = fallbackHome,
        usedFallbackCopyOnly = true,
        statusMessage = "Consigne longue copiée dans le presse-papiers. Collez-la dans ${app.displayName}, puis copiez le JSON V1 et revenez dans Angle.",
      )
    }

    val deepLink = when (app) {
      ConsumerAiApp.CHATGPT -> "https://chatgpt.com/?q=$encoded&hints=search"
      ConsumerAiApp.PERPLEXITY -> "https://www.perplexity.ai/?q=$encoded"
      ConsumerAiApp.CLAUDE -> "https://claude.ai/new?q=$encoded"
      ConsumerAiApp.GEMINI -> "https://gemini.google.com/app"
      ConsumerAiApp.ANDROID_SHARE -> null
    }

    val message = when (app) {
      ConsumerAiApp.PERPLEXITY ->
        "Perplexity ouvert avec la recherche lancée (et consigne copiée). Copiez le JSON V1 puis revenez dans Angle : il sera détecté automatiquement."
      ConsumerAiApp.CHATGPT ->
        "ChatGPT ouvert avec la consigne pré-remplie (et copiée). Lancez l’envoi, copiez le JSON V1 puis revenez dans Angle."
      ConsumerAiApp.CLAUDE ->
        "Claude ouvert avec la consigne pré-remplie (et copiée). Envoyez-la, copiez le JSON V1 puis revenez dans Angle."
      else ->
        "Consigne copiée et transmise à ${app.displayName}. Revenez dans Angle après avoir copié le JSON V1."
    }

    return BuiltHandoffTarget(
      url = deepLink,
      usedFallbackCopyOnly = false,
      statusMessage = message,
    )
  }

  fun copyPromptToClipboard(context: Context, label: String, prompt: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, prompt))
  }

  fun readClipboardText(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0)?.coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
  }

  fun launch(context: Context, app: ConsumerAiApp, prompt: String, targetUrl: String?): Boolean {
    copyPromptToClipboard(context, "Consigne Angle", prompt)
    return try {
      if (app == ConsumerAiApp.ANDROID_SHARE || targetUrl.isNullOrBlank()) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_SUBJECT, "Dossier Angle (JSON V1)")
          putExtra(Intent.EXTRA_TEXT, prompt)
        }
        val chooser = Intent.createChooser(sendIntent, "Envoyer la consigne à mon IA").apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
      } else {
        val safeUrl = DossierJsonParser.sanitizeHttpUrl(targetUrl) ?: return false
        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(viewIntent)
        true
      }
    } catch (_: Exception) {
      false
    }
  }
}
