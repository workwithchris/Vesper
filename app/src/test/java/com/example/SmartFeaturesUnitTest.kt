package com.example

import com.example.model.AppInfo
import com.example.model.HomeMode
import com.example.model.LauncherSettings
import com.example.util.BoxBreathingEngine
import com.example.util.BreathingPhase
import com.example.util.FocusAndSearchUtils
import com.example.util.SmartSearchEngine
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartFeaturesUnitTest {

  private val sampleApps =
    listOf(
      AppInfo("YouTube", "com.google.android.youtube", "Main", null),
      AppInfo("Gmail", "com.google.android.gm", "Main", null),
      AppInfo("WhatsApp", "com.whatsapp", "Main", null),
      AppInfo("Spotify", "com.spotify.music", "Main", null),
      AppInfo("Google Calendar", "com.google.android.calendar", "Main", null),
      AppInfo("Settings", "com.android.settings", "Main", null),
      AppInfo("Camera", "com.android.camera", "Main", null),
    )

  @Test
  fun `SmartSearchEngine matches CamelCase and multi-word initials accurately`() {
    val yt = SmartSearchEngine.filterAndRankApps(sampleApps, "yt")
    assertEquals("YouTube", yt.first().label)

    val gc = SmartSearchEngine.filterAndRankApps(sampleApps, "gc")
    assertEquals("Google Calendar", gc.first().label)

    val ws = SmartSearchEngine.filterAndRankApps(sampleApps, "ws")
    assertTrue(ws.any { it.label == "WhatsApp" })

    val gm = SmartSearchEngine.filterAndRankApps(sampleApps, "gm")
    assertEquals("Gmail", gm.first().label)
  }

  @Test
  fun `SmartSearchEngine tolerates typos via Damerau-Levenshtein distance`() {
    val typoSpotify = SmartSearchEngine.filterAndRankApps(sampleApps, "sptoify")
    assertEquals("Spotify", typoSpotify.first().label)

    val typoCalendar = SmartSearchEngine.filterAndRankApps(sampleApps, "calender")
    assertEquals("Google Calendar", typoCalendar.first().label)

    val exactBeatsFuzzy = SmartSearchEngine.filterAndRankApps(sampleApps, "cam")
    assertEquals("Camera", exactBeatsFuzzy.first().label)
  }

  @Test
  fun `SmartSearchEngine converts temperatures, length, weight, volume, speed, and time`() {
    assertEquals("22.22 °C", SmartSearchEngine.evaluateUnitConversion("72f to c"))
    assertEquals("212 °F", SmartSearchEngine.evaluateUnitConversion("100 c to f"))
    assertEquals("6.21 mi", SmartSearchEngine.evaluateUnitConversion("10km to mi"))
    assertEquals("8.82 oz", SmartSearchEngine.evaluateUnitConversion("250g to oz"))
    assertEquals("182.88 cm", SmartSearchEngine.evaluateUnitConversion("6 ft to cm"))
    assertEquals("96.56 km/h", SmartSearchEngine.evaluateUnitConversion("60 mph to kmh"))
    assertEquals("120 min", SmartSearchEngine.evaluateUnitConversion("2 hr to min"))
    assertNull(SmartSearchEngine.evaluateUnitConversion("10 km to kg"))
    assertNull(SmartSearchEngine.evaluateUnitConversion("spotify"))
  }

  @Test
  fun `BoxBreathingEngine steps deterministically across all four 4s phases and cycles`() {
    val inhaleStart = BoxBreathingEngine.computePhase(0L)
    assertEquals(BreathingPhase.INHALE, inhaleStart.phase)
    assertEquals(4, inhaleStart.secondsRemainingInPhase)
    assertEquals(1, inhaleStart.cycleNumber)

    val holdIn = BoxBreathingEngine.computePhase(4_500L)
    assertEquals(BreathingPhase.HOLD_IN, holdIn.phase)
    assertEquals(4, holdIn.secondsRemainingInPhase)
    assertEquals(1.08f, holdIn.circleScale, 0.001f)

    val exhaleMid = BoxBreathingEngine.computePhase(10_000L)
    assertEquals(BreathingPhase.EXHALE, exhaleMid.phase)
    assertEquals(2, exhaleMid.secondsRemainingInPhase)

    val holdOut = BoxBreathingEngine.computePhase(13_500L)
    assertEquals(BreathingPhase.HOLD_OUT, holdOut.phase)
    assertEquals(0.72f, holdOut.circleScale, 0.001f)

    val secondCycle = BoxBreathingEngine.computePhase(16_100L)
    assertEquals(BreathingPhase.INHALE, secondCycle.phase)
    assertEquals(2, secondCycle.cycleNumber)
  }

  @Test
  fun `Home Modes resolve manual override, auto schedule, and Focus Shield accurately`() {
    val wednesdayMorning =
      Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 25, 10, 30, 0) // Wednesday 10:30 AM
      }.timeInMillis
    val wednesdayNight =
      Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 25, 21, 0, 0) // Wednesday 9:00 PM
      }.timeInMillis
    val saturdayAfternoon =
      Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 28, 14, 0, 0) // Saturday 2:00 PM
      }.timeInMillis

    val autoSettings = LauncherSettings(activeHomeMode = HomeMode.DEFAULT, autoSwitchHomeMode = true)
    assertEquals(HomeMode.DEEP_WORK, FocusAndSearchUtils.resolveEffectiveHomeMode(autoSettings, wednesdayMorning))
    assertTrue(FocusAndSearchUtils.isFocusModeActive(autoSettings, wednesdayMorning))
    assertEquals(HomeMode.CALM, FocusAndSearchUtils.resolveEffectiveHomeMode(autoSettings, wednesdayNight))
    assertEquals(HomeMode.WEEKEND, FocusAndSearchUtils.resolveEffectiveHomeMode(autoSettings, saturdayAfternoon))

    // Manual selection overrides auto schedule
    val manualCalm = autoSettings.copy(activeHomeMode = HomeMode.CALM)
    assertEquals(HomeMode.CALM, FocusAndSearchUtils.resolveEffectiveHomeMode(manualCalm, wednesdayMorning))
  }

  @Test
  fun `Evening Wind-Down Sanctuary activates cleanly across overnight window`() {
    val lateNight =
      Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 25, 23, 15, 0)
      }.timeInMillis
    val earlyMorning =
      Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 26, 5, 30, 0)
      }.timeInMillis
    val noon =
      Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 25, 12, 0, 0)
      }.timeInMillis

    val enabledSettings =
      LauncherSettings(
        windDownEnabled = true,
        windDownStartMinutes = 22 * 60,
        windDownEndMinutes = 6 * 60,
      )
    assertTrue(FocusAndSearchUtils.isWindDownActive(enabledSettings, lateNight))
    assertTrue(FocusAndSearchUtils.isWindDownActive(enabledSettings, earlyMorning))
    assertFalse(FocusAndSearchUtils.isWindDownActive(enabledSettings, noon))

    val disabledSettings = enabledSettings.copy(windDownEnabled = false)
    assertFalse(FocusAndSearchUtils.isWindDownActive(disabledSettings, lateNight))
  }

  @Test
  fun `TemperatureUnit converts and formats Celsius and Fahrenheit accurately`() {
    assertEquals(24, com.example.model.TemperatureUnit.CELSIUS.convert(24))
    assertEquals("24°", com.example.model.TemperatureUnit.CELSIUS.formatShort(24))
    assertEquals("24°C", com.example.model.TemperatureUnit.CELSIUS.formatWithUnit(24))

    assertEquals(32, com.example.model.TemperatureUnit.FAHRENHEIT.convert(0))
    assertEquals(212, com.example.model.TemperatureUnit.FAHRENHEIT.convert(100))
    assertEquals("75°", com.example.model.TemperatureUnit.FAHRENHEIT.formatShort(24))
    assertEquals("75°F", com.example.model.TemperatureUnit.FAHRENHEIT.formatWithUnit(24))
  }

  @Test
  fun `SmartSearchEngine searchSettings locates matching Vesper settings sections`() {
    assertTrue(SmartSearchEngine.searchSettings("").isEmpty())
    assertTrue(SmartSearchEngine.searchSettings("a").isEmpty())

    val themeMatches = SmartSearchEngine.searchSettings("dark theme")
    assertTrue(themeMatches.any { it.id == "theme_accent" && it.sectionKey == "appearance" })

    val iconPackMatches = SmartSearchEngine.searchSettings("icon pack")
    assertTrue(iconPackMatches.any { it.id == "icon_pack" && it.sectionKey == "appearance" })

    val backupMatches = SmartSearchEngine.searchSettings("backup")
    assertTrue(backupMatches.any { it.id == "backup_restore" && it.sectionKey == "backup" })

    val mediaMatches = SmartSearchEngine.searchSettings("now playing")
    assertTrue(mediaMatches.any { it.id == "now_playing_media" && it.sectionKey == "home_modes" })

    val privacyMatches = SmartSearchEngine.searchSettings("privacy")
    assertTrue(privacyMatches.any { it.id == "about_privacy" && it.sectionKey == "about" })
  }

  @Test
  fun `IconPackManager parses ADW Nova appfilter xml mappings cleanly`() {
    val sampleXml =
      """
      <?xml version="1.0" encoding="utf-8"?>
      <resources>
        <item component="ComponentInfo{com.whatsapp/com.whatsapp.Main}" drawable="whatsapp_glyph" />
        <item component="ComponentInfo{com.spotify.music/com.spotify.music.MainActivity}" drawable="spotify_alt" />
        <item component="InvalidFormat" drawable="ignored" />
        <item component="ComponentInfo{com.example.empty/}" drawable="" />
      </resources>
      """.trimIndent()

    val map = com.example.data.IconPackManager.parseAppFilterXmlString(sampleXml)
    assertEquals("whatsapp_glyph", map["com.whatsapp/com.whatsapp.Main"])
    assertEquals("whatsapp_glyph", map["com.whatsapp"])
    assertEquals("spotify_alt", map["com.spotify.music/com.spotify.music.MainActivity"])
    assertEquals("spotify_alt", map["com.spotify.music"])
    assertFalse(map.containsKey("InvalidFormat"))
    assertFalse(map.containsKey("com.example.empty"))
  }

  @Test
  fun `SensorMath computes Flip-to-Focus, adaptive dim, steps, compass, and barometer accurately`() {
    assertTrue(com.example.sensors.SensorMath.isFaceDown(zGravity = -9.6f, proximityNear = true))
    assertFalse(com.example.sensors.SensorMath.isFaceDown(zGravity = -9.6f, proximityNear = false))
    assertFalse(com.example.sensors.SensorMath.isFaceDown(zGravity = 9.6f, proximityNear = true))

    val dimInDark = com.example.sensors.SensorMath.computeAdaptiveDimPercent(baseDimPercent = 30, lux = 2f)
    val dimInSunlight = com.example.sensors.SensorMath.computeAdaptiveDimPercent(baseDimPercent = 30, lux = 3000f)
    assertTrue(dimInDark > 30)
    assertTrue(dimInSunlight < 30)

    val (day1, base1, steps1) =
      com.example.sensors.SensorMath.computeStepsDeltaToday(
        currentRawSteps = 12_500,
        savedDate = "2026-11-26",
        savedBaselineRaw = 10_000,
        todayDate = "2026-11-26",
      )
    assertEquals("2026-11-26", day1)
    assertEquals(10_000, base1)
    assertEquals(2_500, steps1)

    val (_, baseAfterReboot, stepsAfterReboot) =
      com.example.sensors.SensorMath.computeStepsDeltaToday(
        currentRawSteps = 420,
        savedDate = "2026-11-26",
        savedBaselineRaw = 10_000,
        todayDate = "2026-11-26",
      )
    assertEquals(0, baseAfterReboot)
    assertEquals(420, stepsAfterReboot)

    assertEquals("N", com.example.sensors.SensorMath.formatCardinalDirection(0f))
    assertEquals("E", com.example.sensors.SensorMath.formatCardinalDirection(90f))
    assertEquals("S", com.example.sensors.SensorMath.formatCardinalDirection(180f))
    assertEquals("W", com.example.sensors.SensorMath.formatCardinalDirection(270f))

    assertEquals(
      com.example.model.BarometerTrend.RISING,
      com.example.sensors.SensorMath.classifyPressureTrend(currentHpa = 1015.0f, previousHpa = 1013.5f),
    )
    assertEquals(
      com.example.model.BarometerTrend.FALLING,
      com.example.sensors.SensorMath.classifyPressureTrend(currentHpa = 1010.0f, previousHpa = 1012.0f),
    )
    assertEquals(
      com.example.model.BarometerTrend.STEADY,
      com.example.sensors.SensorMath.classifyPressureTrend(currentHpa = 1013.2f, previousHpa = 1013.0f),
    )
  }
}
