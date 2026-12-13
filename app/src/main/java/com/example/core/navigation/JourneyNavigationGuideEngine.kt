package com.example.core.navigation

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class JourneySpotHighlight(
  val title: String,
  val tag: String,
  val summary: String,
  val announced: Boolean = false,
)

data class LiveJourneyGuideState(
  val isActive: Boolean = false,
  val isAnalyzingRoute: Boolean = false,
  val destinationName: String = "",
  val resolvedAddress: String = "",
  val destinationLat: Double? = null,
  val destinationLng: Double? = null,
  val currentLat: Double? = null,
  val currentLng: Double? = null,
  val remainingDistanceMeters: Float? = null,
  val estimatedMinutesRemaining: Int? = null,
  val hasLocationPermission: Boolean = false,
  val preferBengaliNarration: Boolean = false,
  val routeOverview: String = "",
  val famousAndViralSpots: List<JourneySpotHighlight> = emptyList(),
  val lastSpokenAnnouncement: String = "",
  val nextSpotIndex: Int = 0,
  val statusNote: String = "",
)

/**
 * Advanced Live Google Maps Journey Analyzer & Real-Time GPS Voice Narrator:
 * - Resolves destination coordinates with Android [Geocoder]
 * - Launches real Google Maps turn-by-turn navigation (`google.navigation:q=...`)
 * - Tracks live Android GPS coordinates via [LocationManager] when location permission is granted
 * - Computes live remaining distance & ETA and periodically speaks updates + famous/viral spots aloud
 *   in natural Bengali or English while the user travels.
 */
@Singleton
class JourneyNavigationGuideEngine @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val _state = MutableStateFlow(LiveJourneyGuideState())
  val state: StateFlow<LiveJourneyGuideState> = _state.asStateFlow()

  private var locationManager: LocationManager? = null
  private var activeLocationListener: LocationListener? = null
  private var periodicAnnouncerJob: Job? = null
  private var lastAnnouncedDistanceMeters: Float? = null
  private var speakCallback: ((String) -> Unit)? = null

  fun hasLocationPermission(): Boolean {
    val fine =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  fun startJourney(
    destination: String,
    preferBengali: Boolean,
    onSpeakAnnouncement: (String) -> Unit,
  ) {
    val cleanDest = destination.trim()
    if (cleanDest.isBlank()) return
    stopJourney()
    speakCallback = onSpeakAnnouncement
    val locPerm = hasLocationPermission()

    _state.value =
      LiveJourneyGuideState(
        isActive = true,
        isAnalyzingRoute = true,
        destinationName = cleanDest,
        hasLocationPermission = locPerm,
        preferBengaliNarration = preferBengali,
        statusNote =
          if (locPerm) "GPS active • Launching Google Maps & analyzing route…"
          else "Location permission needed for live km updates • Launching Google Maps…",
      )

    val launched = launchGoogleMapsTurnByTurn(cleanDest)

    scope.launch {
      val resolved = geocodeDestination(cleanDest)
      if (resolved != null) {
        _state.value =
          _state.value.copy(
            destinationLat = resolved.first,
            destinationLng = resolved.second,
            resolvedAddress = resolved.third,
          )
      }
      if (locPerm) {
        startGpsTracking()
      }
      startPeriodicVoiceNarrator()
      if (!launched) {
        _state.value = _state.value.copy(statusNote = "Maps app not installed; showing route guidance & audio narrator.")
      }
    }
  }

  fun applyAnalyzedJourneyIntelligence(
    routeOverview: String,
    spots: List<JourneySpotHighlight>,
  ) {
    val current = _state.value
    if (!current.isActive) return
    val sanitizedSpots =
      if (spots.isNotEmpty()) spots
      else defaultFallbackSpots(current.destinationName, current.preferBengaliNarration)
    _state.value =
      current.copy(
        isAnalyzingRoute = false,
        routeOverview = routeOverview.trim(),
        famousAndViralSpots = sanitizedSpots,
        statusNote =
          if (current.hasLocationPermission) "Live GPS Journey Narrator active"
          else "Route highlights ready • Grant Location for live km/ETA updates",
      )
    speakLiveProgressUpdate(includeNextViralSpot = true)
  }

  fun parseSpotsFromAiResponse(destination: String, rawAiText: String, preferBengali: Boolean): Pair<String, List<JourneySpotHighlight>> {
    val lines =
      rawAiText
        .lines()
        .map { it.trim() }
        .filter { it.isNotBlank() }

    val spots = mutableListOf<JourneySpotHighlight>()
    val overviewLines = mutableListOf<String>()

    for (line in lines) {
      val cleanLine = line.removePrefix("-").removePrefix("*").removePrefix("•").trim()
      val numbered = cleanLine.replace(Regex("^\\d+[.)]\\s*"), "").trim()
      val isBullet = line.startsWith("-") || line.startsWith("*") || line.startsWith("•") || Regex("^\\d+[.)]\\s+").containsMatchIn(line)
      if (isBullet && numbered.length > 6 && spots.size < 6) {
        val parts = numbered.split(":", "—", " - ", limit = 2)
        val title = parts.first().replace("**", "").trim().take(64)
        val summary = parts.getOrNull(1)?.replace("**", "")?.trim()?.take(180).orEmpty()
        val tag =
          when {
            numbered.contains("viral", ignoreCase = true) || numbered.contains("ভাইরাল") -> "Viral Spot"
            numbered.contains("food", ignoreCase = true) || numbered.contains("cafe", ignoreCase = true) || numbered.contains("খাবার") -> "Food & Cafe"
            else -> "Famous Landmark"
          }
        if (title.isNotBlank()) {
          spots.add(
            JourneySpotHighlight(
              title = title,
              tag = tag,
              summary = summary.ifBlank { "Popular stop near $destination" },
            )
          )
        }
      } else if (overviewLines.size < 2 && !line.startsWith("#")) {
        overviewLines.add(line.replace("**", "").trim())
      }
    }

    val overview =
      overviewLines.joinToString(" ").take(260).ifBlank {
        if (preferBengali) "$destination এর পথে জনপ্রিয় ও ভাইরাল জায়গাগুলো বিশ্লেষণ করা হয়েছে।"
        else "Analyzed route and top famous & viral highlights toward $destination."
      }
    return overview to spots.ifEmpty { defaultFallbackSpots(destination, preferBengali) }
  }

  fun launchGoogleMapsTurnByTurn(destination: String): Boolean {
    val encoded = Uri.encode(destination.trim())
    val navUri = Uri.parse("google.navigation:q=$encoded&mode=d")
    val mapsIntent =
      Intent(Intent.ACTION_VIEW, navUri).apply {
        setPackage("com.google.android.apps.maps")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    val openedNative = runCatching { context.startActivity(mapsIntent); true }.getOrDefault(false)
    if (openedNative) return true

    val webIntent =
      Intent(
        Intent.ACTION_VIEW,
        Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$encoded&travelmode=driving"),
      ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(webIntent); true }.getOrDefault(false)
  }

  fun speakLiveProgressUpdate(includeNextViralSpot: Boolean = true) {
    val current = _state.value
    if (!current.isActive) return
    val distMeters = current.remainingDistanceMeters
    val etaMin = current.estimatedMinutesRemaining
    val spots = current.famousAndViralSpots
    val spotIdx = current.nextSpotIndex
    val nextSpot = if (includeNextViralSpot && spots.isNotEmpty()) spots[spotIdx % spots.size] else null

    val spoken =
      buildNarrationText(
        destination = current.destinationName,
        remainingMeters = distMeters,
        etaMinutes = etaMin,
        spot = nextSpot,
        preferBengali = current.preferBengaliNarration,
      )

    val updatedSpots =
      if (nextSpot != null) {
        spots.mapIndexed { i, item ->
          if (i == spotIdx % spots.size) item.copy(announced = true) else item
        }
      } else spots

    _state.value =
      current.copy(
        famousAndViralSpots = updatedSpots,
        nextSpotIndex = if (nextSpot != null) spotIdx + 1 else spotIdx,
        lastSpokenAnnouncement = spoken,
      )
    speakCallback?.invoke(spoken)
  }

  fun onLocationPermissionGranted() {
    if (_state.value.isActive && hasLocationPermission()) {
      _state.value = _state.value.copy(hasLocationPermission = true, statusNote = "Live GPS Journey Narrator active")
      startGpsTracking()
    }
  }

  fun stopJourney() {
    periodicAnnouncerJob?.cancel()
    periodicAnnouncerJob = null
    activeLocationListener?.let { listener ->
      runCatching { locationManager?.removeUpdates(listener) }
    }
    activeLocationListener = null
    lastAnnouncedDistanceMeters = null
    speakCallback = null
    if (_state.value.isActive) {
      _state.value = LiveJourneyGuideState(isActive = false)
    }
  }

  @SuppressLint("MissingPermission")
  private fun startGpsTracking() {
    if (!hasLocationPermission()) return
    val lm = (context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager) ?: return
    locationManager = lm

    runCatching {
      val lastKnown =
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
          .mapNotNull { provider -> runCatching { lm.getLastKnownLocation(provider) }.getOrNull() }
          .maxByOrNull { it.time }
      if (lastKnown != null) {
        updateCurrentLocation(lastKnown)
      }
    }

    val listener =
      LocationListener { loc ->
        updateCurrentLocation(loc)
      }
    activeLocationListener = listener

    scope.launch(Dispatchers.Main) {
      runCatching {
        if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
          lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 8_000L, 40f, listener, Looper.getMainLooper())
        }
        if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
          lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 12_000L, 80f, listener, Looper.getMainLooper())
        }
      }
    }
  }

  private fun updateCurrentLocation(location: Location) {
    val current = _state.value
    if (!current.isActive) return
    val dLat = current.destinationLat
    val dLng = current.destinationLng
    var remainingMeters: Float? = current.remainingDistanceMeters
    var etaMin: Int? = current.estimatedMinutesRemaining

    if (dLat != null && dLng != null) {
      val results = FloatArray(1)
      Location.distanceBetween(location.latitude, location.longitude, dLat, dLng, results)
      val straightDist = results[0].coerceAtLeast(0f)
      // Road factor (~1.22x straight-line distance) for realistic driving remaining km
      remainingMeters = straightDist * 1.22f
      val speedMps = if (location.hasSpeed() && location.speed > 2.5f) location.speed else 9.5f // ~34 km/h avg city/highway
      etaMin = ((remainingMeters / speedMps) / 60f).roundToInt().coerceAtLeast(1)
    }

    _state.value =
      current.copy(
        currentLat = location.latitude,
        currentLng = location.longitude,
        remainingDistanceMeters = remainingMeters,
        estimatedMinutesRemaining = etaMin,
      )

    // Auto-announce when user travels another 1.5 km closer or arrives within 250m
    if (remainingMeters != null) {
      val prev = lastAnnouncedDistanceMeters
      if (remainingMeters <= 250f && (prev == null || prev > 250f)) {
        lastAnnouncedDistanceMeters = remainingMeters
        val arrivedMsg =
          if (current.preferBengaliNarration) {
            "আপনি ${current.destinationName} এর খুব কাছাকাছি পৌঁছে গেছেন! যাত্রা শুভ হোক।"
          } else {
            "You have almost arrived at ${current.destinationName}! Safe travels."
          }
        _state.value = _state.value.copy(lastSpokenAnnouncement = arrivedMsg)
        speakCallback?.invoke(arrivedMsg)
      } else if (prev != null && (prev - remainingMeters) >= 1_500f) {
        lastAnnouncedDistanceMeters = remainingMeters
        speakLiveProgressUpdate(includeNextViralSpot = true)
      } else if (prev == null) {
        lastAnnouncedDistanceMeters = remainingMeters
      }
    }
  }

  private fun startPeriodicVoiceNarrator() {
    periodicAnnouncerJob?.cancel()
    periodicAnnouncerJob =
      scope.launch {
        while (isActive && _state.value.isActive) {
          delay(180_000L) // Speak a friendly route & viral landmark update every 3 minutes
          if (_state.value.isActive && !_state.value.isAnalyzingRoute) {
            speakLiveProgressUpdate(includeNextViralSpot = true)
          }
        }
      }
  }

  private suspend fun geocodeDestination(destination: String): Triple<Double, Double, String>? =
    withContext(Dispatchers.IO) {
      runCatching {
        @Suppress("DEPRECATION")
        val list = Geocoder(context, Locale.getDefault()).getFromLocationName(destination, 1)
        val first = list?.firstOrNull() ?: return@runCatching null
        val address = first.getAddressLine(0) ?: destination
        Triple(first.latitude, first.longitude, address)
      }.getOrNull()
    }

  private fun defaultFallbackSpots(destination: String, preferBengali: Boolean): List<JourneySpotHighlight> =
    if (preferBengali) {
      listOf(
        JourneySpotHighlight(
          title = "$destination প্রধান আকর্ষণ",
          tag = "Famous Landmark",
          summary = "এই এলাকার অন্যতম জনপ্রিয় ও দর্শনীয় জায়গা।",
        ),
        JourneySpotHighlight(
          title = "লোকাল ভাইরাল ফুড ও ক্যাফে",
          tag = "Viral Spot",
          summary = "যাত্রাপথে জনপ্রিয় স্থানীয় খাবার ও চা-কফির স্টপ।",
        ),
      )
    } else {
      listOf(
        JourneySpotHighlight(
          title = "$destination Main Landmark",
          tag = "Famous Landmark",
          summary = "Most visited attraction around your destination.",
        ),
        JourneySpotHighlight(
          title = "Popular Local Food & Photo Stop",
          tag = "Viral Spot",
          summary = "Well-loved stop along the route for travelers.",
        ),
      )
    }

  companion object {
    fun formatDistanceLabel(meters: Float?, preferBengali: Boolean): String {
      if (meters == null) return if (preferBengali) "দূরত্ব হিসাব হচ্ছে" else "Calculating distance"
      return if (meters >= 1000f) {
        val km = String.format(Locale.US, "%.1f", meters / 1000f)
        if (preferBengali) "$km কিলোমিটার বাকি" else "$km km remaining"
      } else {
        val m = meters.roundToInt().coerceAtLeast(10)
        if (preferBengali) "$m মিটার বাকি" else "$m meters remaining"
      }
    }

    fun buildNarrationText(
      destination: String,
      remainingMeters: Float?,
      etaMinutes: Int?,
      spot: JourneySpotHighlight?,
      preferBengali: Boolean,
    ): String {
      val distLabel = remainingMeters?.let { formatDistanceLabel(it, preferBengali) }
      return if (preferBengali) {
        buildString {
          append("$destination এর পথে ")
          if (distLabel != null) {
            append("আর প্রায় $distLabel")
            if (etaMinutes != null) append(", সময় লাগতে পারে প্রায় $etaMinutes মিনিট। ")
            else append("। ")
          } else {
            append("গুগল ম্যাপস চালু করা হয়েছে। ")
          }
          if (spot != null) {
            append("পথে একটি দারুণ জায়গা আছে: ${spot.title} — ${spot.summary}")
          }
        }.trim()
      } else {
        buildString {
          append("Heading to $destination. ")
          if (distLabel != null) {
            append("About $distLabel")
            if (etaMinutes != null) append(", roughly $etaMinutes minutes away. ")
            else append(". ")
          }
          if (spot != null) {
            append("Notable highlight along the way: ${spot.title}. ${spot.summary}")
          }
        }.trim()
      }
    }
  }
}
