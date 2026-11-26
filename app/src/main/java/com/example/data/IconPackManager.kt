package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.runtime.Immutable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

@Immutable
data class IconPackInfo(
  val packageName: String,
  val label: String,
)

/**
 * Discovers installed third-party ADW/Nova-compatible icon packs and resolves app drawables
 * via their standard appfilter.xml mappings.
 */
class IconPackManager(private val context: Context) {

  private val packageManager: PackageManager = context.packageManager
  private val mappingCache = mutableMapOf<String, Map<String, String>>()

  fun loadInstalledIconPacks(): List<IconPackInfo> {
    val actions = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")
    val found = linkedMapOf<String, IconPackInfo>()
    for (action in actions) {
      val intent = Intent(action)
      val resolved =
        runCatching {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
          } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
          }
        }.getOrDefault(emptyList())

      for (info in resolved) {
        val pkg = info.activityInfo?.packageName ?: continue
        if (pkg == context.packageName || pkg in found) continue
        val label =
          info.loadLabel(packageManager)?.toString()?.trim().orEmpty().ifEmpty { pkg }
        found[pkg] = IconPackInfo(packageName = pkg, label = label)
      }
    }
    return found.values.sortedBy { it.label.lowercase() }
  }

  fun loadDrawableForComponent(
    iconPackPackage: String?,
    packageName: String,
    activityName: String,
  ): Drawable? {
    if (iconPackPackage.isNullOrBlank()) return null
    val packResources =
      runCatching { packageManager.getResourcesForApplication(iconPackPackage) }.getOrNull()
        ?: return null

    val mappings =
      synchronized(mappingCache) {
        mappingCache.getOrPut(iconPackPackage) { loadAppFilterMap(iconPackPackage, packResources) }
      }
    if (mappings.isEmpty()) return null

    val fullKey = "$packageName/$activityName"
    val shortKey =
      if (activityName.startsWith(packageName)) {
        "$packageName/${activityName.removePrefix(packageName)}"
      } else {
        null
      }
    val drawableName =
      mappings[fullKey]
        ?: shortKey?.let { mappings[it] }
        ?: mappings[packageName]
        ?: return null

    val resId = packResources.getIdentifier(drawableName, "drawable", iconPackPackage)
    if (resId == 0) return null
    return runCatching { packResources.getDrawable(resId, null) }.getOrNull()
  }

  fun clearCache() {
    synchronized(mappingCache) { mappingCache.clear() }
  }

  private fun loadAppFilterMap(packPackage: String, packRes: Resources): Map<String, String> {
    val xmlResId = packRes.getIdentifier("appfilter", "xml", packPackage)
    if (xmlResId != 0) {
      runCatching {
        packRes.getXml(xmlResId).use { parser ->
          return parseAppFilterPullParser(parser)
        }
      }
    }
    return runCatching {
      packRes.assets.open("appfilter.xml").use { input ->
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(input, "UTF-8")
        parseAppFilterPullParser(parser)
      }
    }.getOrDefault(emptyMap())
  }

  companion object {
    private val COMPONENT_REGEX = Regex("""ComponentInfo\{([^/}]+)/([^}]+)\}""")

    /**
     * Pure-Kotlin parser for standard icon pack appfilter.xml strings (used for unit tests
     * and asset fallbacks).
     */
    fun parseAppFilterXmlString(xml: String): Map<String, String> {
      val result = linkedMapOf<String, String>()
      val itemRegex =
        Regex(
          """<item\b[^>]*component\s*=\s*"([^"]+)"[^>]*drawable\s*=\s*"([^"]+)"[^>]*/?>""",
          RegexOption.IGNORE_CASE,
        )
      val reverseRegex =
        Regex(
          """<item\b[^>]*drawable\s*=\s*"([^"]+)"[^>]*component\s*=\s*"([^"]+)"[^>]*/?>""",
          RegexOption.IGNORE_CASE,
        )
      for (match in itemRegex.findAll(xml)) {
        registerMapping(result, match.groupValues[1], match.groupValues[2])
      }
      for (match in reverseRegex.findAll(xml)) {
        registerMapping(result, match.groupValues[2], match.groupValues[1])
      }
      return result
    }

    private fun parseAppFilterPullParser(parser: XmlPullParser): Map<String, String> {
      val result = linkedMapOf<String, String>()
      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        if (event == XmlPullParser.START_TAG && parser.name.equals("item", ignoreCase = true)) {
          val component = parser.getAttributeValue(null, "component")
          val drawable = parser.getAttributeValue(null, "drawable")
          if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
            registerMapping(result, component, drawable)
          }
        }
        event = parser.next()
      }
      return result
    }

    private fun registerMapping(
      target: MutableMap<String, String>,
      componentAttr: String,
      drawableAttr: String,
    ) {
      val cleanDrawable = drawableAttr.trim()
      if (cleanDrawable.isEmpty()) return
      val m = COMPONENT_REGEX.find(componentAttr) ?: return
      val pkg = m.groupValues[1].trim()
      val cls = m.groupValues[2].trim()
      if (pkg.isEmpty() || cls.isEmpty()) return
      target["$pkg/$cls"] = cleanDrawable
      if (cls.startsWith(".")) {
        target["$pkg/$pkg$cls"] = cleanDrawable
      }
      target.putIfAbsent(pkg, cleanDrawable)
    }
  }
}
