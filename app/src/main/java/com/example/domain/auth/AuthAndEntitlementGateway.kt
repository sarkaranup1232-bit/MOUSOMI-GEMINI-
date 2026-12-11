package com.example.domain.auth

import android.app.Activity
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AuthUserSession(
  val uid: String = "",
  val isSignedIn: Boolean = false,
  val isGuest: Boolean = false,
  val displayName: String = "Mousomi User",
  val email: String? = null,
  val photoUrl: String? = null,
  val entitlementTier: EntitlementTier = EntitlementTier.LOCAL_BYOK,
)

fun resolveGreetingFirstName(session: AuthUserSession?): String? {
  if (session == null || !session.isSignedIn || session.isGuest) return null
  val rawName = session.displayName.trim()
  val isGeneric =
    rawName.isBlank() ||
      rawName.equals("Mousomi User", ignoreCase = true) ||
      rawName.equals("Guest User", ignoreCase = true) ||
      rawName.equals("HACKER", ignoreCase = true) ||
      "@" in rawName
  if (!isGeneric) {
    val firstToken =
      rawName
        .split(Regex("\\s+"))
        .firstOrNull()
        ?.trim(',', '.', '!', '?', ';', ':')
        ?.takeIf { it.isNotBlank() }
    if (firstToken != null) {
      return firstToken.replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
      }
    }
  }
  val emailLocal = session.email?.substringBefore('@')?.trim().orEmpty()
  if (emailLocal.isBlank()) return null
  val rawToken =
    emailLocal
      .split(Regex("[._+-]+"))
      .firstOrNull { it.isNotBlank() }
      ?: return null
  val alphaStripped = rawToken.replace(Regex("\\d+$"), "")
  val cleanToken = if (alphaStripped.length >= 2) alphaStripped else rawToken
  return cleanToken
    .takeIf { it.isNotBlank() }
    ?.lowercase(Locale.getDefault())
    ?.replaceFirstChar { it.titlecase(Locale.getDefault()) }
}

enum class EntitlementTier(val label: String) {
  LOCAL_BYOK("Multi-Model Engine"),
  MANAGED_CLOUD("Cloud Sync & AI Logic"),
}

sealed interface GoogleSignInOutcome {
  data class Success(val session: AuthUserSession) : GoogleSignInOutcome
  data object Cancelled : GoogleSignInOutcome
  data class Error(val message: String) : GoogleSignInOutcome
}

interface OptionalAuthGateway {
  fun isGoogleSignInConfigured(): Boolean = true

  fun googleSignInConfigurationMessage(): String? = null

  fun observeSession(): Flow<AuthUserSession>

  fun getCurrentSession(): AuthUserSession

  suspend fun attemptSilentSignIn(activity: Activity? = null): Boolean = false

  suspend fun signInWithGoogle(activity: Activity): GoogleSignInOutcome =
    GoogleSignInOutcome.Error("Interactive sign-in not configured in this test gateway.")

  suspend fun enterGuestMode() {}

  fun registerBeforeSignOutHook(hook: () -> Unit) {}

  suspend fun signOut()
}

@Singleton
class DefaultNoOpAuthGateway @Inject constructor() : OptionalAuthGateway {
  private val sessionFlow = MutableStateFlow(AuthUserSession())

  override fun observeSession(): Flow<AuthUserSession> = sessionFlow.asStateFlow()

  override fun getCurrentSession(): AuthUserSession = sessionFlow.value

  override suspend fun enterGuestMode() {
    sessionFlow.value =
      AuthUserSession(
        uid = "guest_local",
        isSignedIn = false,
        isGuest = true,
        displayName = "Guest User",
        email = null,
        entitlementTier = EntitlementTier.LOCAL_BYOK,
      )
  }

  override suspend fun signOut() {
    sessionFlow.value = AuthUserSession()
  }
}
