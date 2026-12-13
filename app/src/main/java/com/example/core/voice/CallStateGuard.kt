package com.example.core.voice

import android.content.Context
import android.media.AudioManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallStateGuard @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  fun isCallActive(): Boolean {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
    return when (am.mode) {
      AudioManager.MODE_IN_CALL,
      AudioManager.MODE_IN_COMMUNICATION,
      AudioManager.MODE_RINGTONE -> true
      else -> false
    }
  }
}
