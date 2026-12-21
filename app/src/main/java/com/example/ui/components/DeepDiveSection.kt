package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ConsumerAiLauncher
import com.example.data.DossierJsonParser
import com.example.model.AiConfigState
import com.example.model.ConsumerAiApp
import com.example.model.DeepDiveDossier
import com.example.model.DeepDiveErrorKind
import com.example.model.DeepDiveUiState
import com.example.model.DossierSource
import com.example.model.HandoffFormat
import com.example.model.PendingClipboardDossier

@Composable
fun DeepDiveInlineSection(
  aiConfig: AiConfigState,
  state: DeepDiveUiState,
  pendingClipboardDossier: PendingClipboardDossier?,
  onDeepDiveClick: () -> Unit,
  onLaunchConsumerApp: (ConsumerAiApp) -> Unit,
  onSelectConsumerApp: (ConsumerAiApp) -> Unit,
  onSelectHandoffFormat: (HandoffFormat) -> Unit,
  onOpenMyAiSheet: () -> Unit,
  onOpenManualMode: () -> Unit,
  onPromptCopied: () -> Unit,
  onJsonInputChanged: (String) -> Unit,
  onImportJson: () -> Unit,
  onImportPendingClipboard: () -> Unit,
  onImportClipboardNow: (String?) -> Unit,
  onDismissPendingClipboard: () -> Unit,
  onResetDossier: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("deep_dive_inline_section"),
  ) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    Spacer(modifier = Modifier.height(18.dp))

    // Auto-detected JSON V1 banner on return from ChatGPT / Perplexity / Claude / Gemini
    if (pendingClipboardDossier != null) {
      ClipboardDetectedBanner(
        dossierTitle = pendingClipboardDossier.dossier.title,
        onImport = onImportPendingClipboard,
        onDismiss = onDismissPendingClipboard,
      )
      Spacer(modifier = Modifier.height(12.dp))
    }

    when (state) {
      DeepDiveUiState.Idle -> {
        DeepDiveIdleCard(
          aiConfig = aiConfig,
          onDeepDiveClick = onDeepDiveClick,
          onSelectConsumerApp = onSelectConsumerApp,
          onSelectHandoffFormat = onSelectHandoffFormat,
          onOpenMyAiSheet = onOpenMyAiSheet,
        )
      }

      is DeepDiveUiState.Loading -> {
        DeepDiveLoadingCard(stage = state.stage)
      }

      is DeepDiveUiState.ManualPanelOpen -> {
        DeepDiveManualCard(
          aiConfig = aiConfig,
          state = state,
          onLaunchConsumerApp = onLaunchConsumerApp,
          onPromptCopied = onPromptCopied,
          onJsonInputChanged = onJsonInputChanged,
          onImportJson = onImportJson,
          onImportClipboardNow = onImportClipboardNow,
          onOpenMyAiSheet = onOpenMyAiSheet,
          onClose = onResetDossier,
        )
      }

      is DeepDiveUiState.Error -> {
        DeepDiveErrorCard(
          error = state,
          selectedConsumerApp = aiConfig.selectedConsumerApp,
          onRetry = onDeepDiveClick,
          onLaunchConsumerApp = { onLaunchConsumerApp(aiConfig.selectedConsumerApp) },
          onOpenManualMode = onOpenManualMode,
          onOpenMyAiSheet = onOpenMyAiSheet,
        )
      }

      is DeepDiveUiState.Success -> {
        DeepDiveDossierView(
          dossier = state.dossier,
          originLabel = state.originLabel,
          aiConfig = aiConfig,
          onRefresh = onDeepDiveClick,
          onOpenManualMode = onOpenManualMode,
        )
      }
    }
  }
}

@Composable
private fun ClipboardDetectedBanner(
  dossierTitle: String,
  onImport: () -> Unit,
  onDismiss: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.secondaryContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("clipboard_dossier_banner"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Outlined.ContentPaste,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Dossier JSON V1 détecté !",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "« $dossierTitle » est prêt dans votre presse-papiers.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
      )
      Spacer(modifier = Modifier.height(10.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = onImport,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("import_detected_clipboard_button"),
        ) {
          Text("Afficher ici")
        }
        OutlinedButton(
          onClick = onDismiss,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text("Ignorer")
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeepDiveIdleCard(
  aiConfig: AiConfigState,
  onDeepDiveClick: () -> Unit,
  onSelectConsumerApp: (ConsumerAiApp) -> Unit,
  onSelectHandoffFormat: (HandoffFormat) -> Unit,
  onOpenMyAiSheet: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.AutoAwesome,
          contentDescription = null,
          tint = if (aiConfig.isApiReady) {
            MaterialTheme.colorScheme.secondary
          } else {
            MaterialTheme.colorScheme.primary
          },
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = "Approfondir ce sujet",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = if (aiConfig.isApiReady) {
          "Votre ${aiConfig.activeShortLabel} personnelle (${aiConfig.keySuffixHint}) est active. Un appui affiche le dossier vérifié juste ici, sans JSON ni application externe."
        } else if (aiConfig.handoffFormat == HandoffFormat.READABLE) {
          "Un appui ouvre votre compte ${aiConfig.selectedConsumerApp.displayName} avec un article lisible (sans JSON brut). Pour rester 100 % dans Angle gratuitement, ajoutez une clé gratuite Google AI Studio dans Mon IA."
        } else {
          "Un appui copie la consigne JSON V1 et ouvre ${aiConfig.selectedConsumerApp.displayName}. Au retour, le JSON copié s’affiche ici automatiquement."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (!aiConfig.isApiReady) {
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ConsumerAiApp.entries.forEach { app ->
            FilterChip(
              selected = aiConfig.selectedConsumerApp == app,
              onClick = { onSelectConsumerApp(app) },
              label = { Text(app.shortName, style = MaterialTheme.typography.labelSmall) },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("quick_ai_chip_${app.name.lowercase()}"),
            )
          }
        }
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          HandoffFormat.entries.forEach { format ->
            FilterChip(
              selected = aiConfig.handoffFormat == format,
              onClick = { onSelectHandoffFormat(format) },
              label = { Text(format.shortLabel, style = MaterialTheme.typography.labelSmall) },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("inline_format_chip_${format.name.lowercase()}"),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Button(
        onClick = onDeepDiveClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (aiConfig.isApiReady) {
            MaterialTheme.colorScheme.secondary
          } else {
            MaterialTheme.colorScheme.primary
          },
        ),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 50.dp)
          .testTag("deep_dive_cta_button"),
      ) {
        Icon(
          imageVector = if (aiConfig.isApiReady) {
            Icons.Outlined.AutoAwesome
          } else {
            Icons.AutoMirrored.Outlined.OpenInNew
          },
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (aiConfig.isApiReady) {
            "Approfondir avec mon ${aiConfig.activeShortLabel}"
          } else {
            "Approfondir avec ${aiConfig.selectedConsumerApp.shortName}"
          },
          style = MaterialTheme.typography.labelLarge,
        )
      }

      Spacer(modifier = Modifier.height(4.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
      ) {
        TextButton(
          onClick = onOpenMyAiSheet,
          modifier = Modifier.testTag("deep_dive_configure_ai_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (aiConfig.isApiReady) {
              "Gérer ma clé API / changer d’IA"
            } else {
              "Choisir mon IA ou ajouter ma clé API"
            },
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }
    }
  }
}

@Composable
private fun DeepDiveLoadingCard(stage: String) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("deep_dive_loading_card"),
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
          color = MaterialTheme.colorScheme.secondary,
          strokeWidth = 2.5.dp,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
          text = "Dossier en cours de recherche…",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = stage,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(12.dp))
      LinearProgressIndicator(
        color = MaterialTheme.colorScheme.secondary,
        trackColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier
          .fillMaxWidth()
          .height(4.dp)
          .clip(RoundedCornerShape(999.dp)),
      )
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = "La synthèse de base reste entièrement lisible au-dessus pendant l’analyse.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeepDiveManualCard(
  aiConfig: AiConfigState,
  state: DeepDiveUiState.ManualPanelOpen,
  onLaunchConsumerApp: (ConsumerAiApp) -> Unit,
  onPromptCopied: () -> Unit,
  onJsonInputChanged: (String) -> Unit,
  onImportJson: () -> Unit,
  onImportClipboardNow: (String?) -> Unit,
  onOpenMyAiSheet: () -> Unit,
  onClose: () -> Unit,
) {
  val context = LocalContext.current

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("deep_dive_manual_panel"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (state.launchedApp != null) {
            "Envoyé à ${state.launchedApp.shortName}"
          } else {
            "Approfondir · Mon IA (JSON V1)"
          },
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onClose) {
          Text("Fermer")
        }
      }

      if (!state.launchNotice.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Outlined.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = state.launchNotice,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
      } else if (!aiConfig.isApiReady) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.tertiaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Choisissez votre IA habituelle ci-dessous pour l’ouvrir en un clic, ou ajoutez une clé API personnelle pour rester 100 % dans Angle.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
      }

      // 1-tap relaunch buttons for any reader AI
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ConsumerAiApp.entries.forEach { app ->
          OutlinedButton(
            onClick = { onLaunchConsumerApp(app) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("launch_app_button_${app.name.lowercase()}"),
          ) {
            Text(app.shortName, style = MaterialTheme.typography.labelMedium)
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // 1-tap import from clipboard when returning from ChatGPT/Claude/Perplexity/Gemini
      Button(
        onClick = { onImportClipboardNow(ConsumerAiLauncher.readClipboardText(context)) },
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("import_from_clipboard_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.ContentPaste,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Importer le JSON V1 copié", style = MaterialTheme.typography.labelLarge)
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = "Consigne préparée (copiée automatiquement) :",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(6.dp))

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 120.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant)
          .padding(10.dp),
      ) {
        Text(
          text = state.promptText,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 6,
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      OutlinedButton(
        onClick = {
          ConsumerAiLauncher.copyPromptToClipboard(context, "Consigne Angle", state.promptText)
          onPromptCopied()
        },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("copy_prompt_button"),
      ) {
        Icon(
          imageVector = if (state.promptCopied) Icons.Outlined.CheckCircle else Icons.Outlined.ContentCopy,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (state.promptCopied) "Consigne copiée" else "Copier la consigne",
          style = MaterialTheme.typography.labelLarge,
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = "Ou collez manuellement le JSON V1 ici :",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(6.dp))

      OutlinedTextField(
        value = state.jsonInput,
        onValueChange = onJsonInputChanged,
        placeholder = {
          Text(
            text = "{\"version\": 1, \"title\": \"...\", \"intro\": \"...\", \"sections\": [...]}",
            style = MaterialTheme.typography.bodySmall,
          )
        },
        minLines = 3,
        maxLines = 7,
        isError = state.parseError != null,
        supportingText = state.parseError?.let { errorMsg ->
          { Text(errorMsg, color = MaterialTheme.colorScheme.error) }
        },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("manual_json_input"),
      )

      Spacer(modifier = Modifier.height(8.dp))

      Button(
        onClick = onImportJson,
        enabled = state.jsonInput.isNotBlank(),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("import_json_button"),
      ) {
        Text("Afficher le dossier JSON V1", style = MaterialTheme.typography.labelLarge)
      }

      Spacer(modifier = Modifier.height(4.dp))

      TextButton(
        onClick = onOpenMyAiSheet,
        modifier = Modifier.align(Alignment.CenterHorizontally),
      ) {
        Text(
          text = "Rester 100 % dans l’app avec ma clé API (Gemini, OpenAI, Claude…)",
          style = MaterialTheme.typography.labelMedium,
        )
      }
    }
  }
}

@Composable
private fun DeepDiveErrorCard(
  error: DeepDiveUiState.Error,
  selectedConsumerApp: ConsumerAiApp,
  onRetry: () -> Unit,
  onLaunchConsumerApp: () -> Unit,
  onOpenManualMode: () -> Unit,
  onOpenMyAiSheet: () -> Unit,
) {
  val isQuota = error.kind == DeepDiveErrorKind.QUOTA_EXHAUSTED

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (isQuota) {
      MaterialTheme.colorScheme.tertiaryContainer
    } else {
      MaterialTheme.colorScheme.errorContainer
    },
    border = BorderStroke(
      1.dp,
      if (isQuota) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
    ),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("deep_dive_error_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = if (isQuota) Icons.Outlined.WarningAmber else Icons.Outlined.ErrorOutline,
          contentDescription = null,
          tint = if (isQuota) {
            MaterialTheme.colorScheme.onTertiaryContainer
          } else {
            MaterialTheme.colorScheme.onErrorContainer
          },
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = error.title,
          style = MaterialTheme.typography.titleMedium,
          color = if (isQuota) {
            MaterialTheme.colorScheme.onTertiaryContainer
          } else {
            MaterialTheme.colorScheme.onErrorContainer
          },
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = error.message,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isQuota) {
          MaterialTheme.colorScheme.onTertiaryContainer
        } else {
          MaterialTheme.colorScheme.onErrorContainer
        },
      )

      if (!error.technicalHint.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Détail technique : ${error.technicalHint}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onLaunchConsumerApp,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("error_switch_manual_button"),
        ) {
          Text("Ouvrir ${selectedConsumerApp.shortName}", style = MaterialTheme.typography.labelLarge)
        }
        OutlinedButton(
          onClick = onRetry,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("error_retry_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Réessayer", style = MaterialTheme.typography.labelLarge)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        TextButton(onClick = onOpenManualMode) {
          Text("Mode manuel")
        }
        TextButton(onClick = onOpenMyAiSheet) {
          Text("Gérer ma clé API")
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeepDiveDossierView(
  dossier: DeepDiveDossier,
  originLabel: String,
  aiConfig: AiConfigState,
  onRefresh: () -> Unit,
  onOpenManualMode: () -> Unit,
) {
  val context = LocalContext.current

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("deep_dive_dossier_view"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
      ) {
        Text(
          text = "DOSSIER V${dossier.version} · $originLabel",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (dossier.hasFewerThanThreeSources || !dossier.sourceCountNote.isNullOrBlank()) {
      val isLowCount = dossier.hasFewerThanThreeSources
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isLowCount) {
          MaterialTheme.colorScheme.tertiaryContainer
        } else {
          MaterialTheme.colorScheme.surfaceVariant
        },
        border = BorderStroke(
          1.dp,
          if (isLowCount) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("source_count_notice"),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = if (isLowCount) Icons.Outlined.WarningAmber else Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = if (isLowCount) {
              MaterialTheme.colorScheme.onTertiaryContainer
            } else {
              MaterialTheme.colorScheme.secondary
            },
            modifier = Modifier
              .padding(top = 2.dp)
              .size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = dossier.sourceCountNote
              ?: if (isLowCount) {
                "Seulement ${dossier.accessibleSourceCount} source(s) indépendante(s) accessible(s) : aucune confirmation supplémentaire n’a été inventée."
              } else {
                "${dossier.accessibleSourceCount} sources indépendantes accessibles."
              },
            style = MaterialTheme.typography.bodySmall,
            color = if (isLowCount) {
              MaterialTheme.colorScheme.onTertiaryContainer
            } else {
              MaterialTheme.colorScheme.onSurface
            },
          )
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }

    Text(
      text = dossier.title,
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = dossier.intro,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurface,
    )

    Spacer(modifier = Modifier.height(16.dp))

    dossier.sections.forEach { section ->
      Text(
        text = section.heading,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(6.dp))
      section.paragraphs.forEach { paragraph ->
        Text(
          text = paragraph,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
        )
        Spacer(modifier = Modifier.height(8.dp))
      }
      Spacer(modifier = Modifier.height(8.dp))
    }

    if (dossier.uncertainties.isNotEmpty()) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Text(
            text = "Points encore incertains",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(6.dp))
          dossier.uncertainties.forEach { point ->
            Text(
              text = "• $point",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
          }
        }
      }
      Spacer(modifier = Modifier.height(16.dp))
    }

    Text(
      text = "Sources vérifiées",
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.secondary,
      modifier = Modifier.testTag("verified_sources_heading"),
    )
    Spacer(modifier = Modifier.height(8.dp))

    if (dossier.verifiedSources.isNotEmpty()) {
      dossier.verifiedSources.forEach { verified ->
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { openSafeExternalUrl(context, verified.url) },
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Outlined.CheckCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = verified.name,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.secondary,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Ouvrir ${verified.name}",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
              )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = verified.confirms,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (verified.isRetrievedByTool) {
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Confirmé dans les métadonnées de recherche de l’API",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
              )
            }
          }
        }
      }
    } else {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Ce JSON V1 ne précise pas le détail de ce que confirme chaque lien : Angle n’invente aucune vérification. Les liens fournis sont listés en bas du dossier.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(12.dp),
        )
      }
    }

    if (dossier.inaccessibleSources.isNotEmpty()) {
      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("inaccessible_sources_card"),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Sources inaccessibles ou payantes (non contournées)",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          dossier.inaccessibleSources.forEach { entry ->
            Text(
              text = "• ${entry.name} — ${entry.reason}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(3.dp))
          }
        }
      }
    }

    if (dossier.differences.isNotEmpty()) {
      Spacer(modifier = Modifier.height(18.dp))
      Text(
        text = "Divergences entre sources",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.testTag("divergences_heading"),
      )
      Spacer(modifier = Modifier.height(8.dp))
      dossier.differences.forEach { diff ->
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Text(
              text = diff.source,
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
              text = diff.text,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
          }
        }
      }
    }

    val sourceLinks = dossier.sources.ifEmpty {
      dossier.verifiedSources.map { DossierSource(it.name, it.url) }
    }
    if (sourceLinks.isNotEmpty()) {
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = "Liens des sources",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(8.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.testTag("clickable_source_links"),
      ) {
        sourceLinks.forEach { src ->
          Surface(
            onClick = { openSafeExternalUrl(context, src.url) },
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = src.name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
              )
              Spacer(modifier = Modifier.width(6.dp))
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Ouvrir ${src.name}",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (aiConfig.isApiReady) {
        OutlinedButton(
          onClick = onRefresh,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Actualiser")
        }
      }
      OutlinedButton(
        onClick = onOpenManualMode,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp),
      ) {
        Text("Relancer / importer")
      }
    }
  }
}

internal fun openSafeExternalUrl(context: android.content.Context, rawUrl: String) {
  val safe = DossierJsonParser.sanitizeHttpUrl(rawUrl) ?: return
  try {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safe)).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  } catch (_: Exception) {
    // Gracefully ignore when no browser handler is installed
  }
}
