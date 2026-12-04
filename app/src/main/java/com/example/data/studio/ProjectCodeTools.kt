package com.example.data.studio

import java.io.File
import java.io.StringReader
import java.io.StringWriter
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import org.json.JSONTokener
import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

object ProjectCodeTools {

  private fun secureDocumentBuilderFactory(): DocumentBuilderFactory {
    return DocumentBuilderFactory.newInstance().apply {
      isNamespaceAware = false
      runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
      runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
      runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
      runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    }
  }

  fun validateXmlWellFormed(xmlContent: String): Pair<Boolean, String?> {
    return try {
      val factory = XmlPullParserFactory.newInstance()
      val parser = factory.newPullParser()
      parser.setInput(StringReader(xmlContent))
      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        event = parser.next()
      }
      true to null
    } catch (e: Exception) {
      false to (e.message ?: "Invalid XML syntax")
    }
  }

  fun validateJson(jsonContent: String): Pair<Boolean, String?> {
    return try {
      val trimmed = jsonContent.trim()
      if (trimmed.isEmpty()) return false to "Empty JSON document"
      val parsed = JSONTokener(trimmed).nextValue()
      if (parsed is org.json.JSONObject || parsed is org.json.JSONArray) true to null
      else false to "Root JSON value must be an object or array"
    } catch (e: Exception) {
      false to (e.message ?: "Invalid JSON")
    }
  }

  fun checkBalancedBracesAndParens(code: String): String? {
    var curly = 0
    var paren = 0
    var inSingleQuote = false
    var inDoubleQuote = false
    var escaped = false
    var line = 1

    for (ch in code) {
      if (ch == '\n') line++
      if (escaped) {
        escaped = false
        continue
      }
      if (ch == '\\' && (inSingleQuote || inDoubleQuote)) {
        escaped = true
        continue
      }
      if (ch == '"' && !inSingleQuote) {
        inDoubleQuote = !inDoubleQuote
        continue
      }
      if (ch == '\'' && !inDoubleQuote) {
        inSingleQuote = !inSingleQuote
        continue
      }
      if (inSingleQuote || inDoubleQuote) continue
      when (ch) {
        '{' -> curly++
        '}' -> {
          curly--
          if (curly < 0) return "Unexpected closing brace '}' near line $line"
        }
        '(' -> paren++
        ')' -> {
          paren--
          if (paren < 0) return "Unexpected closing parenthesis ')' near line $line"
        }
      }
    }
    if (curly != 0) return "Unclosed '{' block (balance=$curly)"
    if (paren != 0) return "Unclosed '(' expression (balance=$paren)"
    return null
  }

  fun parseStringsXml(xmlContent: String): List<ParsedStringEntry> {
    return runCatching {
      val doc = secureDocumentBuilderFactory().newDocumentBuilder().parse(InputSource(StringReader(xmlContent)))
      val nodes = doc.getElementsByTagName("string")
      (0 until nodes.length).mapNotNull { i ->
        val el = nodes.item(i) as? Element ?: return@mapNotNull null
        val name = el.getAttribute("name")
        if (name.isBlank()) null else ParsedStringEntry(name = name, value = el.textContent ?: "")
      }
    }.getOrDefault(emptyList())
  }

  fun serializeStringsXml(entries: List<ParsedStringEntry>): String {
    val doc = secureDocumentBuilderFactory().newDocumentBuilder().newDocument()
    val root = doc.createElement("resources")
    doc.appendChild(root)
    entries.forEach { entry ->
      if (entry.name.isNotBlank()) {
        val el = doc.createElement("string")
        el.setAttribute("name", entry.name.trim())
        el.textContent = entry.value
        root.appendChild(el)
      }
    }
    val transformer =
      TransformerFactory.newInstance().newTransformer().apply {
        setOutputProperty(OutputKeys.INDENT, "yes")
        setOutputProperty(OutputKeys.ENCODING, "utf-8")
        setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4")
      }
    val sw = StringWriter()
    transformer.transform(DOMSource(doc), StreamResult(sw))
    return sw.toString()
  }

  fun parseColorsXml(xmlContent: String): List<ParsedColorEntry> {
    return runCatching {
      val doc = secureDocumentBuilderFactory().newDocumentBuilder().parse(InputSource(StringReader(xmlContent)))
      val nodes = doc.getElementsByTagName("color")
      (0 until nodes.length).mapNotNull { i ->
        val el = nodes.item(i) as? Element ?: return@mapNotNull null
        val name = el.getAttribute("name")
        val hex = el.textContent?.trim().orEmpty()
        if (name.isBlank()) null else ParsedColorEntry(name = name, hex = hex)
      }
    }.getOrDefault(emptyList())
  }

  fun serializeColorsXml(entries: List<ParsedColorEntry>): String {
    val doc = secureDocumentBuilderFactory().newDocumentBuilder().newDocument()
    val root = doc.createElement("resources")
    doc.appendChild(root)
    entries.forEach { entry ->
      if (entry.name.isNotBlank()) {
        val el = doc.createElement("color")
        el.setAttribute("name", entry.name.trim())
        el.textContent = entry.hex.trim()
        root.appendChild(el)
      }
    }
    val transformer =
      TransformerFactory.newInstance().newTransformer().apply {
        setOutputProperty(OutputKeys.INDENT, "yes")
        setOutputProperty(OutputKeys.ENCODING, "utf-8")
        setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4")
      }
    val sw = StringWriter()
    transformer.transform(DOMSource(doc), StreamResult(sw))
    return sw.toString()
  }

  fun parseManifestSummary(manifestXml: String, gradleText: String = ""): ParsedManifestSummary {
    return runCatching {
      val doc = secureDocumentBuilderFactory().newDocumentBuilder().parse(InputSource(StringReader(manifestXml)))
      val manifestEl = doc.documentElement
      val pkgFromManifest = manifestEl.getAttribute("package").ifBlank {
        Regex("""applicationId\s*=\s*"([^"]+)"""").find(gradleText)?.groupValues?.getOrNull(1) ?: "com.example"
      }
      val appNodes = doc.getElementsByTagName("application")
      val appLabel = (appNodes.item(0) as? Element)?.getAttribute("android:label") ?: "@string/app_name"
      val permNodes = doc.getElementsByTagName("uses-permission")
      val permissions =
        (0 until permNodes.length).mapNotNull { idx ->
          (permNodes.item(idx) as? Element)?.getAttribute("android:name")?.takeIf { it.isNotBlank() }
        }
      val actNodes = doc.getElementsByTagName("activity")
      val activities =
        (0 until actNodes.length).mapNotNull { idx ->
          (actNodes.item(idx) as? Element)?.getAttribute("android:name")?.takeIf { it.isNotBlank() }
        }
      val svcNodes = doc.getElementsByTagName("service")
      val services =
        (0 until svcNodes.length).mapNotNull { idx ->
          (svcNodes.item(idx) as? Element)?.getAttribute("android:name")?.takeIf { it.isNotBlank() }
        }
      val minSdk = Regex("""minSdk\s*=?\s*(\d+)""").find(gradleText)?.groupValues?.getOrNull(1) ?: "24"
      val targetSdk = Regex("""targetSdk\s*=?\s*(\d+)""").find(gradleText)?.groupValues?.getOrNull(1) ?: "36"
      val versionName = Regex("""versionName\s*=\s*"([^"]+)"""").find(gradleText)?.groupValues?.getOrNull(1) ?: "1.0"
      val versionCode = Regex("""versionCode\s*=?\s*(\d+)""").find(gradleText)?.groupValues?.getOrNull(1) ?: "1"

      ParsedManifestSummary(
        packageName = pkgFromManifest,
        appLabel = appLabel,
        minSdk = minSdk,
        targetSdk = targetSdk,
        versionName = versionName,
        versionCode = versionCode,
        permissions = permissions,
        activities = activities,
        services = services,
      )
    }.getOrElse {
      ParsedManifestSummary("com.example", "NŪR", "24", "36", "1.0", "1", emptyList(), emptyList(), emptyList())
    }
  }

  fun parseDependencies(gradleText: String): List<ParsedDependencyEntry> {
    val regex = Regex("""^\s*(implementation|api|testImplementation|androidTestImplementation|ksp|kapt)\((.+)\)\s*$""")
    return gradleText.lines().mapIndexedNotNull { idx, line ->
      val m = regex.find(line) ?: return@mapIndexedNotNull null
      ParsedDependencyEntry(
        configuration = m.groupValues[1],
        notation = m.groupValues[2].trim(),
        lineIndex = idx,
      )
    }
  }

  fun appendDependency(gradleText: String, configuration: String, notation: String): String {
    val cleanCfg = configuration.trim().ifBlank { "implementation" }
    val cleanNotation = notation.trim().let {
      if (it.startsWith("\"") || it.startsWith("libs.") || it.startsWith("platform(")) it else "\"$it\""
    }
    val newLine = "  $cleanCfg($cleanNotation)"
    val lines = gradleText.lines().toMutableList()
    val depIdx = lines.indexOfLast { it.trim().startsWith("dependencies") }
    if (depIdx >= 0) {
      val closeIdx = (depIdx until lines.size).firstOrNull { lines[it].trim() == "}" }
      if (closeIdx != null) {
        lines.add(closeIdx, newLine)
        return lines.joinToString("\n")
      }
    }
    return "$gradleText\n\ndependencies {\n$newLine\n}\n"
  }

  fun removeDependencyLine(gradleText: String, lineIndex: Int): String {
    val lines = gradleText.lines().toMutableList()
    if (lineIndex in lines.indices) {
      lines.removeAt(lineIndex)
    }
    return lines.joinToString("\n")
  }

  fun computeLineDiff(oldText: String, newText: String): List<FileDiffLine> {
    val oldLines = oldText.lines()
    val newLines = newText.lines()
    val result = mutableListOf<FileDiffLine>()
    val max = maxOf(oldLines.size, newLines.size)
    var i = 0
    var j = 0
    while (i < oldLines.size || j < newLines.size) {
      val o = oldLines.getOrNull(i)
      val n = newLines.getOrNull(j)
      if (o == n && o != null) {
        result.add(FileDiffLine(DiffLineKind.CONTEXT, j + 1, o))
        i++
        j++
      } else {
        val nextNewMatchesOld = o != null && newLines.drop(j + 1).take(4).contains(o)
        val nextOldMatchesNew = n != null && oldLines.drop(i + 1).take(4).contains(n)
        when {
          n != null && nextNewMatchesOld -> {
            result.add(FileDiffLine(DiffLineKind.ADDED, j + 1, n))
            j++
          }
          o != null && nextOldMatchesNew -> {
            result.add(FileDiffLine(DiffLineKind.REMOVED, i + 1, o))
            i++
          }
          else -> {
            if (o != null) {
              result.add(FileDiffLine(DiffLineKind.REMOVED, i + 1, o))
              i++
            }
            if (n != null) {
              result.add(FileDiffLine(DiffLineKind.ADDED, j + 1, n))
              j++
            }
          }
        }
      }
      if (result.size > max * 3 + 50) break
    }
    return result
  }

  fun runPreBuildValidation(workspaceRoot: File): ValidationSummary {
    val logs = mutableListOf<BuildLogEntry>()
    var errors = 0
    var warnings = 0
    var scanned = 0

    fun logInfo(rel: String, msg: String, line: Int = 0) {
      logs.add(BuildLogEntry(BuildLogLevel.INFO, rel, line, msg))
    }

    fun logWarn(rel: String, msg: String, line: Int = 0) {
      warnings++
      logs.add(BuildLogEntry(BuildLogLevel.WARN, rel, line, msg))
    }

    fun logErr(rel: String, msg: String, line: Int = 0) {
      errors++
      logs.add(BuildLogEntry(BuildLogLevel.ERROR, rel, line, msg))
    }

    logInfo(".", "Starting NŪR Workspace Static Build Verification...")

    val gradleAppFile = File(workspaceRoot, "app/build.gradle.kts")
    val manifestFile = File(workspaceRoot, "app/src/main/AndroidManifest.xml")
    val stringsFile = File(workspaceRoot, "app/src/main/res/values/strings.xml")

    val gradleText = if (gradleAppFile.exists()) gradleAppFile.readText(Charsets.UTF_8) else ""
    if (!gradleAppFile.exists()) {
      logWarn("app/build.gradle.kts", "Missing app/build.gradle.kts; Gradle build metadata incomplete")
    } else {
      logInfo("app/build.gradle.kts", "Parsed Gradle module configuration")
    }

    if (!manifestFile.exists()) {
      logErr("app/src/main/AndroidManifest.xml", "Missing AndroidManifest.xml")
    }

    val manifestText = if (manifestFile.exists()) manifestFile.readText(Charsets.UTF_8) else ""
    val manifestSummary = parseManifestSummary(manifestText, gradleText)

    val minSdkInt = manifestSummary.minSdk.toIntOrNull() ?: 24
    val targetSdkInt = manifestSummary.targetSdk.toIntOrNull() ?: 36
    if (minSdkInt > targetSdkInt) {
      logErr("app/build.gradle.kts", "minSdk ($minSdkInt) cannot exceed targetSdk ($targetSdkInt)")
    }

    val stringKeys =
      if (stringsFile.exists()) {
        parseStringsXml(stringsFile.readText(Charsets.UTF_8)).map { it.name }.toSet()
      } else emptySet()

    val rootCanonical = workspaceRoot.canonicalPath
    workspaceRoot
      .walkTopDown()
      .filter { it.isFile }
      .sortedBy { it.canonicalPath }
      .forEach { file ->
        scanned++
        val rel = file.canonicalPath.removePrefix(rootCanonical).trimStart(File.separatorChar)
        val lower = file.name.lowercase()
        when {
          lower.endsWith(".xml") -> {
            val content = file.readText(Charsets.UTF_8)
            val (ok, err) = validateXmlWellFormed(content)
            if (!ok) {
              logErr(rel, "XML syntax error: $err")
            } else if (file.name == "colors.xml") {
              val colors = parseColorsXml(content)
              val dup = colors.groupBy { it.name }.filterValues { it.size > 1 }.keys
              if (dup.isNotEmpty()) logErr(rel, "Duplicate color resource(s): ${dup.joinToString()}")
              colors.forEach { c ->
                if (!Regex("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$").matches(c.hex)) {
                  logErr(rel, "Invalid hex color '${c.hex}' for '${c.name}'")
                }
              }
            } else if (file.name == "strings.xml") {
              val strs = parseStringsXml(content)
              val dup = strs.groupBy { it.name }.filterValues { it.size > 1 }.keys
              if (dup.isNotEmpty()) logErr(rel, "Duplicate string resource(s): ${dup.joinToString()}")
            }
          }
          lower.endsWith(".json") -> {
            val (ok, err) = validateJson(file.readText(Charsets.UTF_8))
            if (!ok) logErr(rel, "JSON syntax error: $err")
          }
          lower.endsWith(".kt") || lower.endsWith(".java") || lower.endsWith(".gradle.kts") -> {
            val code = file.readText(Charsets.UTF_8)
            val braceErr = checkBalancedBracesAndParens(code)
            if (braceErr != null) logErr(rel, braceErr)
            if ((lower.endsWith(".kt") || lower.endsWith(".java")) &&
              !code.contains("package ")
            ) {
              logWarn(rel, "Missing package declaration")
            }
          }
        }
      }

    if (manifestSummary.appLabel.startsWith("@string/")) {
      val key = manifestSummary.appLabel.removePrefix("@string/")
      if (key !in stringKeys && stringsFile.exists()) {
        logWarn("app/src/main/AndroidManifest.xml", "Label reference '@string/$key' not found in strings.xml")
      }
    }

    val resolvedAppName =
      if (manifestSummary.appLabel.startsWith("@string/")) {
        val key = manifestSummary.appLabel.removePrefix("@string/")
        if (stringsFile.exists()) {
          parseStringsXml(stringsFile.readText(Charsets.UTF_8)).firstOrNull { it.name == key }?.value ?: key
        } else key
      } else manifestSummary.appLabel

    if (errors == 0) {
      logInfo(".", "Static verification passed: $scanned file(s), $warnings warning(s), 0 errors.")
    } else {
      logErr(".", "Static verification failed with $errors error(s) across $scanned file(s).")
    }

    return ValidationSummary(
      passed = errors == 0,
      scannedFilesCount = scanned,
      errorsCount = errors,
      warningsCount = warnings,
      logs = logs,
      detectedAppName = resolvedAppName,
      detectedPackage = manifestSummary.packageName,
      detectedVersionName = manifestSummary.versionName,
      detectedVersionCode = manifestSummary.versionCode,
      detectedMinSdk = manifestSummary.minSdk,
      detectedTargetSdk = manifestSummary.targetSdk,
    )
  }
}
