package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.AndroidKeystoreCredentialStore
import com.example.data.ConsumerAiLauncher
import com.example.data.MultiProviderByokResearchClient
import com.example.ui.AngleApp
import com.example.ui.AngleViewModel
import com.example.ui.theme.AngleTheme

class MainActivity : ComponentActivity() {
  private lateinit var viewModel: AngleViewModel

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val credentialStore = AndroidKeystoreCredentialStore(applicationContext)
    val factory = AngleViewModel.Factory(
      credentialStore = credentialStore,
      researchEngine = MultiProviderByokResearchClient(),
    )
    viewModel = ViewModelProvider(this, factory)[AngleViewModel::class.java]

    setContent {
      AngleTheme {
        AngleApp(viewModel = viewModel)
      }
    }
  }

  override fun onResume() {
    super.onResume()
    if (::viewModel.isInitialized) {
      viewModel.inspectClipboardForDossier(ConsumerAiLauncher.readClipboardText(this))
    }
  }
}
