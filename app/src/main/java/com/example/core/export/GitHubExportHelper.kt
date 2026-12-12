package com.example.core.export

import android.content.Context
import com.example.BuildConfig

data class GitHubExportValidation(
  val isValid: Boolean,
  val normalizedRepoUrl: String = "",
  val errorMessage: String? = null,
)

data class GitHubExportBundleReport(
  val applicationId: String,
  val firebaseConfigEmbedded: Boolean,
  val defaultWebClientIdPresent: Boolean,
  val includedFiles: List<String>,
  val excludedSecretFiles: List<String>,
  val scriptCommand: String,
  val manualGitCommands: String,
  val shareableGuideText: String,
)

/**
 * Validates custom GitHub repository URLs strictly and produces a ready-to-run
 * export & push bundle guide that preserves `app/google-services.json`,
 * `firebase_applet_config.xml`, `debug.keystore.base64`, and the GitHub Actions APK workflow.
 */
object GitHubExportHelper {
  private val HTTPS_GITHUB_REGEX =
    Regex("^https://github\\.com/[A-Za-z0-9._-]+/[A-Za-z0-9._-]+(?:\\.git)?$")
  private val SSH_GITHUB_REGEX =
    Regex("^git@github\\.com:[A-Za-z0-9._-]+/[A-Za-z0-9._-]+(?:\\.git)?$")
  private val SAFE_BRANCH_REGEX =
    Regex("^[A-Za-z0-9._/-]{1,64}$")

  val INCLUDED_CRITICAL_FILES: List<String> =
    listOf(
      "app/google-services.json (Firebase & Google Sign-In)",
      "app/src/main/res/values/firebase_applet_config.xml",
      "debug.keystore.base64 (Matching SHA-1 signing key)",
      ".github/workflows/android-build.yml (Auto APK + Releases CI)",
      "scripts/export_github_bundle.sh (1-command bundle & push script)",
      ".env.example (Safe placeholder template)",
      "gradlew + gradle/wrapper/* (Pinned Gradle wrapper)",
    )

  val EXCLUDED_SECRET_FILES: List<String> =
    listOf(
      ".env (Local API keys stay private)",
      "local.properties (Machine-local SDK paths)",
      "*.keystore / *.jks (Raw private signing binaries)",
      "build/ & app/build/ (Generated cache artifacts)",
    )

  fun validateGitHubRepoUrl(rawUrl: String): GitHubExportValidation {
    val trimmed = rawUrl.trim()
    if (trimmed.isBlank()) {
      return GitHubExportValidation(
        isValid = false,
        errorMessage = "Enter a GitHub repository URL (e.g. https://github.com/username/mousomi-ai.git).",
      )
    }
    if (trimmed.contains("..") || trimmed.any { it.isWhitespace() }) {
      return GitHubExportValidation(
        isValid = false,
        errorMessage = "Repository URL cannot contain spaces or relative path segments.",
      )
    }
    val matchesHttps = HTTPS_GITHUB_REGEX.matches(trimmed)
    val matchesSsh = SSH_GITHUB_REGEX.matches(trimmed)
    if (!matchesHttps && !matchesSsh) {
      return GitHubExportValidation(
        isValid = false,
        errorMessage = "Use a valid GitHub URL: https://github.com/OWNER/REPO.git or git@github.com:OWNER/REPO.git",
      )
    }
    val normalized =
      if (trimmed.endsWith(".git")) trimmed else "$trimmed.git"
    return GitHubExportValidation(
      isValid = true,
      normalizedRepoUrl = normalized,
    )
  }

  fun sanitizeBranchName(rawBranch: String): String {
    val trimmed = rawBranch.trim()
    if (trimmed.isBlank() || trimmed.contains("..") || trimmed.startsWith("-")) {
      return "main"
    }
    return if (SAFE_BRANCH_REGEX.matches(trimmed)) trimmed else "main"
  }

  fun detectFirebaseEmbeddedInApp(context: Context): Pair<Boolean, Boolean> {
    val res = context.resources
    val pkg = context.packageName
    val webClientResId = res.getIdentifier("default_web_client_id", "string", pkg)
    val appIdResId = res.getIdentifier("google_app_id", "string", pkg)
    val webClient =
      if (webClientResId != 0) runCatching { context.getString(webClientResId) }.getOrDefault("") else ""
    val appId =
      if (appIdResId != 0) runCatching { context.getString(appIdResId) }.getOrDefault("") else ""
    val hasAppId = appId.isNotBlank() && !appId.contains("placeholder", ignoreCase = true)
    val hasWebClient = webClient.contains(".apps.googleusercontent.com", ignoreCase = true)
    return hasAppId to hasWebClient
  }

  fun buildExportReport(
    repoUrl: String,
    branchName: String,
    firebaseConfigEmbedded: Boolean,
    defaultWebClientIdPresent: Boolean,
  ): GitHubExportBundleReport {
    val validation = validateGitHubRepoUrl(repoUrl)
    val safeBranch = sanitizeBranchName(branchName)
    val targetRepo =
      if (validation.isValid) validation.normalizedRepoUrl else "https://github.com/YOUR_USERNAME/YOUR_REPO.git"

    val scriptCmd =
      "chmod +x scripts/export_github_bundle.sh && " +
        "./scripts/export_github_bundle.sh --push '$targetRepo' --branch '$safeBranch'"

    val manualGit =
      """
      # 1) Create clean zip bundle (preserves app/google-services.json, excludes .env)
      chmod +x scripts/export_github_bundle.sh
      ./scripts/export_github_bundle.sh --out dist/mousomi-ai-github-bundle.zip

      # 2) Or push directly to your custom GitHub repository:
      ./scripts/export_github_bundle.sh --push '$targetRepo' --branch '$safeBranch'

      # 3) After pushing, open GitHub -> Releases (latest) or Actions -> Mousomi-AI-debug-apk to download your APK.
      """.trimIndent()

    val guide =
      buildString {
        appendLine("Mousomi AI — Custom GitHub Repository Export & APK Build Guide")
        appendLine("Application ID: ${BuildConfig.APPLICATION_ID}")
        appendLine("Firebase google-services.json status: ${if (firebaseConfigEmbedded) "Embedded & Verified" else "Check app/google-services.json"}")
        appendLine("Google Sign-In Web Client ID: ${if (defaultWebClientIdPresent) "Present" else "Check Firebase OAuth config"}")
        appendLine()
        appendLine("Included Files:")
        INCLUDED_CRITICAL_FILES.forEach { appendLine("  + $it") }
        appendLine()
        appendLine("Excluded Private Files:")
        EXCLUDED_SECRET_FILES.forEach { appendLine("  - $it") }
        appendLine()
        appendLine("One-Command Bundle & Push:")
        appendLine(manualGit)
      }

    return GitHubExportBundleReport(
      applicationId = BuildConfig.APPLICATION_ID,
      firebaseConfigEmbedded = firebaseConfigEmbedded,
      defaultWebClientIdPresent = defaultWebClientIdPresent,
      includedFiles = INCLUDED_CRITICAL_FILES,
      excludedSecretFiles = EXCLUDED_SECRET_FILES,
      scriptCommand = scriptCmd,
      manualGitCommands = manualGit,
      shareableGuideText = guide,
    )
  }
}
