package com.example.python

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.ZipInputStream

data class DecodedZipScript(
  val archivePath: String,
  val fileName: String,
  val saveFileName: String,
  val decodedText: String,
  val decodedBytes: ByteArray,
  val unlockLayer: String,
  val isPrimaryTarget: Boolean,
) {
  val lineCount: Int
    get() = if (decodedText.isEmpty()) 0 else decodedText.count { it == '\n' } + 1
}

sealed class LocalZipDecodeResult {
  data class Success(
    val archiveName: String,
    val entries: List<DecodedZipScript>,
    val selectedIndex: Int = 0,
  ) : LocalZipDecodeResult()

  data class PasswordRequired(val message: String) : LocalZipDecodeResult()
  data class Error(val message: String) : LocalZipDecodeResult()
}

/**
 * Decodes local ZIP archives (including nested ZIPs, ZipCrypto/WinZip AES via Python bridge fallback,
 * A9XBD, ARAPP501, ARLOCK01, and PYLOCK01 layers) to extract readable `main.py` / `maine.py` source.
 */
object LocalZipDecoder {
  private const val MAX_ENTRY_BYTES = 16 * 1024 * 1024 // 16 MB safety cap per entry
  private const val MAX_TOTAL_BYTES = 48 * 1024 * 1024 // 48 MB total RAM cap

  private data class WorkingFile(
    val bytes: ByteArray,
    val layers: MutableList<String>,
  )

  fun decode(
    rawBytes: ByteArray,
    archiveName: String,
    candidatePasswords: List<String> = emptyList(),
    appMasterKey: ByteArray? = null,
    bridgeFallback: ((rawBlob: ByteArray, password: String, appKeyHex: String) -> String?)? = null,
  ): LocalZipDecodeResult {
    if (rawBytes.isEmpty()) {
      return LocalZipDecodeResult.Error("Selected file is empty.")
    }

    val cleanArchiveName = archiveName.trim().ifBlank { "archive.zip" }
    val passwords = candidatePasswords
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .distinct()
    val validMasterKey = appMasterKey?.takeIf { it.size == 32 }
    val appKeyHex = validMasterKey?.joinToString("") { "%02x".format(it) }.orEmpty()

    val files = LinkedHashMap<String, WorkingFile>()
    var needsPassword = false
    var encryptedZipEncountered = false

    fun extractStandardZipInto(
      zipBytes: ByteArray,
      parentLayers: List<String>,
    ): Boolean {
      var totalExtracted = 0
      var extractedAny = false
      return try {
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
          while (true) {
            val entry = zis.nextEntry ?: break
            if (entry.isDirectory) {
              zis.closeEntry()
              continue
            }
            val rel = normalizeZipPath(entry.name)
            if (rel.isEmpty() || rel.startsWith("__MACOSX/") || rel.startsWith(".git/")) {
              zis.closeEntry()
              continue
            }
            val buf = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var entrySize = 0
            while (true) {
              val read = zis.read(chunk)
              if (read <= 0) break
              entrySize += read
              totalExtracted += read
              if (entrySize > MAX_ENTRY_BYTES || totalExtracted > MAX_TOTAL_BYTES) {
                throw IllegalStateException("Archive exceeds safe memory limit.")
              }
              buf.write(chunk, 0, read)
            }
            zis.closeEntry()
            val layers = parentLayers.toMutableList()
            if (!layers.contains("ZIP")) layers.add("ZIP")
            files[rel] = WorkingFile(buf.toByteArray(), layers)
            extractedAny = true
          }
        }
        extractedAny
      } catch (t: Throwable) {
        val msg = (t.message ?: "").lowercase()
        if (
          msg.contains("encrypted") ||
          msg.contains("compression") ||
          msg.contains("method") ||
          msg.contains("password") ||
          msg.contains("loc") ||
          msg.contains("invalid")
        ) {
          encryptedZipEncountered = true
        }
        false
      }
    }

    fun tryBridgeDecode(blob: ByteArray): LocalZipDecodeResult? {
      if (bridgeFallback == null) return null
      val pwdAttempts = if (passwords.isEmpty()) listOf("") else passwords + listOf("")
      var sawAuthError = false
      for (pwd in pwdAttempts.distinct()) {
        val jsonStr = bridgeFallback.invoke(blob, pwd, appKeyHex) ?: continue
        val parsed = runCatching { JSONObject(jsonStr) }.getOrNull() ?: continue
        val status = parsed.optString("status")
        if (status == "OK") {
          val arr = parsed.optJSONArray("entries")
          val decoded = mutableListOf<DecodedZipScript>()
          if (arr != null) {
            for (i in 0 until arr.length()) {
              val obj = arr.optJSONObject(i) ?: continue
              val path = obj.optString("path").ifBlank { obj.optString("name") }
              val name = obj.optString("name").ifBlank { path.substringAfterLast('/') }
              val contentB64 = obj.optString("content_b64")
              if (contentB64.isBlank()) continue
              val bytes = runCatching { Base64.getDecoder().decode(contentB64) }.getOrNull() ?: continue
              val text = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
              val saveName = resolveSaveFileName(name)
              decoded += DecodedZipScript(
                archivePath = path,
                fileName = name,
                saveFileName = saveName,
                decodedText = text,
                decodedBytes = text.toByteArray(Charsets.UTF_8),
                unlockLayer = if (pwd.isNotEmpty()) "Encrypted ZIP Unlocked" else "ZIP Decoded",
                isPrimaryTarget = isPrimaryTargetName(name),
              )
            }
          }
          if (decoded.isNotEmpty()) {
            val sorted = sortDecodedScripts(decoded)
            return LocalZipDecodeResult.Success(
              archiveName = cleanArchiveName,
              entries = sorted,
              selectedIndex = 0,
            )
          }
        } else if (status == "AUTH_ERROR") {
          sawAuthError = true
        }
      }
      if (sawAuthError) {
        return LocalZipDecodeResult.PasswordRequired(
          "This ZIP archive is password-protected. Enter the archive password and tap Decode.",
        )
      }
      return null
    }

    // Step 1: Seed working files from top-level bytes
    when {
      isZipHeader(rawBytes) -> {
        val ok = extractStandardZipInto(rawBytes, emptyList())
        if (!ok && encryptedZipEncountered) {
          tryBridgeDecode(rawBytes)?.let { return it }
          return LocalZipDecodeResult.PasswordRequired(
            "This ZIP archive is encrypted. Enter the archive password and tap Decode.",
          )
        }
        if (!ok) {
          tryBridgeDecode(rawBytes)?.let { return it }
          return LocalZipDecodeResult.Error("Could not read entries from the selected ZIP file.")
        }
      }
      validMasterKey != null && PyLockCipher.isA9xbdBytes(rawBytes, validMasterKey) -> {
        files[cleanArchiveName] = WorkingFile(rawBytes, mutableListOf())
      }
      PyLockCipher.isArAppBytes(rawBytes) || PyLockCipher.isArLockBytes(rawBytes) -> {
        files[cleanArchiveName] = WorkingFile(rawBytes, mutableListOf())
      }
      cleanArchiveName.endsWith(".py", ignoreCase = true) -> {
        files[cleanArchiveName] = WorkingFile(rawBytes, mutableListOf("Direct PY"))
      }
      else -> {
        // Attempt standard ZIP extraction anyway (some ZIPs have leading preamble bytes)
        val ok = extractStandardZipInto(rawBytes, emptyList())
        if (!ok) {
          tryBridgeDecode(rawBytes)?.let { return it }
          return LocalZipDecodeResult.Error(
            "Unsupported file format. Please choose a valid .zip, .a9xbd, .arlock, .arapp, or .py file.",
          )
        }
      }
    }

    // Step 2: Iteratively unwrap nested ZIPs & cryptographic layers (up to 4 passes)
    for (pass in 0 until 4) {
      var changed = false
      val snapshotKeys = files.keys.toList()
      for (key in snapshotKeys) {
        val current = files[key] ?: continue
        var curBytes = current.bytes
        val curLayers = current.layers

        // 2a. Nested ZIP archive
        if (isZipHeader(curBytes)) {
          files.remove(key)
          val nestedOk = extractStandardZipInto(curBytes, curLayers)
          if (nestedOk) {
            changed = true
            continue
          } else {
            // Try Python bridge fallback for encrypted nested ZIP
            val bridgeRes = tryBridgeDecode(curBytes)
            if (bridgeRes is LocalZipDecodeResult.Success) {
              for (entry in bridgeRes.entries) {
                val mergedLayers = (curLayers + entry.unlockLayer).distinct().toMutableList()
                files[entry.archivePath] = WorkingFile(entry.decodedBytes, mergedLayers)
              }
              changed = true
              continue
            } else if (bridgeRes is LocalZipDecodeResult.PasswordRequired) {
              needsPassword = true
            }
            files[key] = current
            continue
          }
        }

        // 2b. A9XBD passwordless stealth container
        if (validMasterKey != null && PyLockCipher.isA9xbdBytes(curBytes, validMasterKey)) {
          val unlocked = PyLockCipher.tryUnlockA9xbdBytes(curBytes, validMasterKey)
          if (unlocked != null) {
            files.remove(key)
            val nextLayers = (curLayers + "A9XBD").distinct().toMutableList()
            if (isZipHeader(unlocked.rawBytes)) {
              if (!extractStandardZipInto(unlocked.rawBytes, nextLayers)) {
                val bridgeRes = tryBridgeDecode(unlocked.rawBytes)
                if (bridgeRes is LocalZipDecodeResult.Success) {
                  for (entry in bridgeRes.entries) {
                    files[entry.archivePath] = WorkingFile(
                      entry.decodedBytes,
                      (nextLayers + entry.unlockLayer).distinct().toMutableList(),
                    )
                  }
                } else if (bridgeRes is LocalZipDecodeResult.PasswordRequired) {
                  needsPassword = true
                }
              }
            } else {
              val nextRel = replaceFileNameInPath(key, unlocked.originalFileName, ".a9xbd")
              files[nextRel] = WorkingFile(unlocked.rawBytes, nextLayers)
            }
            changed = true
            continue
          }
        }

        // 2c. ARAPP501 binary container
        if (validMasterKey != null && PyLockCipher.isArAppBytes(curBytes)) {
          val unlocked = PyLockCipher.tryUnlockAppExclusiveBytes(curBytes, validMasterKey)
          if (unlocked != null) {
            files.remove(key)
            val nextLayers = (curLayers + "ARAPP501").distinct().toMutableList()
            val nextRel = replaceFileNameInPath(key, unlocked.originalFileName, ".arapp")
            files[nextRel] = WorkingFile(unlocked.rawBytes, nextLayers)
            changed = true
            continue
          }
        }

        // 2d. ARLOCK01 AES-256-GCM password-protected container
        if (PyLockCipher.isArLockBytes(curBytes)) {
          var decrypted: ArLockDecrypted? = null
          for (pwd in passwords) {
            decrypted = PyLockCipher.tryUnlockAnyFileBytes(curBytes, pwd)
            if (decrypted != null) break
          }
          if (decrypted != null) {
            files.remove(key)
            val nextLayers = (curLayers + "ARLOCK01").distinct().toMutableList()
            val nextRel = replaceFileNameInPath(key, decrypted.originalFileName, ".arlock")
            files[nextRel] = WorkingFile(decrypted.rawBytes, nextLayers)
            changed = true
            continue
          } else {
            needsPassword = true
            continue
          }
        }

        // 2e. Python script wrappers: ARAPP501_PAYLOAD or PYLOCK01
        if (key.endsWith(".py", ignoreCase = true)) {
          val text = String(curBytes, Charsets.UTF_8)
          if (validMasterKey != null && PyLockCipher.isArAppScript(text)) {
            val unlocked = PyLockCipher.tryUnlockAppExclusivePyScript(text, validMasterKey)
            if (unlocked != null) {
              val nextLayers = (curLayers + "ARAPP501").distinct().toMutableList()
              val nextRel = replaceFileNameInPath(key, unlocked.originalFileName, "")
              if (nextRel != key) files.remove(key)
              files[nextRel] = WorkingFile(unlocked.rawBytes, nextLayers)
              curBytes = unlocked.rawBytes
              changed = true
              continue
            }
          }
          if (PyLockCipher.isPyLockScript(text)) {
            var unlockedText: String? = null
            for (pwd in passwords) {
              unlockedText = PyLockCipher.tryUnlockLoader(text, pwd)
              if (unlockedText != null) break
            }
            if (unlockedText != null) {
              val nextLayers = (curLayers + "PYLOCK01").distinct().toMutableList()
              files[key] = WorkingFile(unlockedText.toByteArray(Charsets.UTF_8), nextLayers)
              changed = true
              continue
            } else {
              needsPassword = true
            }
          }
        }
      }
      if (!changed) break
    }

    // Step 3: Gather all decoded .py scripts
    val decodedScripts = mutableListOf<DecodedZipScript>()
    for ((rel, wf) in files) {
      if (!rel.endsWith(".py", ignoreCase = true)) continue
      val text = String(wf.bytes, Charsets.UTF_8).removePrefix("\uFEFF")
      // Skip still-locked PYLOCK01 loaders if password wasn't provided
      if (PyLockCipher.isPyLockScript(text)) {
        needsPassword = true
        continue
      }
      val baseName = rel.substringAfterLast('/')
      val saveName = resolveSaveFileName(baseName)
      val layerLabel = if (wf.layers.isEmpty()) "ZIP" else wf.layers.joinToString(" → ")
      decodedScripts += DecodedZipScript(
        archivePath = rel,
        fileName = baseName,
        saveFileName = saveName,
        decodedText = text,
        decodedBytes = text.toByteArray(Charsets.UTF_8),
        unlockLayer = layerLabel,
        isPrimaryTarget = isPrimaryTargetName(baseName),
      )
    }

    if (decodedScripts.isEmpty()) {
      if (needsPassword || encryptedZipEncountered) {
        return LocalZipDecodeResult.PasswordRequired(
          "Protected script or encrypted ZIP detected. Enter the password above and tap Decode.",
        )
      }
      return LocalZipDecodeResult.Error(
        "No main.py, maine.py, or Python (.py) file was found inside $cleanArchiveName.",
      )
    }

    val sorted = sortDecodedScripts(decodedScripts)
    return LocalZipDecodeResult.Success(
      archiveName = cleanArchiveName,
      entries = sorted,
      selectedIndex = 0,
    )
  }

  private fun isZipHeader(bytes: ByteArray): Boolean {
    if (bytes.size < 4) return false
    return (bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() &&
      ((bytes[2] == 0x03.toByte() && bytes[3] == 0x04.toByte()) ||
        (bytes[2] == 0x05.toByte() && bytes[3] == 0x06.toByte())))
  }

  private fun normalizeZipPath(raw: String): String {
    return raw.replace('\\', '/')
      .split('/')
      .filter { it.isNotEmpty() && it != "." && it != ".." }
      .joinToString("/")
  }

  private fun replaceFileNameInPath(
    originalRelPath: String,
    unlockedFileName: String,
    stripExtension: String,
  ): String {
    val parent = originalRelPath.substringBeforeLast('/', "")
    val cleanUnlocked = unlockedFileName.replace('\\', '/').substringAfterLast('/').trim()
    val chosenName = when {
      cleanUnlocked.isNotEmpty() -> cleanUnlocked
      stripExtension.isNotEmpty() && originalRelPath.endsWith(stripExtension, ignoreCase = true) ->
        originalRelPath.substringAfterLast('/').dropLast(stripExtension.length)
      else -> originalRelPath.substringAfterLast('/')
    }
    return if (parent.isNotEmpty()) "$parent/$chosenName" else chosenName
  }

  internal fun isPrimaryTargetName(fileName: String): Boolean {
    return when (fileName.lowercase()) {
      "main.py", "maine.py", "protected_main.py", "protected_maine.py" -> true
      else -> false
    }
  }

  internal fun resolveSaveFileName(fileName: String): String {
    val clean = fileName.replace('\\', '/').substringAfterLast('/').trim()
    return when (clean.lowercase()) {
      "main.py", "protected_main.py" -> "main.py"
      "maine.py", "protected_maine.py" -> "maine.py"
      else -> {
        val safe = clean.replace(Regex("[^A-Za-z0-9._-]"), "_")
        if (safe.endsWith(".py", ignoreCase = true)) safe else "${safe.ifBlank { "main" }}.py"
      }
    }
  }

  private fun targetPriority(entry: DecodedZipScript): Int {
    return when (entry.fileName.lowercase()) {
      "main.py" -> 0
      "maine.py" -> 1
      "protected_main.py" -> 2
      "protected_maine.py" -> 3
      "main3.py", "protected_main3.py" -> 4
      "app.py", "run.py" -> 5
      else -> 10
    }
  }

  private fun sortDecodedScripts(list: List<DecodedZipScript>): List<DecodedZipScript> {
    return list.sortedWith(
      compareBy<DecodedZipScript>(
        { targetPriority(it) },
        { it.archivePath.count { ch -> ch == '/' } },
        { it.archivePath.lowercase() },
      ),
    )
  }
}
