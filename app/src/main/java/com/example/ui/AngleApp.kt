package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AngleSampleCatalog
import com.example.data.ConsumerAiLauncher
import com.example.model.AngleTab
import com.example.model.ConsumerAiApp
import com.example.model.DeepDiveUiState
import com.example.model.HandoffFormat
import com.example.model.NewsCluster
import com.example.model.PendingClipboardDossier
import com.example.ui.components.AngleMasthead
import com.example.ui.components.CountryPickerSheet
import com.example.ui.components.DeepDiveInlineSection
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.components.MyAiConfigSheet
import com.example.ui.components.NewsClusterCard
import com.example.ui.components.openSafeExternalUrl

@Composable
fun AngleApp(viewModel: AngleViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val openStory = uiState.openStory
  val context = LocalContext.current

  LaunchedEffect(uiState.pendingLaunchEvent?.id) {
    val event = uiState.pendingLaunchEvent ?: return@LaunchedEffect
    ConsumerAiLauncher.launch(
      context = context,
      app = event.app,
      prompt = event.promptText,
      targetUrl = event.targetUrl,
    )
    viewModel.consumeLaunchEvent()
  }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.background,
    bottomBar = {
      NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
      ) {
        AngleTab.entries.forEach { tab ->
          val selected = uiState.selectedTab == tab && openStory == null
          NavigationBarItem(
            selected = selected,
            onClick = { viewModel.selectTab(tab) },
            icon = {
              Icon(
                imageVector = tabIcon(tab, selected),
                contentDescription = tab.label,
              )
            },
            label = {
              Text(
                text = tab.label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
              )
            },
            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
          )
        }
      }
    },
  ) { innerPadding ->
    if (openStory != null) {
      BackHandler { viewModel.closeStory() }
      ArticleDetailScreen(
        story = openStory,
        languageCode = uiState.selectedLanguage.code,
        isFavorite = openStory.id in uiState.favoriteIds,
        aiConfig = uiState.aiConfig,
        deepDiveState = uiState.currentDeepDiveState,
        pendingClipboardDossier = uiState.pendingClipboardDossier,
        onBack = viewModel::closeStory,
        onToggleFavorite = { viewModel.toggleFavorite(openStory.id) },
        onDeepDiveClick = { viewModel.onDeepDiveClicked(openStory) },
        onLaunchConsumerApp = { app -> viewModel.launchConsumerAiHandoff(openStory, app) },
        onSelectConsumerApp = viewModel::selectConsumerAiApp,
        onSelectHandoffFormat = viewModel::selectHandoffFormat,
        onOpenMyAiSheet = { viewModel.setShowMyAiSheet(true) },
        onOpenManualMode = { viewModel.openManualModeForStory(openStory) },
        onPromptCopied = { viewModel.markPromptCopied(openStory.id) },
        onJsonInputChanged = { viewModel.updateManualJsonInput(openStory.id, it) },
        onImportJson = { viewModel.importManualJson(openStory) },
        onImportPendingClipboard = { viewModel.importPendingClipboardDossier(openStory) },
        onImportClipboardNow = { raw -> viewModel.importRawClipboardDirectly(openStory, raw) },
        onDismissPendingClipboard = viewModel::dismissPendingClipboardDossier,
        onResetDossier = { viewModel.clearDeepDive(openStory.id) },
        modifier = Modifier.padding(innerPadding),
      )
    } else {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        AngleMasthead(
          selectedCountry = uiState.selectedCountry,
          selectedLanguage = uiState.selectedLanguage,
          aiConfig = uiState.aiConfig,
          onCountryClick = { viewModel.setShowCountryPicker(true) },
          onLanguageClick = { viewModel.setShowLanguagePicker(true) },
          onMyAiClick = { viewModel.setShowMyAiSheet(true) },
        )

        FeedContent(
          uiState = uiState,
          onStoryClick = viewModel::openStory,
          onToggleFavorite = viewModel::toggleFavorite,
          onToggleCountryFilter = viewModel::toggleCountryFilter,
        )
      }
    }
  }

  if (uiState.showCountryPicker) {
    CountryPickerSheet(
      selectedCountry = uiState.selectedCountry,
      onSelect = viewModel::selectCountry,
      onDismiss = { viewModel.setShowCountryPicker(false) },
    )
  }

  if (uiState.showLanguagePicker) {
    LanguagePickerSheet(
      selectedLanguage = uiState.selectedLanguage,
      onSelect = viewModel::selectLanguage,
      onDismiss = { viewModel.setShowLanguagePicker(false) },
    )
  }

  if (uiState.showMyAiSheet) {
    val uriHandler = LocalUriHandler.current
    MyAiConfigSheet(
      onOpenApiKeyUrl = uriHandler::openUri,
      aiConfig = uiState.aiConfig,
      errorMessage = uiState.aiConfigError,
      onSelectConsumerApp = viewModel::selectConsumerAiApp,
      onSelectHandoffFormat = viewModel::selectHandoffFormat,
      onSaveProviderKeyAndConsent = viewModel::saveProviderKeyWithConsent,
      onListModels = viewModel::listApiModels,
      onChangeSavedModel = viewModel::changeSavedApiModel,
      onRevokeAndWipe = viewModel::revokeAiConsentAndKey,
      onDismiss = { viewModel.setShowMyAiSheet(false) },
    )
  }
}

@Composable
private fun FeedContent(
  uiState: AngleUiState,
  onStoryClick: (String) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onToggleCountryFilter: () -> Unit,
) {
  val stories = uiState.visibleStories

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .widthIn(max = 640.dp),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = uiState.selectedTab.label,
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Lecture sans compte ni IA · ${uiState.selectedCountry.flag} ${uiState.selectedCountry.name} / ${uiState.selectedLanguage.shortLabel}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          if (uiState.selectedTab != AngleTab.FAVORITES) {
            FilterChip(
              selected = uiState.filterBySelectedCountry,
              onClick = onToggleCountryFilter,
              label = { Text(uiState.selectedCountry.code) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Public,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Édition locale de démonstration · Aucun dépôt web Angle connecté dans cet espace.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }
    }

    if (stories.isEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Outlined.BookmarkBorder,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(34.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = "Aucun article dans ${uiState.selectedTab.label}",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Enregistrez un sujet avec l’icône signet pour le retrouver ici sans compte.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(stories, key = { it.id }) { story ->
        NewsClusterCard(
          story = story,
          languageCode = uiState.selectedLanguage.code,
          isFavorite = story.id in uiState.favoriteIds,
          onClick = { onStoryClick(story.id) },
          onToggleFavorite = { onToggleFavorite(story.id) },
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArticleDetailScreen(
  story: NewsCluster,
  languageCode: String,
  isFavorite: Boolean,
  aiConfig: com.example.model.AiConfigState,
  deepDiveState: DeepDiveUiState,
  pendingClipboardDossier: PendingClipboardDossier?,
  onBack: () -> Unit,
  onToggleFavorite: () -> Unit,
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
  val context = LocalContext.current
  val edition = AngleSampleCatalog.countryByCode(story.editionCode)

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.testTag("article_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
          contentDescription = "Retour",
          tint = MaterialTheme.colorScheme.onBackground,
        )
      }

      Text(
        text = "${edition.flag} ${edition.name} · ${story.dateLabel}",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier.testTag("article_favorite_button"),
      ) {
        Icon(
          imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
          contentDescription = if (isFavorite) "Retirer des favoris" else "Ajouter aux favoris",
          tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
        )
      }
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 32.dp),
    ) {
      Image(
        painter = painterResource(id = story.imageRes),
        contentDescription = story.displayTitle(languageCode),
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 9f)
          .clip(RoundedCornerShape(14.dp)),
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = story.imageCredit,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = story.category.uppercase(),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "· ${story.sourceCount} sources regroupées",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = story.displayTitle(languageCode),
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.testTag("article_title"),
      )

      Spacer(modifier = Modifier.height(14.dp))

      // Basic readable synthesis ALWAYS stays visible regardless of AI status, loading or quota errors
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("basic_synthesis_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = "SYNTHÈSE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = story.displaySummary(languageCode),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = "Médias regroupés",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(8.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        story.mediaLinks.forEach { link ->
          Surface(
            onClick = { openSafeExternalUrl(context, link.url) },
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "${link.name} · ${link.outletType}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.width(6.dp))
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Ouvrir ${link.name}",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      // Approfondir rendered DIRECTLY beneath the synthesis inside the article
      DeepDiveInlineSection(
        aiConfig = aiConfig,
        state = deepDiveState,
        pendingClipboardDossier = pendingClipboardDossier,
        onDeepDiveClick = onDeepDiveClick,
        onLaunchConsumerApp = onLaunchConsumerApp,
        onSelectConsumerApp = onSelectConsumerApp,
        onSelectHandoffFormat = onSelectHandoffFormat,
        onOpenMyAiSheet = onOpenMyAiSheet,
        onOpenManualMode = onOpenManualMode,
        onPromptCopied = onPromptCopied,
        onJsonInputChanged = onJsonInputChanged,
        onImportJson = onImportJson,
        onImportPendingClipboard = onImportPendingClipboard,
        onImportClipboardNow = onImportClipboardNow,
        onDismissPendingClipboard = onDismissPendingClipboard,
        onResetDossier = onResetDossier,
      )
    }
  }
}

private fun tabIcon(tab: AngleTab, selected: Boolean) = when (tab) {
  AngleTab.HEADLINES -> if (selected) Icons.Filled.Newspaper else Icons.Outlined.Newspaper
  AngleTab.UNDERREPORTED -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
  AngleTab.FAVORITES -> if (selected) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder
  AngleTab.FOR_YOU -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
}
