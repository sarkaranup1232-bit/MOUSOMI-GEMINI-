package com.example

import com.example.analytics.parser.TabularDataParser
import com.example.core.device.AgentCommandIntent
import com.example.core.device.AssistantAgentCommandRouter
import com.example.core.device.InstalledAppRepository
import com.example.core.device.SocialIntegrationManager
import com.example.core.device.SocialPlatform
import com.example.core.voice.SpeechTextSanitizer
import com.example.domain.auth.AuthUserSession
import com.example.domain.auth.resolveGreetingFirstName
import com.example.domain.model.IntelligenceIntent
import com.example.domain.router.RealtimeIntelligenceRouter
import com.example.research.verification.FreshnessVerificationEngine
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserGreetingAndSocialRoutingTest {

  @Test
  fun `resolveGreetingFirstName returns user first name from Google displayName or email fallback`() {
    val fullProfile =
      AuthUserSession(
        uid = "u1",
        isSignedIn = true,
        isGuest = false,
        displayName = "Anup Sarkar",
        email = "anup.sarkar@gmail.com",
      )
    assertEquals("Anup", resolveGreetingFirstName(fullProfile))

    val emailOnly =
      AuthUserSession(
        uid = "u2",
        isSignedIn = true,
        isGuest = false,
        displayName = "Mousomi User",
        email = "rohit99.das@gmail.com",
      )
    assertEquals("Rohit", resolveGreetingFirstName(emailOnly))

    val guest =
      AuthUserSession(
        uid = "guest_local",
        isSignedIn = false,
        isGuest = true,
        displayName = "Guest User",
      )
    assertNull(resolveGreetingFirstName(guest))
  }

  @Test
  fun `telegram commands parse accurately in English and Bengali and resolve package alias`() {
    val named = SocialIntegrationManager.tryParseSocialCommand("send telegram message to Alice saying Hello there")
    assertNotNull(named)
    assertEquals(SocialPlatform.TELEGRAM, named!!.platform)
    assertEquals("Alice", named.recipientOrHandle)
    assertEquals("Hello there", named.captionOrMessage)

    val handle = SocialIntegrationManager.tryParseSocialCommand("telegram @mousomi_dev Check build status")
    assertNotNull(handle)
    assertEquals(SocialPlatform.TELEGRAM, handle!!.platform)
    assertEquals("@mousomi_dev", handle.recipientOrHandle)
    assertEquals("Check build status", handle.captionOrMessage)

    val bengali = SocialIntegrationManager.tryParseSocialCommand("টেলিগ্রামে মেসেজ পাঠাও আজকে মিটিং আছে")
    assertNotNull(bengali)
    assertEquals(SocialPlatform.TELEGRAM, bengali!!.platform)
    assertTrue(bengali.captionOrMessage.contains("মিটিং"))

    assertEquals("org.telegram.messenger", InstalledAppRepository.knownAppPackageForAlias("telegram"))
    assertEquals("org.telegram.messenger", InstalledAppRepository.knownAppPackageForAlias("টেলিগ্রাম"))
  }

  @Test
  fun `command router handles Bengali Telegram launch, torch, maps, and latest YouTube search intent`() {
    val router = AssistantAgentCommandRouter()
    val openTg = router.classify("টেলিগ্রাম খোলো")
    assertTrue(openTg is AgentCommandIntent.OpenTargetOrSetting)

    val torchOn = router.classify("টর্চ জ্বালাও")
    assertEquals(AgentCommandIntent.ToggleTorch(true), torchOn)

    val mapsRoute = router.classify("হাওড়া স্টেশন যাওয়ার রাস্তা দেখাও")
    assertTrue(mapsRoute is AgentCommandIntent.NavigateMaps)

    val freshness = FreshnessVerificationEngine()
    assertTrue(freshness.isTimeSensitive("latest youtube video on AI agents"))
    assertTrue(freshness.isTimeSensitive("আজকের সর্বশেষ নিউজ"))

    val intelRouter = RealtimeIntelligenceRouter(TabularDataParser(Json { ignoreUnknownKeys = true }))
    assertEquals(
      IntelligenceIntent.LIVE_SEARCH,
      intelRouter.classifyIntent(
        prompt = "latest youtube video on Kotlin Compose",
        hasImages = false,
        attachments = emptyList(),
      ),
    )
    assertEquals(
      IntelligenceIntent.LIVE_SEARCH,
      intelRouter.classifyIntent(
        prompt = "আজকের খবর দেখাও",
        hasImages = false,
        attachments = emptyList(),
      ),
    )
  }

  @Test
  fun `natural cloud neural voices outscore synthetic robotic TTS candidates`() {
    val cloudNeural =
      SpeechTextSanitizer.scoreVoiceCandidate(
        voiceName = "bn-in-x-bnf-neural",
        localeLanguage = "bn",
        targetLanguage = "bn",
        desiredMale = false,
        isNetworkRequired = true,
        qualityScore = 500,
        latencyScore = 250,
        localeCountry = "IN",
        targetCountry = "IN",
      )
    val localBasic =
      SpeechTextSanitizer.scoreVoiceCandidate(
        voiceName = "bn-in-x-bnf-local",
        localeLanguage = "bn",
        targetLanguage = "bn",
        desiredMale = false,
        isNetworkRequired = false,
        qualityScore = 300,
        latencyScore = 150,
        localeCountry = "IN",
        targetCountry = "IN",
      )
    assertTrue("Expected Cloud Neural voice to outscore basic local voice", cloudNeural > localBasic)
  }
}
