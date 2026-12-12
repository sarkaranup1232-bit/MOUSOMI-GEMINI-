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
  val oneClickPushCommand: String = "",
  val actionsUrl: String = "",
  val releasesUrl: String = "",
)

/**
 * Validates custom GitHub repository URLs strictly and produces a ready-to-run
 * export & one-click push guide that preserves `app/google-services.json`,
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
      "app/google-services.json (Optional Firebase & Google Sign-In)",
      "app/src/main/res/values/firebase_applet_config.xml",
      "debug.keystore.base64 (Matching SHA-1 signing key)",
      ".github/workflows/android-build.yml (One-Click Auto APK + Releases CI)",
      "scripts/one_click_push.sh (1-command commit, push & APK trigger)",
      "scripts/export_github_bundle.sh (Clean zip bundle & push helper)",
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

  fun toWebRepoUrl(normalizedRepoUrl: String): String {
    val base = normalizedRepoUrl.removeSuffix(".git")
    return if (base.startsWith("git@github.com:")) {
      "https://github.com/${base.removePrefix("git@github.com:")}"
    } else {
      base
    }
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
    val webUrl = if (validation.isValid) toWebRepoUrl(targetRepo) else ""
    val actionsUrl = if (webUrl.isNotBlank()) "$webUrl/actions" else ""
    val releasesUrl = if (webUrl.isNotBlank()) "$webUrl/releases/tag/latest" else ""

    val oneClickCmd =
      "chmod +x scripts/one_click_push.sh scripts/export_github_bundle.sh && " +
        "./scripts/one_click_push.sh '$targetRepo' '$safeBranch'"

    val scriptCmd =
      "chmod +x scripts/export_github_bundle.sh && " +
        "./scripts/export_github_bundle.sh --push '$targetRepo' --branch '$safeBranch' --force"

    val manualGit =
      """
      # 1) One-Click Push & Auto APK Build (recommended):
      $oneClickCmd

      # 2) Or build a clean snapshot zip / force-push bundle:
      ./scripts/export_github_bundle.sh --out dist/mousomi-ai-github-bundle.zip
      ./scripts/export_github_bundle.sh --push '$targetRepo' --branch '$safeBranch' --force

      # 3) Download built APK: GitHub -> Releases (latest) or Actions -> Mousomi-AI-debug-apk
      """.trimIndent()

    val guide =
      buildString {
        appendLine("Mousomi AI — One-Click GitHub Push & APK Build Guide")
        appendLine("Application ID: ${BuildConfig.APPLICATION_ID}")
        appendLine("Firebase google-services.json status: ${if (firebaseConfigEmbedded) "Embedded & Verified" else "Optional (Debug APK builds cleanly; add GOOGLE_SERVICES_JSON_BASE64 for Firebase)"}")
        appendLine("Google Sign-In Web Client ID: ${if (defaultWebClientIdPresent) "Present" else "Optional until Firebase configured"}")
        appendLine()
        appendLine("Included Files:")
        INCLUDED_CRITICAL_FILES.forEach { appendLine("  + $it") }
        appendLine()
        appendLine("Excluded Private Files:")
        EXCLUDED_SECRET_FILES.forEach { appendLine("  - $it") }
        appendLine()
        appendLine("One-Click Push & Auto APK Commands:")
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
      oneClickPushCommand = oneClickCmd,
      actionsUrl = actionsUrl,
      releasesUrl = releasesUrl,
    )
  }
}
