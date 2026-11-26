package com.example.util

import com.example.model.AppInfo
import com.example.model.SettingsSearchTarget
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToLong

object SmartSearchEngine {

  private val UNIT_QUERY_REGEX =
    Regex(
      """^\s*(-?\d+(?:\.\d+)?)\s*([a-zA-Z°/]+)\s+(?:to|in|->|=)\s+([a-zA-Z°/]+)\s*$""",
      RegexOption.IGNORE_CASE,
    )

  val SETTINGS_SEARCH_CATALOG: List<SettingsSearchTarget> =
    listOf(
      SettingsSearchTarget(
        id = "wallpaper",
        title = "Wallpaper & Backdrop",
        subtitle = "System wallpaper, sunset backdrop, dim level",
        sectionKey = "appearance",
        keywords = listOf("wallpaper", "background", "backdrop", "dim", "sunset", "photo"),
      ),
      SettingsSearchTarget(
        id = "theme_accent",
        title = "Theme & Accent Color",
        subtitle = "Dark/Light mode, accent palette, icon shapes",
        sectionKey = "appearance",
        keywords = listOf("theme", "dark", "light", "accent", "color", "palette"),
      ),
      SettingsSearchTarget(
        id = "icon_pack",
        title = "Icon Pack & Shapes",
        subtitle = "Third-party icon packs & adaptive silhouette shapes",
        sectionKey = "appearance",
        keywords = listOf("icon", "pack", "shape", "squircle", "circle", "teardrop"),
      ),
      SettingsSearchTarget(
        id = "clock_units",
        title = "Clock Format & Temperature Unit",
        subtitle = "12h/24h clock, seconds, °C / °F weather display",
        sectionKey = "clock_weather",
        keywords = listOf("clock", "24h", "12h", "time", "seconds", "celsius", "fahrenheit", "weather", "temperature"),
      ),
      SettingsSearchTarget(
        id = "home_modes",
        title = "Home Modes & Wind-Down",
        subtitle = "Work, Calm, Weekend profiles & Evening Sanctuary",
        sectionKey = "home_modes",
        keywords = listOf("mode", "work", "calm", "weekend", "wind down", "winddown", "evening", "sanctuary", "bedtime"),
      ),
      SettingsSearchTarget(
        id = "notifications_media",
        title = "Now-Playing & Unread Badges",
        subtitle = "Home media controls, unread dots & Notification Access",
        sectionKey = "home_modes",
        keywords = listOf("music", "media", "now playing", "badge", "badges", "dot", "dots", "notification"),
      ),
      SettingsSearchTarget(
        id = "focus_mindful",
        title = "Focus Mode & Mindful Pause",
        subtitle = "Focus shield, 4-4-4-4 breathing, ambient chimes",
        sectionKey = "focus",
        keywords = listOf("focus", "mindful", "pause", "breathe", "breathing", "chime", "timer", "distraction"),
      ),
      SettingsSearchTarget(
        id = "hidden_apps",
        title = "Hidden Apps & Biometric Lock",
        subtitle = "Manage hidden apps and fingerprint/PIN protection",
        sectionKey = "home_layout",
        keywords = listOf("hidden", "hide", "lock", "biometric", "fingerprint", "privacy", "vault"),
      ),
      SettingsSearchTarget(
        id = "gestures_sensors",
        title = "Gestures & Phone Sensors",
        subtitle = "Swipe actions, Flip-to-Focus, Shake, Steps, Desk Clock",
        sectionKey = "gestures",
        keywords = listOf("gesture", "swipe", "shake", "flip", "sensor", "step", "compass", "barometer", "desk clock"),
      ),
      SettingsSearchTarget(
        id = "backup_restore",
        title = "Backup & Restore (.vesper.json)",
        subtitle = "Export or import your full Vesper setup as a file",
        sectionKey = "backup",
        keywords = listOf("backup", "restore", "export", "import", "json", "reset"),
      ),
      SettingsSearchTarget(
        id = "about_privacy",
        title = "About Vesper & Privacy",
        subtitle = "Version info, on-device privacy & open-source licenses",
        sectionKey = "about",
        keywords = listOf("about", "version", "license", "licenses", "privacy", "permissions"),
      ),
    )

  fun searchSettings(rawQuery: String, limit: Int = 2): List<SettingsSearchTarget> {
    val q = rawQuery.trim().lowercase(Locale.US)
    if (q.length < 2) return emptyList()
    val queryTokens = q.split(Regex("\\s+")).filter { it.length >= 2 }
    return SETTINGS_SEARCH_CATALOG
      .mapNotNull { target ->
        val titleScore = scoreCandidateText(target.title, q)
        val kwScore = target.keywords.maxOfOrNull { kw ->
          when {
            kw == q -> 960
            kw.startsWith(q) -> 860
            kw.contains(q) -> 740
            q.length >= 4 && damerauLevenshtein(q, kw) <= 1 -> 520
            else -> 0
          }
        } ?: 0
        val multiTokenScore =
          if (queryTokens.size >= 2) {
            val haystack =
              "${target.title} ${target.subtitle} ${target.keywords.joinToString(" ")}".lowercase(Locale.US)
            if (queryTokens.all { tok -> haystack.contains(tok) }) 820 else 0
          } else {
            0
          }
        val best = maxOf(titleScore, kwScore, multiTokenScore)
        if (best >= 500) target to best else null
      }
      .sortedByDescending { it.second }
      .take(limit)
      .map { it.first }
  }

  /**
   * Filters and ranks apps with:
   * - Exact/prefix label match
   * - Substring match
   * - Word & CamelCase initials match (e.g., "yt" -> YouTube, "gc" -> Google Calendar)
   * - Ordered subsequence match (e.g., "spt" -> Spotify)
   * - Typo-tolerant Damerau-Levenshtein match (e.g., "sptoify" -> Spotify, "calender" -> Calendar)
   */
  fun filterAndRankApps(
    apps: List<AppInfo>,
    rawQuery: String,
  ): List<AppInfo> {
    val query = rawQuery.trim().lowercase(Locale.US)
    if (query.isEmpty()) return apps
    return apps
      .mapNotNull { app ->
        val score = scoreAppMatch(app, query)
        if (score > 0) app to score else null
      }
      .sortedWith(
        compareByDescending<Pair<AppInfo, Int>> { it.second }
          .thenBy { it.first.label.lowercase(Locale.US) }
      )
      .map { it.first }
  }

  fun scoreAppMatch(
    app: AppInfo,
    normalizedQuery: String,
  ): Int {
    val query = normalizedQuery.trim().lowercase(Locale.US)
    if (query.isEmpty()) return 1

    val labelScore = scoreCandidateText(app.label, query)
    val origScore =
      if (app.originalLabel.equals(app.label, ignoreCase = true)) 0
      else (scoreCandidateText(app.originalLabel, query) - 25).coerceAtLeast(0)
    val pkgScore =
      if (app.packageName.lowercase(Locale.US).contains(query)) 300 else 0

    return maxOf(labelScore, origScore, pkgScore)
  }

  private fun scoreCandidateText(
    candidate: String,
    query: String,
  ): Int {
    val lower = candidate.lowercase(Locale.US)
    if (lower == query) return 1000
    if (lower.startsWith(query)) return 920 - (lower.length - query.length).coerceAtMost(60)

    val words = splitSmartTokens(candidate)
    if (words.any { it.startsWith(query) }) return 840

    val substringIdx = lower.indexOf(query)
    if (substringIdx >= 0) return 760 - substringIdx.coerceAtMost(40)

    // Initials match: e.g. "yt" -> ["you", "tube"], "gm" -> ["g", "mail"] or word prefixes
    if (query.length in 2..6 && query.all { it.isLetterOrDigit() }) {
      val initials = words.mapNotNull { it.firstOrNull() }.joinToString("")
      if (initials.startsWith(query)) return 720
      if (matchesTokenStarts(words, query)) return 690
    }

    // Ordered subsequence (e.g., "gm" -> "gmail", "ws" -> "whatsapp", "spt" -> "spotify")
    if (query.length >= 2) {
      val subseqScore = orderedSubsequenceScore(lower, query)
      if (subseqScore > 0) return subseqScore
    }

    // Typo-tolerant Damerau-Levenshtein match on full label or individual words
    if (query.length >= 4) {
      val maxEdits = if (query.length >= 6) 2 else 1
      val fullDist = damerauLevenshtein(query, lower)
      if (fullDist <= maxEdits) {
        return 500 - fullDist * 40
      }
      val prefixSlice = lower.take((query.length + 1).coerceAtMost(lower.length))
      val prefixDist = damerauLevenshtein(query, prefixSlice)
      if (prefixDist <= maxEdits) {
        return 470 - prefixDist * 40
      }
      for (word in words) {
        if (word.length >= 4 && abs(word.length - query.length) <= maxEdits) {
          val dist = damerauLevenshtein(query, word)
          if (dist <= maxEdits) {
            return 450 - dist * 40
          }
        }
      }
    }

    return 0
  }

  /**
   * Splits labels on spaces, punctuation, AND CamelCase boundaries:
   * "YouTube" -> ["you", "tube"], "WhatsApp" -> ["whats", "app"], "Google Maps" -> ["google", "maps"]
   */
  internal fun splitSmartTokens(text: String): List<String> {
    if (text.isBlank()) return emptyList()
    val tokens = mutableListOf<String>()
    val current = StringBuilder()
    for (i in text.indices) {
      val ch = text[i]
      if (!ch.isLetterOrDigit()) {
        if (current.isNotEmpty()) {
          tokens.add(current.toString().lowercase(Locale.US))
          current.clear()
        }
      } else {
        if (current.isNotEmpty() && ch.isUpperCase() && text[i - 1].isLowerCase()) {
          tokens.add(current.toString().lowercase(Locale.US))
          current.clear()
        }
        current.append(ch)
      }
    }
    if (current.isNotEmpty()) {
      tokens.add(current.toString().lowercase(Locale.US))
    }
    return tokens
  }

  private fun matchesTokenStarts(
    tokens: List<String>,
    query: String,
  ): Boolean {
    if (tokens.size < 2) return false
    var tIdx = 0
    for (ch in query) {
      while (tIdx < tokens.size && !tokens[tIdx].startsWith(ch)) {
        tIdx++
      }
      if (tIdx >= tokens.size) return false
      tIdx++
    }
    return true
  }

  private fun orderedSubsequenceScore(
    text: String,
    query: String,
  ): Int {
    if (query.length > text.length) return 0
    var qIdx = 0
    var firstMatch = -1
    var lastMatch = -1
    var consecutiveHits = 0
    var prevMatchIdx = -2

    for (i in text.indices) {
      if (text[i] == query[qIdx]) {
        if (firstMatch < 0) firstMatch = i
        if (i == prevMatchIdx + 1) consecutiveHits++
        prevMatchIdx = i
        lastMatch = i
        qIdx++
        if (qIdx == query.length) break
      }
    }
    if (qIdx < query.length) return 0

    // Keep short 2-char subsequences strict: must start at index 0 to avoid noisy matches
    if (query.length == 2 && firstMatch != 0) return 0
    val span = (lastMatch - firstMatch + 1).coerceAtLeast(1)
    if (query.length >= 3 && span > query.length * 3) return 0

    val startBonus = if (firstMatch == 0) 60 else 0
    val densityBonus = consecutiveHits * 15
    return (520 + startBonus + densityBonus - span * 3).coerceAtLeast(360)
  }

  internal fun damerauLevenshtein(
    a: String,
    b: String,
  ): Int {
    val lenA = a.length
    val lenB = b.length
    if (lenA == 0) return lenB
    if (lenB == 0) return lenA
    val dp = Array(lenA + 1) { IntArray(lenB + 1) }
    for (i in 0..lenA) dp[i][0] = i
    for (j in 0..lenB) dp[0][j] = j

    for (i in 1..lenA) {
      for (j in 1..lenB) {
        val cost = if (a[i - 1] == b[j - 1]) 0 else 1
        var best = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost)
        if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
          best = min(best, dp[i - 2][j - 2] + 1)
        }
        dp[i][j] = best
      }
    }
    return dp[lenA][lenB]
  }

  /**
   * Inline unit converter for App Drawer & Quick Calc:
   * Examples: "72f to c", "10km to mi", "250g to oz", "6 ft to cm", "60 mph to kmh"
   */
  fun evaluateUnitConversion(rawQuery: String): String? {
    val match = UNIT_QUERY_REGEX.matchEntire(rawQuery) ?: return null
    val value = match.groupValues[1].toDoubleOrNull() ?: return null
    val from = normalizeUnit(match.groupValues[2]) ?: return null
    val to = normalizeUnit(match.groupValues[3]) ?: return null
    if (from == to) return "${formatNumber(value)} ${unitDisplayLabel(to)}"

    val converted: Double =
      when {
        // Temperature
        from == "c" && to == "f" -> value * 9.0 / 5.0 + 32.0
        from == "f" && to == "c" -> (value - 32.0) * 5.0 / 9.0
        from == "c" && to == "k" -> value + 273.15
        from == "k" && to == "c" -> value - 273.15
        from == "f" && to == "k" -> (value - 32.0) * 5.0 / 9.0 + 273.15
        from == "k" && to == "f" -> (value - 273.15) * 9.0 / 5.0 + 32.0
        // Length (base: meters)
        from in LENGTH_TO_METERS && to in LENGTH_TO_METERS ->
          value * LENGTH_TO_METERS.getValue(from) / LENGTH_TO_METERS.getValue(to)
        // Weight / mass (base: grams)
        from in WEIGHT_TO_GRAMS && to in WEIGHT_TO_GRAMS ->
          value * WEIGHT_TO_GRAMS.getValue(from) / WEIGHT_TO_GRAMS.getValue(to)
        // Volume (base: milliliters)
        from in VOLUME_TO_ML && to in VOLUME_TO_ML ->
          value * VOLUME_TO_ML.getValue(from) / VOLUME_TO_ML.getValue(to)
        // Speed (base: km/h)
        from in SPEED_TO_KMH && to in SPEED_TO_KMH ->
          value * SPEED_TO_KMH.getValue(from) / SPEED_TO_KMH.getValue(to)
        // Time (base: seconds)
        from in TIME_TO_SEC && to in TIME_TO_SEC ->
          value * TIME_TO_SEC.getValue(from) / TIME_TO_SEC.getValue(to)
        else -> return null
      }

    if (converted.isNaN() || converted.isInfinite()) return null
    return "${formatNumber(converted)} ${unitDisplayLabel(to)}"
  }

  private val LENGTH_TO_METERS =
    mapOf(
      "mm" to 0.001,
      "cm" to 0.01,
      "m" to 1.0,
      "km" to 1000.0,
      "in" to 0.0254,
      "ft" to 0.3048,
      "yd" to 0.9144,
      "mi" to 1609.344,
    )

  private val WEIGHT_TO_GRAMS =
    mapOf(
      "mg" to 0.001,
      "g" to 1.0,
      "kg" to 1000.0,
      "oz" to 28.349523125,
      "lb" to 453.59237,
    )

  private val VOLUME_TO_ML =
    mapOf(
      "ml" to 1.0,
      "l" to 1000.0,
      "floz" to 29.5735296,
      "cup" to 236.5882365,
      "gal" to 3785.411784,
    )

  private val SPEED_TO_KMH =
    mapOf(
      "kmh" to 1.0,
      "mph" to 1.609344,
      "mps" to 3.6,
      "kt" to 1.852,
    )

  private val TIME_TO_SEC =
    mapOf(
      "sec" to 1.0,
      "min" to 60.0,
      "hr" to 3600.0,
      "day" to 86400.0,
    )

  private fun normalizeUnit(raw: String): String? =
    when (raw.trim().lowercase(Locale.US).removePrefix("°")) {
      "c", "celsius" -> "c"
      "f", "fahrenheit" -> "f"
      "k", "kelvin" -> "k"
      "mm", "millimeter", "millimeters" -> "mm"
      "cm", "centimeter", "centimeters" -> "cm"
      "m", "meter", "meters" -> "m"
      "km", "kilometer", "kilometers" -> "km"
      "in", "inch", "inches" -> "in"
      "ft", "foot", "feet" -> "ft"
      "yd", "yard", "yards" -> "yd"
      "mi", "mile", "miles" -> "mi"
      "mg" -> "mg"
      "g", "gram", "grams" -> "g"
      "kg", "kilogram", "kilograms", "kilo", "kilos" -> "kg"
      "oz", "ounce", "ounces" -> "oz"
      "lb", "lbs", "pound", "pounds" -> "lb"
      "ml", "milliliter", "milliliters" -> "ml"
      "l", "liter", "liters", "litre", "litres" -> "l"
      "floz" -> "floz"
      "cup", "cups" -> "cup"
      "gal", "gallon", "gallons" -> "gal"
      "kmh", "km/h", "kph" -> "kmh"
      "mph", "mi/h" -> "mph"
      "mps", "m/s" -> "mps"
      "kt", "kts", "knot", "knots" -> "kt"
      "s", "sec", "secs", "second", "seconds" -> "sec"
      "min", "mins", "minute", "minutes" -> "min"
      "h", "hr", "hrs", "hour", "hours" -> "hr"
      "d", "day", "days" -> "day"
      else -> null
    }

  private fun unitDisplayLabel(unit: String): String =
    when (unit) {
      "c" -> "°C"
      "f" -> "°F"
      "k" -> "K"
      "kmh" -> "km/h"
      "mps" -> "m/s"
      "floz" -> "fl oz"
      else -> unit
    }

  private fun formatNumber(value: Double): String {
    val rounded = value.roundToLong()
    return if (abs(value - rounded.toDouble()) < 1e-6) {
      rounded.toString()
    } else {
      String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
  }
}
