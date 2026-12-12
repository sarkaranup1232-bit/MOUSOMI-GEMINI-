package com.example.core.device

import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AgentCommandIntent {
  data class StartScreenRecording(val rawCommand: String) : AgentCommandIntent
  data object StopScreenRecording : AgentCommandIntent
  data object CancelScreenRecording : AgentCommandIntent
  data object StartScreenShare : AgentCommandIntent
  data object StopScreenShare : AgentCommandIntent
  data class AnalyzeCurrentScreen(val question: String) : AgentCommandIntent
  data object StartScreenSelection : AgentCommandIntent
  data class OpenTargetOrSetting(val command: String) : AgentCommandIntent
  data class UnsupportedSilentToggle(
    val featureName: String,
    val explanation: String,
    val fallbackSettingsQuery: String?,
  ) : AgentCommandIntent
  data class ToggleTorch(val enable: Boolean?) : AgentCommandIntent
  data class NavigateMaps(val destination: String, val turnByTurn: Boolean) : AgentCommandIntent
  data class GenerateImage(val imagePrompt: String) : AgentCommandIntent
  data class ExecuteAgentTask(val rawCommand: String) : AgentCommandIntent
  data object WakeUpAssistant : AgentCommandIntent
  data object SleepStandby : AgentCommandIntent
  data object StartPhoneFinder : AgentCommandIntent
  data object StopPhoneFinder : AgentCommandIntent
  data object TriggerEmergencySos : AgentCommandIntent
  data class PlayYouTubeQueue(val query: String, val preferFavorites: Boolean = false) : AgentCommandIntent
  data class ShoppingSearch(val query: String, val platformHint: String? = null) : AgentCommandIntent
  data class OpenMiniAppBuilder(val requestedTemplate: String? = null) : AgentCommandIntent
}

/**
 * Classifies natural voice and text assistant commands into verified local agent actions vs
 * multimodal AI queries. Explicitly surfaces Android OS restrictions for silent system toggles
 * instead of pretending an action succeeded.
 */
@Singleton
class AssistantAgentCommandRouter @Inject constructor() {

  fun classify(rawInput: String): AgentCommandIntent? {
    val clean = rawInput.trim()
    if (clean.isEmpty()) return null
    val lower =
      clean
        .lowercase(Locale.US)
        .replace(Regex("[.!?]+$"), "")
        .trim()

    // 1. Screen Recording commands
    if (matchesAny(
        lower,
        "cancel screen recording",
        "cancel recording",
        "abort screen recording",
        "discard screen recording",
      )
    ) {
      return AgentCommandIntent.CancelScreenRecording
    }

    if (matchesAny(
        lower,
        "stop screen recording",
        "turn off screen recording",
        "end screen recording",
        "stop recording screen",
        "stop recording my screen",
        "stop recording",
      )
    ) {
      return AgentCommandIntent.StopScreenRecording
    }

    if (matchesAny(
        lower,
        "turn on screen recording",
        "start screen recording",
        "begin screen recording",
        "record screen",
        "record my screen",
        "enable screen recording",
        "can you record my screen",
        "please record my screen",
      ) ||
      (lower.contains("screen recording") &&
        (lower.contains("start") || lower.contains("turn on") || lower.contains("enable") || lower.contains("begin")))
    ) {
      return AgentCommandIntent.StartScreenRecording(clean)
    }

    // 2. Screen Share commands
    if (matchesAny(
        lower,
        "stop screen sharing",
        "stop sharing screen",
        "stop sharing my screen",
        "stop screen share",
        "turn off screen sharing",
        "turn off screen share",
        "end screen share",
      )
    ) {
      return AgentCommandIntent.StopScreenShare
    }

    if (matchesAny(
        lower,
        "share my screen",
        "share screen",
        "start screen sharing",
        "start screen share",
        "turn on screen share",
        "turn on screen sharing",
        "share screen with live",
      )
    ) {
      return AgentCommandIntent.StartScreenShare
    }

    // 3. Screen Selection / Area Drawing
    if (matchesAny(
        lower,
        "select screen",
        "screen select",
        "screen selection",
        "select on screen",
        "circle to search",
        "draw on screen",
        "select area on screen",
      ) ||
      lower.contains("select region on screen") ||
      lower.contains("highlight on screen") ||
      lower.contains("circle on screen") ||
      lower.contains("crop my screen") ||
      lower.contains("crop the screen") ||
      lower.contains("start screen selection")
    ) {
      return AgentCommandIntent.StartScreenSelection
    }

    // 4. Screen Analysis (only direct requests about currently displayed screen)
    if (matchesAny(
        lower,
        "analyze my screen",
        "analyze current screen",
        "analyze the screen",
        "what is on my screen",
        "what's on my screen",
        "whats on my screen",
        "explain what is on my screen",
        "read my screen",
        "describe my screen",
      ) ||
      lower.contains("on my screen right now")
    ) {
      return AgentCommandIntent.AnalyzeCurrentScreen(clean)
    }

    // 4.4. Wake-Word Activation commands (English + Bengali)
    if (matchesWakeUpPhrase(clean, lower)) {
      return AgentCommandIntent.WakeUpAssistant
    }

    // 4.5. Sleep / Low-Power Standby commands
    if (matchesAny(
        lower,
        "go to sleep",
        "sleep mode",
        "standby mode",
        "stop listening",
        "enter standby",
        "goodnight mousomi",
        "pause wake listening",
      ) ||
      "ঘুমিয়ে পড়ো" in clean ||
      "স্ট্যান্ডবাই" in clean
    ) {
      return AgentCommandIntent.SleepStandby
    }

    // 4.6. Emergency SOS commands
    if (matchesAny(
        lower,
        "emergency sos",
        "sos",
        "sos alert",
        "trigger sos",
        "emergency help",
        "call emergency",
        "i need emergency help",
        "help me emergency",
      ) || lower.contains("emergency sos") || "জরুরি সাহায্য" in clean
    ) {
      return AgentCommandIntent.TriggerEmergencySos
    }

    // 4.7. Phone Finder commands (English + Bengali)
    if (matchesAny(
        lower,
        "stop finding phone",
        "stop finding my phone",
        "found my phone",
        "i found my phone",
        "stop phone finder",
      ) ||
      "ফোন পেয়ে গেছি" in clean ||
      "ফোন খুঁজে পেয়েছি" in clean
    ) {
      return AgentCommandIntent.StopPhoneFinder
    }
    if (matchesAny(
        lower,
        "find my phone",
        "where is my phone",
        "ring my phone",
        "locate my phone",
        "phone finder",
        "where are you phone",
      ) ||
      lower.contains("find my phone") ||
      "আমার ফোন খুঁজে দাও" in clean ||
      "ফোন খুঁজে দাও" in clean ||
      "আমার ফোন কোথায়" in clean ||
      "ফোন কোথায়" in clean
    ) {
      return AgentCommandIntent.StartPhoneFinder
    }

    // 4.8. Mini-App / Tool Builder commands (strictly excluding Termux/CLI)
    if (detectMiniAppBuilderCommand(lower) != null) {
      return detectMiniAppBuilderCommand(lower)
    }

    // 4.9. Shopping Search & Product Comparison commands
    detectShoppingSearchCommand(clean, lower)?.let { return it }

    // 4.10. Extended YouTube Music Queue commands
    detectYouTubeQueueCommand(clean, lower)?.let { return it }

    // 5. Real Hardware Flashlight / Torch commands (English + Bengali)
    detectTorchCommand(clean, lower)?.let { return it }

    // 6. Real Google Maps / Bengali Route Navigation commands
    detectMapsCommand(clean, lower)?.let { return it }

    // 7. OS-restricted silent hardware/system toggles on Android 12+
    val silentToggleMatch = detectUnsupportedSilentToggle(lower)
    if (silentToggleMatch != null) {
      return silentToggleMatch
    }

    // 8. Voice / text AI Image Generation command
    MediaFileService.extractImageGenerationPrompt(clean)?.let { imgPrompt ->
      return AgentCommandIntent.GenerateImage(imgPrompt)
    }

    // 9. System Agent Commands (Volume, Media, Favorite Music, YouTube search, WhatsApp call,
    // Call History, Contact search, Battery/Device, Location, Files, Calendar, To-Do/Notes, Hotword check)
    if (isStructuredAgentTask(lower)) {
      return AgentCommandIntent.ExecuteAgentTask(clean)
    }

    // 10. Verified direct app launches, settings panels, alarms, maps, clipboard
    if (isDirectDeviceAction(lower)) {
      return AgentCommandIntent.OpenTargetOrSetting(clean)
    }

    return null
  }

  private fun detectMiniAppBuilderCommand(lower: String): AgentCommandIntent.OpenMiniAppBuilder? {
    val triggers =
      listOf(
        "build a mini app",
        "create a mini app",
        "open mini app",
        "mini app studio",
        "mini app builder",
        "create a pomodoro",
        "build a pomodoro",
        "create a habit tracker",
        "build a habit tracker",
        "create a calendar app",
        "build a calendar app",
        "create a calculator app",
        "build a calculator app",
        "create a checklist app",
        "build a custom app",
      )
    val isNaturalBuildRequest =
      ("build" in lower || "create" in lower || "make" in lower || "open" in lower) &&
        ("mini app" in lower ||
          "mini-app" in lower ||
          "pomodoro" in lower ||
          "habit tracker" in lower ||
          "calendar app" in lower ||
          "calculator app" in lower ||
          "checklist app" in lower ||
          "custom app" in lower)
    if (!isNaturalBuildRequest && triggers.none { it in lower }) return null
    val template =
      when {
        "pomodoro" in lower || "timer" in lower -> "POMODORO"
        "habit" in lower || "tracker" in lower -> "HABIT_TRACKER"
        "calendar" in lower || "agenda" in lower -> "CALENDAR_AGENDA"
        "calc" in lower || "tip" in lower || "unit" in lower -> "TIP_UNIT_CALC"
        "checklist" in lower || "todo" in lower -> "CUSTOM_CHECKLIST"
        else -> null
      }
    return AgentCommandIntent.OpenMiniAppBuilder(requestedTemplate = template)
  }

  private fun detectShoppingSearchCommand(clean: String, lower: String): AgentCommandIntent.ShoppingSearch? {
    val platform =
      when {
        "amazon" in lower -> "Amazon"
        "flipkart" in lower -> "Flipkart"
        "myntra" in lower -> "Myntra"
        "google shopping" in lower -> "Google Shopping"
        else -> null
      }
    val isShoppingVerb =
      lower.startsWith("shop for ") ||
        lower.startsWith("buy ") ||
        lower.startsWith("search product ") ||
        lower.startsWith("find price of ") ||
        lower.startsWith("compare prices for ") ||
        (platform != null && ("search" in lower || "find" in lower || "price" in lower || "best" in lower || "buy" in lower))
    if (!isShoppingVerb) return null
    val cleanedQuery =
      clean
        .replace(Regex("^(?:shop for|buy|search product|find price of|compare prices for|search|find)\\s+", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s+on\\s+(?:amazon|flipkart|myntra|google shopping)$", RegexOption.IGNORE_CASE), "")
        .trim()
    if (cleanedQuery.isBlank()) return null
    return AgentCommandIntent.ShoppingSearch(query = cleanedQuery, platformHint = platform)
  }

  fun matchesWakeUpPhrase(rawText: String, lowerText: String = rawText.lowercase(Locale.US), customWakePhrase: String = "Mousomi wake up"): Boolean {
    val normCustom = customWakePhrase.trim().lowercase(Locale.US)
    if (normCustom.isNotBlank() && lowerText.contains(normCustom)) return true
    return lowerText.contains("mousomi wake up") ||
      lowerText.contains("wake up mousomi") ||
      lowerText.contains("mousumi wake up") ||
      lowerText.contains("wake up mousumi") ||
      lowerText.contains("moushumi wake up") ||
      lowerText.contains("hey mousomi") ||
      rawText.contains("মৌসুমী ওয়েক আপ") ||
      rawText.contains("মৌসুমি ওয়েক আপ") ||
      rawText.contains("মৌসুমী জাগো") ||
      rawText.contains("মৌসুমী জেগে ওঠো")
  }

  private fun detectYouTubeQueueCommand(clean: String, lower: String): AgentCommandIntent.PlayYouTubeQueue? {
    if (matchesAny(lower, "open youtube queue", "youtube queue", "youtube music queue", "continuous music", "play continuous music")) {
      return AgentCommandIntent.PlayYouTubeQueue(query = "", preferFavorites = false)
    }
    val mentionsYouTubeOrQueue =
      "youtube" in lower || "queue" in lower || "continuous" in lower
    if (
      "আমার পছন্দের গান" in clean ||
      "পছন্দের গান" in clean ||
      (mentionsYouTubeOrQueue && (
        lower.contains("play my favorite song") ||
        lower.contains("play my favourite song") ||
        lower.contains("favorite songs") ||
        lower.contains("favourite songs")
      )) ||
      lower.contains("favorite songs on youtube")
    ) {
      return AgentCommandIntent.PlayYouTubeQueue(query = "", preferFavorites = true)
    }
    if ("ইউটিউবে" in clean && ("গান" in clean || "খুঁজে দাও" in clean || "চালাও" in clean)) {
      val q =
        clean
          .replace("ইউটিউবে", "")
          .replace("খুঁজে দাও", "")
          .replace("চালাও", "")
          .replace("আমার", "")
          .trim()
      return AgentCommandIntent.PlayYouTubeQueue(query = q.ifBlank { "Bengali popular songs" }, preferFavorites = q.isBlank())
    }
    if ((lower.startsWith("play ") || lower.startsWith("find ")) && ("playlist on youtube" in lower || "continuous" in lower || "on youtube music" in lower || "on youtube" in lower)) {
      val q =
        clean
          .replace(Regex("^(?:play|find)\\s+", RegexOption.IGNORE_CASE), "")
          .replace(Regex("\\s+on\\s+youtube(?:\\s+music)?$", RegexOption.IGNORE_CASE), "")
          .trim()
      if (q.isNotBlank()) {
        return AgentCommandIntent.PlayYouTubeQueue(query = q)
      }
    }
    return null
  }

  private fun detectTorchCommand(clean: String, lower: String): AgentCommandIntent.ToggleTorch? {
    val isTorchMention =
      "flashlight" in lower ||
        "torch" in lower ||
        "টর্চ" in clean ||
        "ফ্ল্যাশলাইট" in clean
    if (!isTorchMention) return null

    val isOff =
      "turn off" in lower || "switch off" in lower || "disable" in lower || lower.endsWith(" off") ||
        "বন্ধ" in clean || "অফ" in clean || "নিভিয়ে" in clean || "নিভাও" in clean
    val isOn =
      "turn on" in lower || "switch on" in lower || "enable" in lower || lower.endsWith(" on") ||
        "জ্বালাও" in clean || "চালু" in clean || "অন করো" in clean || "জ্বালা" in clean

    return AgentCommandIntent.ToggleTorch(
      enable = when {
        isOff -> false
        isOn -> true
        else -> null
      }
    )
  }

  private fun detectMapsCommand(clean: String, lower: String): AgentCommandIntent.NavigateMaps? {
    val turnByTurn =
      lower.startsWith("navigate to ") ||
        lower.startsWith("take me to ") ||
        lower.startsWith("guide me to ") ||
        lower.startsWith("directions to ") ||
        lower.startsWith("route to ") ||
        "যাওয়ার রাস্তা" in clean ||
        "রাস্তা দেখাও" in clean ||
        "কিভাবে যাব" in clean ||
        "কীভাবে যাব" in clean ||
        "দিকনির্দেশ" in clean ||
        "ম্যাপস অন" in clean ||
        "ম্যাপ অন" in clean ||
        "google maps" in lower

    val englishPrefixes =
      listOf("navigate to ", "take me to ", "guide me to ", "directions to ", "find on maps ", "route to ", "open maps for ", "open google maps to ")
    englishPrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
      val dest = clean.drop(prefix.length).trim()
      if (dest.isNotBlank() && dest.lowercase(Locale.US) != "settings") {
        return AgentCommandIntent.NavigateMaps(destination = dest, turnByTurn = turnByTurn)
      }
    }

    val bengaliMarkers =
      listOf(
        "যাওয়ার রাস্তা দেখাও",
        "যাবার রাস্তা দেখাও",
        "যাওয়ার রাস্তা",
        "রাস্তা দেখাও",
        "কিভাবে যাব",
        "কীভাবে যাব",
        "ম্যাপে দেখাও",
        "গুগল ম্যাপস অন করে দাও",
        "ম্যাপস অন করে দাও",
        "ম্যাপ অন করে দাও",
      )
    val matchedMarker = bengaliMarkers.firstOrNull { it in clean }
    if (matchedMarker != null) {
      val dest =
        clean
          .replace(matchedMarker, "")
          .replace("এ ", " ")
          .replace("তে ", " ")
          .replace("আমি", "")
          .replace("যাব", "")
          .trim()
          .ifBlank { clean }
      return AgentCommandIntent.NavigateMaps(destination = dest, turnByTurn = true)
    }
    return null
  }

  private fun isStructuredAgentTask(lower: String): Boolean {
    if (lower.length > 140) return false
    return when {
      // Hotword / Wake-word capability inquiry
      ("wake word" in lower || "hotword" in lower || "always listening" in lower || "hey mousomi" in lower) &&
        ("enable" in lower || "support" in lower || "work" in lower || "check" in lower || "status" in lower || "can you" in lower) -> true
      // Volume controls
      "volume" in lower && ("up" in lower || "down" in lower || "increase" in lower || "decrease" in lower ||
        "raise" in lower || "lower" in lower || "set" in lower || "mute" in lower || "unmute" in lower ||
        "check" in lower || "what is" in lower) -> true
      lower == "mute" || lower == "unmute" -> true
      // Media playback controls
      matchesAny(
        lower,
        "pause music",
        "pause media",
        "pause audio",
        "play music",
        "resume music",
        "resume media",
        "next song",
        "next track",
        "skip track",
        "skip song",
        "previous song",
        "previous track",
        "stop music",
        "stop media",
      ) -> true
      // Favorite music & playback intents (queries, play, show, remove — NOT "my favorite song is ..." statements)
      lower.startsWith("play my fav") ||
        lower.startsWith("play a song by my fav") ||
        lower == "play favorite song" ||
        lower.startsWith("show my fav") ||
        lower.startsWith("what is my fav") ||
        lower.startsWith("what's my fav") ||
        lower.startsWith("who is my fav") ||
        ((lower.startsWith("remove ") || lower.startsWith("delete ")) &&
          ("from favorites" in lower || "from my favorites" in lower || "from favourites" in lower)) -> true
      lower.startsWith("play ") && (" on spotify" in lower || " on youtube" in lower) -> true
      // YouTube video search
      lower.startsWith("search youtube") || lower.startsWith("find on youtube") ||
        Regex("^search\\s+(?:videos?\\s+)?(?:for\\s+)?.+\\s+on\\s+youtube$").matches(lower) -> true
      // WhatsApp voice/video call
      "whatsapp call" in lower || "whatsapp video call" in lower ||
        ("call " in lower && "on whatsapp" in lower) -> true
      // Call history & Answer/End capability check
      lower == "open call history" || lower == "show call history" || lower == "open call log" ||
        lower == "show recent calls" || "answer the call" in lower || "end the call" in lower -> true
      // Contact search
      lower.startsWith("find contact ") || lower.startsWith("search contact ") ||
        lower.startsWith("lookup contact ") -> true
      // Battery & Device info
      lower == "check battery" || lower == "battery level" || lower == "what is my battery" ||
        lower == "what is my battery level" || lower == "device info" ||
        lower == "check device info" -> true
      // Foreground location
      lower == "where am i" || lower == "what is my location" || lower == "check my location" -> true
      // Files
      lower.startsWith("find file ") || lower.startsWith("search files") || lower.startsWith("search file ") -> true
      // Calendar & To-Do / Notes / Daily Schedule
      lower.startsWith("create calendar event") || lower.startsWith("add calendar event") ||
        lower.startsWith("schedule meeting") || lower.startsWith("add to-do ") ||
        lower.startsWith("add todo ") || lower.startsWith("take a note ") ||
        lower.startsWith("add note ") || lower.startsWith("add to my schedule ") ||
        lower == "show my notes" || lower == "show my todos" || lower == "show my to-dos" ||
        lower == "show my schedule" || lower == "show my daily schedule" -> true
      else -> false
    }
  }

  private fun detectUnsupportedSilentToggle(lower: String): AgentCommandIntent.UnsupportedSilentToggle? {
    val togglePrefix =
      Regex("^(?:please\\s+)?(?:can you\\s+)?(?:turn\\s+on|turn\\s+off|enable|disable|toggle|switch\\s+on|switch\\s+off)\\s+(.+)$")
        .find(lower)
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
        ?: return null

    return when {
      togglePrefix == "wifi" || togglePrefix == "wi-fi" ->
        AgentCommandIntent.UnsupportedSilentToggle(
          featureName = "Wi-Fi",
          explanation =
            "Android 12+ blocks third-party assistant apps from silently toggling Wi-Fi on or off. Opening Wi-Fi Settings so you can toggle it directly.",
          fallbackSettingsQuery = "wifi settings",
        )
      togglePrefix == "bluetooth" ->
        AgentCommandIntent.UnsupportedSilentToggle(
          featureName = "Bluetooth",
          explanation =
            "Android 12+ does not permit apps without privileged system signatures to silently toggle Bluetooth. Opening Bluetooth Settings for you.",
          fallbackSettingsQuery = "bluetooth settings",
        )
      togglePrefix.contains("airplane mode") || togglePrefix.contains("flight mode") ->
        AgentCommandIntent.UnsupportedSilentToggle(
          featureName = "Airplane Mode",
          explanation =
            "Android blocks non-system apps from toggling Airplane Mode silently for radio safety. Opening System Settings so you can change it.",
          fallbackSettingsQuery = "settings",
        )
      togglePrefix.contains("mobile data") || togglePrefix.contains("cellular") ||
        togglePrefix.contains("hotspot") ->
        AgentCommandIntent.UnsupportedSilentToggle(
          featureName = togglePrefix.replaceFirstChar { it.uppercase() },
          explanation =
            "Android restricts silent toggling of $togglePrefix to system settings. Opening Android Settings so you can toggle it directly.",
          fallbackSettingsQuery = "settings",
        )
      togglePrefix.contains("brightness") || togglePrefix.contains("dark mode") ->
        AgentCommandIntent.UnsupportedSilentToggle(
          featureName = togglePrefix.replaceFirstChar { it.uppercase() },
          explanation =
            "Direct silent control for $togglePrefix is restricted without privileged permissions. Opening Display Settings.",
          fallbackSettingsQuery = "display settings",
        )
      else -> null
    }
  }

  private fun isDirectDeviceAction(lower: String): Boolean {
    if (lower.length > 96) return false
    val actionPrefixes =
      listOf(
        "open ",
        "launch ",
        "start app ",
        "please open ",
        "can you open ",
        "please launch ",
        "find app ",
        "search app ",
        "copy ",
        "navigate to ",
        "directions to ",
        "find on maps ",
      )
    if (actionPrefixes.any { lower.startsWith(it) }) {
      val target =
        lower
          .removePrefix("please ")
          .removePrefix("can you ")
          .trim()
      if (target == "lens" || target == "open lens" || target == "open mousomi lens") return false
      if (target.startsWith("open a ") || target.startsWith("open the door") || target.startsWith("open discussion")) {
        return false
      }
      return true
    }
    if (lower.endsWith(" খোলো") || lower.endsWith(" ওপেন করো") || lower.endsWith(" চালু করো")) {
      return true
    }
    return lower == "open alarms" || lower == "open camera" || lower == "open settings" || lower == "open telegram"
  }

  private fun matchesAny(input: String, vararg phrases: String): Boolean =
    phrases.any { input == it || input.startsWith("$it ") }
}
