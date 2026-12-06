package com.example

import com.example.python.LocalZipDecodeResult
import com.example.python.LocalZipDecoder
import com.example.python.PyLockCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class LocalZipDecoderTest {

  private fun buildZip(entries: Map<String, ByteArray>): ByteArray {
    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
      for ((name, bytes) in entries) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(bytes)
        zos.closeEntry()
      }
    }
    return baos.toByteArray()
  }

  @Test
  fun plainZipPrioritizesMainPyOverOtherScripts() {
    val mainSrc = "print('hello from main')\n"
    val helperSrc = "def helper():\n    return 42\n"
    val zip = buildZip(
      mapOf(
        "pkg/helper.py" to helperSrc.toByteArray(Charsets.UTF_8),
        "pkg/main.py" to mainSrc.toByteArray(Charsets.UTF_8),
      ),
    )

    val result = LocalZipDecoder.decode(zip, "bundle.zip")
    assertTrue("Expected Success, got $result", result is LocalZipDecodeResult.Success)
    val ok = result as LocalZipDecodeResult.Success
    assertEquals("main.py", ok.entries[ok.selectedIndex].saveFileName)
    assertEquals(mainSrc, ok.entries[ok.selectedIndex].decodedText)
    assertEquals(2, ok.entries.size)
  }

  @Test
  fun plainZipFindsMainePy() {
    val maineSrc = "print('hello from maine')\n"
    val zip = buildZip(
      mapOf(
        "nested/maine.py" to maineSrc.toByteArray(Charsets.UTF_8),
        "README.txt" to "ignore me".toByteArray(Charsets.UTF_8),
      ),
    )

    val result = LocalZipDecoder.decode(zip, "maine_pack.zip")
    assertTrue("Expected Success, got $result", result is LocalZipDecodeResult.Success)
    val ok = result as LocalZipDecodeResult.Success
    assertEquals("maine.py", ok.entries.first().saveFileName)
    assertEquals(maineSrc, ok.entries.first().decodedText)
  }

  @Test
  fun zipWithPyLock01MainPyRequiresAndUnlocksWithPassword() {
    val plainSrc = "x = 123\nprint('unlocked', x)\n"
    val lockedLoader = PyLockCipher.encryptToLoaderScript(plainSrc, "SecretPass99", iterations = 2_000)
    val zip = buildZip(mapOf("main.py" to lockedLoader.toByteArray(Charsets.UTF_8)))

    val noPwd = LocalZipDecoder.decode(zip, "locked.zip")
    assertTrue("Expected PasswordRequired, got $noPwd", noPwd is LocalZipDecodeResult.PasswordRequired)

    val withPwd = LocalZipDecoder.decode(zip, "locked.zip", candidatePasswords = listOf("SecretPass99"))
    assertTrue("Expected Success, got $withPwd", withPwd is LocalZipDecodeResult.Success)
    val ok = withPwd as LocalZipDecodeResult.Success
    assertEquals("main.py", ok.entries.first().saveFileName)
    assertEquals(plainSrc, ok.entries.first().decodedText)
    assertTrue(ok.entries.first().unlockLayer.contains("PYLOCK01"))
  }

  @Test
  fun zipWithArLock01AndA9xbdAndNestedZipDecodesCleanly() {
    val masterKey = ByteArray(32) { (it * 7 + 3).toByte() }
    val maineSrc = "print('decoded maine from nested a9xbd')\n"
    val arlockBytes = PyLockCipher.encryptAnyFileBytes(
      rawBytes = maineSrc.toByteArray(Charsets.UTF_8),
      originalFileName = "maine.py",
      password = "VaultPassword42",
      iterations = 2_000,
    )
    val innerZip = buildZip(mapOf("payload.arlock" to arlockBytes))
    val cloakedOuterZip = PyLockCipher.encryptA9xbdBytes(innerZip, "inner.zip", masterKey)
    val outerZip = buildZip(mapOf("vault.a9xbd" to cloakedOuterZip))

    val result = LocalZipDecoder.decode(
      rawBytes = outerZip,
      archiveName = "outer.zip",
      candidatePasswords = listOf("VaultPassword42"),
      appMasterKey = masterKey,
    )
    assertTrue("Expected Success, got $result", result is LocalZipDecodeResult.Success)
    val ok = result as LocalZipDecodeResult.Success
    assertEquals("maine.py", ok.entries.first().saveFileName)
    assertEquals(maineSrc, ok.entries.first().decodedText)
  }
}
