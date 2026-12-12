package com.example

import android.app.Application
import com.example.core.voice.VoiceController
import com.example.domain.repository.SettingsRepository
import com.google.firebase.FirebaseApp
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@HiltAndroidApp
class MousomiApplication : Application() {

  @Inject lateinit var settingsRepository: SettingsRepository
  @Inject lateinit var voiceController: VoiceController

  private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  override fun onCreate() {
    super.onCreate()
    runCatching {
      if (FirebaseApp.getApps(this).isEmpty()) {
        FirebaseApp.initializeApp(this)
      }
    }
    applicationScope.launch {
      runCatching {
        settingsRepository.observeSettings().collectLatest { settings ->
          voiceController.updateActiveSettings(settings)
        }
      }
    }
  }
}
