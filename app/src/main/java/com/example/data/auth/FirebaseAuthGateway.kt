package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.res.Resources
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.domain.auth.AuthUserSession
import com.example.domain.auth.EntitlementTier
import com.example.domain.auth.GoogleSignInOutcome
import com.example.domain.auth.OptionalAuthGateway
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Singleton
class FirebaseAuthGateway @Inject constructor(
  @ApplicationContext private val context: Context,
) : OptionalAuthGateway {

  private val auth: FirebaseAuth? by lazy {
    runCatching {
      val appContext = context.applicationContext
      if (FirebaseApp.getApps(appContext).isEmpty()) {
        FirebaseApp.initializeApp(appContext)
      }
      Firebase.auth
    }.getOrNull()
  }

  private val credentialManager: CredentialManager by lazy { CredentialManager.create(context) }
  private val beforeSignOutHooks = CopyOnWriteArrayList<() -> Unit>()
  private val signInInFlight = AtomicBoolean(false)

  private val sessionFlow = MutableStateFlow(AuthUserSession())
  private var listenerRegistered = false

  private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
    val user = firebaseAuth.currentUser
    if (user != null || !sessionFlow.value.isGuest) {
      sessionFlow.value = user.toSession()
    }
  }

  private fun ensureListener() {
    if (!listenerRegistered) {
      synchronized(this) {
        if (!listenerRegistered) {
          runCatching {
            val firebaseAuth = auth ?: return@runCatching
            val user = firebaseAuth.currentUser
            if (user != null || !sessionFlow.value.isGuest) {
              sessionFlow.value = user.toSession()
            }
            firebaseAuth.addAuthStateListener(authListener)
            listenerRegistered = true
          }.onFailure { e ->
            Log.w("Auth", "FirebaseAuth listener init deferred: ${e.message}")
          }
        }
      }
    }
  }

  override fun isGoogleSignInConfigured(): Boolean = googleSignInConfigurationMessage() == null

  override fun googleSignInConfigurationMessage(): String? {
    if (auth == null) {
      return "Firebase is not configured in this build (google-services.json missing). " +
        "Google Sign-In is unavailable until built with a valid google-services.json; you can still continue without signing in."
    }
    val clientId = resolveWebClientId()
    if (clientId == null) {
      return "Google Sign-In configuration missing (default_web_client_id not generated). " +
        "Ensure google-services.json matches com.aistudio.mousomiai.xkmzpq and includes an OAuth Web Client ID (client_type 3)."
    }
    if (!isValidWebClientId(clientId)) {
      return "Google Sign-In configuration is a placeholder or invalid client ID. " +
        "Rebuild with a real google-services.json containing an OAuth Web Client ID."
    }
    return null
  }

  override fun observeSession(): Flow<AuthUserSession> {
    ensureListener()
    return sessionFlow.asStateFlow()
  }

  override fun getCurrentSession(): AuthUserSession {
    ensureListener()
    return sessionFlow.value
  }

  override suspend fun enterGuestMode() {
    ensureListener()
    sessionFlow.value =
      AuthUserSession(
        uid = "guest_local",
        isSignedIn = false,
        isGuest = true,
        displayName = "Guest User",
        email = null,
        photoUrl = null,
        entitlementTier = EntitlementTier.LOCAL_BYOK,
      )
  }

  override suspend fun attemptSilentSignIn(activity: Activity?): Boolean {
    ensureListener()
    if (sessionFlow.value.isGuest) return false
    val firebaseAuth = auth ?: return false
    if (firebaseAuth.currentUser != null) {
      sessionFlow.value = firebaseAuth.currentUser.toSession()
      return true
    }
    val hostActivity = activity ?: return false
    if (!isGooglePlayServicesReady(hostActivity)) return false
    val clientId = resolveWebClientId()?.takeIf(::isValidWebClientId) ?: return false
    val googleIdOption = GetGoogleIdOption.Builder()
      .setFilterByAuthorizedAccounts(true)
      .setServerClientId(clientId)
      .setAutoSelectEnabled(true)
      .build()
    val request = GetCredentialRequest.Builder()
      .addCredentialOption(googleIdOption)
      .build()
    return try {
      val cred = credentialManager.getCredential(hostActivity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        sessionFlow.value = firebaseAuth.currentUser.toSession()
        true
      } else {
        false
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.d("Auth", "Silent sign-in unavailable: ${e.message}")
      false
    }
  }

  override suspend fun signInWithGoogle(activity: Activity): GoogleSignInOutcome {
    ensureListener()
    val configError = googleSignInConfigurationMessage()
    if (configError != null) {
      return GoogleSignInOutcome.Error(configError)
    }
    if (!isGooglePlayServicesReady(activity)) {
      return GoogleSignInOutcome.Error(
        "Google Play Services is unavailable or outdated on this device. Update Google Play Services and try again."
      )
    }
    val firebaseAuth = auth
      ?: return GoogleSignInOutcome.Error("Firebase Auth is not initialized (google-services.json missing).")
    val clientId = resolveWebClientId()?.takeIf(::isValidWebClientId)
      ?: return GoogleSignInOutcome.Error(
        "Google Sign-In configuration missing or invalid: default_web_client_id not found."
      )
    if (!signInInFlight.compareAndSet(false, true)) {
      return GoogleSignInOutcome.Cancelled
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
      .addCredentialOption(signInOption)
      .build()

    return try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        if (token.isBlank()) {
          return GoogleSignInOutcome.Error("Google returned an empty ID token. Please try again.")
        }
        firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        val updated = firebaseAuth.currentUser.toSession()
        sessionFlow.value = updated
        GoogleSignInOutcome.Success(updated)
      } else {
        GoogleSignInOutcome.Error("Unexpected credential type returned by Credential Manager.")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      GoogleSignInOutcome.Cancelled
    } catch (e: NoCredentialException) {
      Log.w("Auth", "No Google account available in Credential Manager", e)
      GoogleSignInOutcome.Error(
        "No Google account is signed in on this device. Add a Google account in Android Settings and try again."
      )
    } catch (e: GetCredentialException) {
      Log.e("Auth", "Credential Manager error during Google Sign-In", e)
      GoogleSignInOutcome.Error(
        e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
          ?: e.localizedMessage
          ?: "Google Sign-In failed on this device."
      )
    } catch (e: FirebaseNetworkException) {
      Log.w("Auth", "Network error during Firebase Google Sign-In", e)
      GoogleSignInOutcome.Error(
        "Network error while verifying your Google account. Check your internet connection and try again."
      )
    } catch (e: FirebaseAuthException) {
      Log.e("Auth", "FirebaseAuth error code=${e.errorCode}", e)
      GoogleSignInOutcome.Error(mapFirebaseAuthError(e))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      GoogleSignInOutcome.Error(e.localizedMessage ?: "Google Sign-In failed.")
    } finally {
      signInInFlight.set(false)
    }
  }

  private fun isGooglePlayServicesReady(activity: Activity): Boolean =
    runCatching {
      GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(activity) ==
        ConnectionResult.SUCCESS
    }.getOrDefault(false)

  private fun mapFirebaseAuthError(error: FirebaseAuthException): String =
    when (error.errorCode) {
      "ERROR_INVALID_CREDENTIAL",
      "ERROR_USER_TOKEN_EXPIRED",
      "ERROR_INVALID_USER_TOKEN" ->
        "Your Google session expired or is invalid. Please sign in again."
      "ERROR_USER_DISABLED" ->
        "This account has been disabled in Firebase Authentication."
      "ERROR_OPERATION_NOT_ALLOWED" ->
        "Google Sign-In provider is not enabled in Firebase Authentication Console."
      "ERROR_NETWORK_REQUEST_FAILED" ->
        "Network error during Google Sign-In. Check your connection and retry."
      else ->
        error.localizedMessage?.takeIf { it.isNotBlank() }
          ?: "Firebase authentication failed (${error.errorCode})."
    }

  override fun registerBeforeSignOutHook(hook: () -> Unit) {
    beforeSignOutHooks.add(hook)
  }

  override suspend fun signOut() {
    ensureListener()
    withContext(NonCancellable) {
      beforeSignOutHooks.forEach { hook ->
        runCatching { hook() }
      }
      try {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w("Auth", "Failed to clear credential state: ${e.message}")
      } finally {
        runCatching { auth?.signOut() }
        sessionFlow.value = AuthUserSession()
      }
    }
  }

  private fun resolveWebClientId(): String? =
    try {
      val resId =
        context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
      if (resId != 0) {
        context.getString(resId).trim().takeIf { it.isNotBlank() }
      } else {
        null
      }
    } catch (_: Resources.NotFoundException) {
      null
    } catch (_: Exception) {
      null
    }

  internal fun isValidWebClientId(clientId: String): Boolean {
    val normalized = clientId.trim()
    if (normalized.length < 20) return false
    val lower = normalized.lowercase()
    if (lower.startsWith("missing-") || lower.startsWith("your_") || lower.contains("placeholder")) {
      return false
    }
    return normalized.contains("-") && normalized.contains(".")
  }

  private fun FirebaseUser?.toSession(): AuthUserSession {
    if (this == null) return AuthUserSession()
    return AuthUserSession(
      uid = uid,
      isSignedIn = true,
      isGuest = false,
      displayName = displayName?.takeIf { it.isNotBlank() } ?: email ?: "Mousomi User",
      email = email,
      photoUrl = photoUrl?.toString(),
      entitlementTier = EntitlementTier.MANAGED_CLOUD,
    )
  }
}
