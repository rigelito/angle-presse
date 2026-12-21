package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.ArticleCostEstimate
import com.example.data.ModelCatalogResult
import com.example.model.AiConfigState
import com.example.model.ApiProvider
import com.example.model.ConsumerAiApp
import com.example.model.HandoffFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyAiConfigSheet(
  aiConfig: AiConfigState,
  errorMessage: String?,
  onSelectConsumerApp: (ConsumerAiApp) -> Unit,
  onSelectHandoffFormat: (HandoffFormat) -> Unit,
  onSaveProviderKeyAndConsent: (
    provider: ApiProvider,
    apiKey: String,
    consentChecked: Boolean,
    modelId: String,
    customEndpointUrl: String,
  ) -> Unit,
  onListModels: suspend (ApiProvider, String?, Boolean) -> ModelCatalogResult,
  onChangeSavedModel: (String) -> Unit,
  onOpenApiKeyUrl: (String) -> Unit,
  onRevokeAndWipe: () -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedProvider by remember(aiConfig.apiProvider) { mutableStateOf(aiConfig.apiProvider) }
  var apiKeyInput by remember { mutableStateOf("") }
  var modelInput by remember(selectedProvider) {
    mutableStateOf(
      if (selectedProvider == aiConfig.apiProvider) aiConfig.modelId else selectedProvider.defaultModel
    )
  }
  var customEndpointInput by remember(aiConfig.customEndpointUrl) {
    mutableStateOf(aiConfig.customEndpointUrl)
  }
  var consentChecked by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp)
        .testTag("my_ai_sheet"),
    ) {
      Text(
        text = "Mon IA · Choisir mon compte",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Angle ne propose aucun faux bouton « Se connecter avec Google » : ni Google, ni OpenAI, ni Anthropic n’autorisent une app tierce à consommer un abonnement grand public via OAuth.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(14.dp))

      // SECTION 1: Instant 1-tap handoff to reader's own everyday AI account (NO API key needed!)
      Text(
        text = "1. Mon compte IA habituel (sans clé ni facturation)",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Dès que vous appuyez sur « Approfondir », Angle copie la consigne et ouvre votre IA directement (pré-remplie quand la plateforme le supporte). Au retour, le JSON V1 copié est détecté automatiquement.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(10.dp))

      ConsumerAiApp.entries.forEach { app ->
        val isSelected = !aiConfig.isApiReady && aiConfig.selectedConsumerApp == app
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
          } else {
            MaterialTheme.colorScheme.surface
          },
          border = BorderStroke(
            1.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onSelectConsumerApp(app) }
            .minimumInteractiveComponentSize()
            .testTag("consumer_ai_option_${app.name.lowercase()}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = app.displayName,
                  style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                  ),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                  imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(13.dp),
                )
              }
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = app.prefillHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (isSelected) {
              Spacer(modifier = Modifier.width(8.dp))
              Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = "Sélectionné",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = "Format de réponse quand votre IA s’ouvre :",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        HandoffFormat.entries.forEach { format ->
          val selected = aiConfig.handoffFormat == format
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
              1.dp,
              if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(10.dp))
              .clickable { onSelectHandoffFormat(format) }
              .minimumInteractiveComponentSize()
              .testTag("handoff_format_${format.name.lowercase()}"),
          ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
              Text(
                text = format.shortLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = if (format == HandoffFormat.READABLE) "Aucun JSON affiché" else "Import structuré",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outline)
      Spacer(modifier = Modifier.height(14.dp))

      // Explicit 3-way distinction block
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Trois choses distinctes chez Google",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Spacer(modifier = Modifier.height(8.dp))
          GoogleDistinctionItem(
            title = "1. Compte Google (OAuth)",
            detail = "Sert à vous identifier, mais n’autorise aucune app tierce à utiliser votre forfait IA.",
          )
          Spacer(modifier = Modifier.height(5.dp))
          GoogleDistinctionItem(
            title = "2. Forfait Gemini (Google AI Pro / Ultra)",
            detail = "Réservé aux interfaces Google (app Gemini, web, AI Studio). Aucune API officielle ne permet à Angle d’y puiser directement.",
          )
          Spacer(modifier = Modifier.height(5.dp))
          GoogleDistinctionItem(
            title = "3. Quota de l’API Gemini (AI Studio / Cloud)",
            detail = "Système séparé, rattaché à votre propre projet Cloud (gratuit ou facturé à l’usage, limites RPM/TPM/RPD).",
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // SECTION 2: Zero-leaving in-app dossier via reader's own API key (Gemini, OpenAI, Claude, Custom)
      Text(
        text = "2. Rester 100 % dans Angle (ma propre clé API)",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(8.dp))
      Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("api_billing_warning"),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Text("Facturation API séparée", style = MaterialTheme.typography.titleSmall)
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            "Votre fournisseur peut vous facturer chaque dossier généré via l’API, selon le modèle et l’usage. Ces frais sont à votre charge et ne sont pas inclus dans votre abonnement ChatGPT, Gemini ou Claude. Un quota gratuit peut s’appliquer selon le fournisseur. Pour éviter les frais API, choisissez « Mon compte IA habituel ».",
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
      Spacer(modifier = Modifier.height(12.dp))

      if (aiConfig.isApiReady) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "${aiConfig.activeShortLabel} personnelle activée",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Clé enregistrée (chiffrée Android Keystore) : ${aiConfig.keySuffixHint}\nFournisseur : ${aiConfig.apiProvider.displayName}\nModèle : ${aiConfig.modelId}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(modifier = Modifier.height(12.dp))
            ProviderKeyLink(aiConfig.apiProvider, onOpenApiKeyUrl)
            var savedModelInput by remember(aiConfig.apiProvider, aiConfig.modelId) { mutableStateOf(aiConfig.modelId) }
            ProviderModelPicker(
              provider = aiConfig.apiProvider,
              draftKey = null,
              canLoad = true,
              value = savedModelInput,
              onValueChange = { savedModelInput = it },
              onListModels = onListModels,
              onOpenPricing = onOpenApiKeyUrl,
            )
            if (!errorMessage.isNullOrBlank()) {
              Text(errorMessage, color = MaterialTheme.colorScheme.error)
            }
            OutlinedButton(
              onClick = { onChangeSavedModel(savedModelInput) },
              enabled = savedModelInput.isNotBlank() && savedModelInput.trim() != aiConfig.modelId,
              modifier = Modifier.testTag("save_api_model"),
            ) { Text("Enregistrer le modèle") }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
              onClick = onRevokeAndWipe,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("revoke_ai_consent_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Retirer mon consentement et effacer la clé")
            }
          }
        }
      } else {
        Text(
          text = "Pour lire le dossier sans quitter Angle, utilisez votre propre clé API Gemini, OpenAI, Claude ou celle d’un fournisseur compatible OpenAI.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))

        ApiProvider.entries.forEach { provider ->
          val isChosen = selectedProvider == provider
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 6.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(
                if (isChosen) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
              )
              .clickable {
                if (provider != selectedProvider) {
                  apiKeyInput = ""
                  consentChecked = false
                  selectedProvider = provider
                  modelInput = provider.defaultModel
                }
              }
              .minimumInteractiveComponentSize()
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("api_provider_${provider.name.lowercase()}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = provider.displayName,
                style = MaterialTheme.typography.bodySmall.copy(
                  fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (provider.supportsBuiltInWebSearch) {
                Text(
                  text = "Recherche web intégrée incluse",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.secondary,
                )
              }
            }
            if (isChosen) {
              Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "Fournisseur sélectionné",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
        ProviderKeyLink(selectedProvider, onOpenApiKeyUrl)

        OutlinedTextField(
          value = apiKeyInput,
          onValueChange = { apiKeyInput = it },
          label = { Text(selectedProvider.keyLabel) },
          placeholder = { Text(selectedProvider.keyPlaceholder) },
          leadingIcon = {
            Icon(
              imageVector = Icons.Outlined.Key,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("byok_api_key_input"),
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (selectedProvider == ApiProvider.CUSTOM_OPENAI) {
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = customEndpointInput,
            onValueChange = { customEndpointInput = it },
            label = { Text("URL HTTPS de l’endpoint chat/completions") },
            placeholder = { Text("https://api.perplexity.ai/chat/completions") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.Top,
        ) {
          Checkbox(
            checked = consentChecked,
            onCheckedChange = { consentChecked = it },
            modifier = Modifier.testTag("byok_consent_checkbox"),
          )
          Text(
            text = "J’autorise Angle à envoyer le titre, la date, l’édition et les liens publics du sujet à mon propre compte API ${selectedProvider.displayName}, sans historique privé. Je peux retirer cet accord et effacer la clé à tout moment.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 10.dp),
          )
        }

        ProviderModelPicker(
          provider = selectedProvider,
          draftKey = apiKeyInput,
          canLoad = consentChecked && apiKeyInput.isNotBlank(),
          value = modelInput,
          onValueChange = { modelInput = it },
          onListModels = onListModels,
          onOpenPricing = onOpenApiKeyUrl,
        )

        if (!errorMessage.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
          onClick = {
            onSaveProviderKeyAndConsent(
              selectedProvider,
              apiKeyInput,
              consentChecked,
              modelInput,
              customEndpointInput,
            )
          },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("save_byok_key_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Shield,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Enregistrer localement et activer")
        }
      }
    }
  }
}

@Composable
private fun GoogleDistinctionItem(
  title: String,
  detail: String,
) {
  Column {
    Text(
      text = title,
      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
      text = detail,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}


@Composable
private fun ProviderKeyLink(provider: ApiProvider, onOpen: (String) -> Unit) {
  val url = provider.apiKeyUrl ?: return
  var failed by remember(url) { mutableStateOf(false) }
  OutlinedButton(
    onClick = {
      failed = try {
        onOpen(url)
        false
      } catch (_: IllegalArgumentException) {
        true
      }
    },
    modifier = Modifier.testTag("provider_api_key_link"),
  ) {
    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(modifier = Modifier.width(8.dp))
    Text("Obtenir une clé API")
  }
  if (failed) Text(url, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ProviderModelPicker(
  provider: ApiProvider,
  draftKey: String?,
  canLoad: Boolean,
  value: String,
  onValueChange: (String) -> Unit,
  onListModels: suspend (ApiProvider, String?, Boolean) -> ModelCatalogResult,
  onOpenPricing: (String) -> Unit,
) {
  var result by remember(provider, draftKey, canLoad) { mutableStateOf<ModelCatalogResult?>(null) }
  var attempts by remember(provider, draftKey, canLoad) { mutableStateOf(0) }
  var loading by remember(provider, draftKey, canLoad) { mutableStateOf(false) }
  var expanded by remember(provider, draftKey, canLoad) { mutableStateOf(false) }
  LaunchedEffect(provider, draftKey, canLoad, attempts) {
    if (attempts > 0 && canLoad && provider.supportsModelDiscovery) {
      loading = true
      expanded = false
      result = onListModels(provider, draftKey, canLoad)
      expanded = (result as? ModelCatalogResult.Available)?.models?.isNotEmpty() == true
      loading = false
    }
  }

  if (provider.supportsModelDiscovery) {
    val models = (result as? ModelCatalogResult.Available)?.models.orEmpty()
    if (models.isEmpty()) {
      OutlinedButton(
        onClick = { attempts += 1 },
        enabled = canLoad && !loading,
        modifier = Modifier.testTag("load_api_models"),
      ) { Text(if (loading) "Chargement…" else "Afficher mes modèles") }
    }
    if (models.isNotEmpty()) {
      Box {
        OutlinedButton(
          onClick = { expanded = true },
          modifier = Modifier.testTag("open_api_models"),
        ) { Text("Choisir un modèle ▾") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
          models.forEach { model ->
            DropdownMenuItem(
              text = {
                Column {
                  Text(model.label)
                  Text(model.id, style = MaterialTheme.typography.labelSmall)
                  ArticleCostEstimate.label(provider, model.id)?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall)
                  }
                }
              },
              onClick = { onValueChange(model.id); expanded = false },
              modifier = Modifier.testTag("api_model_${model.id}"),
            )
          }
        }
      }
      OutlinedButton(onClick = { result = null; attempts += 1 }, enabled = !loading) { Text("Actualiser la liste") }
    }
    val feedback = when (val current = result) {
      is ModelCatalogResult.Unavailable -> current.message
      is ModelCatalogResult.Available -> if (current.models.isEmpty()) "Aucun modèle compatible reconnu. Vous pouvez saisir un identifiant API." else null
      null -> if (!canLoad) "Saisissez votre clé et cochez l’accord pour afficher vos modèles." else null
    }
    if (feedback != null) Text(feedback, style = MaterialTheme.typography.bodySmall)
  }
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text("Modèle (identifiant API)") },
    singleLine = true,
    modifier = Modifier.fillMaxWidth().testTag("api_model_id"),
  )
  if (value.isNotBlank()) {
    Text(
      ArticleCostEstimate.label(provider, value) ?: "Estimation indisponible pour ce modèle.",
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.padding(top = 6.dp).testTag("api_model_article_cost"),
    )
  }
  val priceUrl = ArticleCostEstimate.pricingUrl(provider)
  if (priceUrl != null) {
    Text(
      ArticleCostEstimate.ASSUMPTIONS +
        if (provider == ApiProvider.GEMINI) " " + ArticleCostEstimate.GEMINI_ALLOWANCE else "",
      style = MaterialTheme.typography.bodySmall,
      modifier = Modifier.padding(top = 4.dp),
    )
    var unavailable by remember(priceUrl) { mutableStateOf(false) }
    TextButton(onClick = {
      unavailable = try {
        onOpenPricing(priceUrl)
        false
      } catch (_: IllegalArgumentException) {
        true
      }
    }) { Text("Tarifs officiels du fournisseur") }
    if (unavailable) Text(priceUrl, style = MaterialTheme.typography.bodySmall)
  }
}
