package com.zhuzhang.app

import com.zhuzhang.app.data.update.AppUpdater
import com.zhuzhang.app.data.update.VersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AppUpdaterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun writeApkLikeZip(
        name: String = "app.apk",
        manifest: Boolean = true,
        dex: Boolean = true,
        stored: Boolean = false
    ): File {
        val file = tempFolder.newFile(name)
        val entries = buildMap {
            if (manifest) put("AndroidManifest.xml", "<manifest package=\"com.zhuzhang.app\"/>".toByteArray())
            if (dex) put("classes.dex", ByteArray(4096) { (it % 251).toByte() })
            put("resources.arsc", ByteArray(512) { (it % 97).toByte() })
        }
        ZipOutputStream(file.outputStream()).use { zos ->
            entries.forEach { (entryName, bytes) ->
                val entry = ZipEntry(entryName)
                if (stored) {
                    entry.method = ZipEntry.STORED
                    entry.size = bytes.size.toLong()
                    entry.compressedSize = bytes.size.toLong()
                    entry.crc = CRC32().apply { update(bytes) }.value
                }
                zos.putNextEntry(entry)
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return file
    }

    @Test
    fun inspectApkStructureAcceptsApkLikeZip() {
        val structure = AppUpdater.inspectApkStructure(writeApkLikeZip())
        assertNotNull(structure)
        assertEquals(3, structure!!.entryCount)
        assertTrue(structure.hasManifest)
        assertTrue(structure.hasDex)
    }

    @Test
    fun inspectApkStructureReportsMissingManifestOrDex() {
        val noManifest = AppUpdater.inspectApkStructure(writeApkLikeZip(name = "no-manifest.apk", manifest = false))
        assertNotNull(noManifest)
        assertFalse(noManifest!!.hasManifest)
        assertTrue(noManifest.hasDex)

        val noDex = AppUpdater.inspectApkStructure(writeApkLikeZip(name = "no-dex.apk", dex = false))
        assertNotNull(noDex)
        assertTrue(noDex!!.hasManifest)
        assertFalse(noDex.hasDex)
    }

    @Test
    fun inspectApkStructureRejectsHtmlAndEmptyFiles() {
        val html = tempFolder.newFile("page.apk")
        html.writeText("<!DOCTYPE html><html><body>Sign in</body></html>")
        assertNull(AppUpdater.inspectApkStructure(html))

        val empty = tempFolder.newFile("empty.apk")
        assertNull(AppUpdater.inspectApkStructure(empty))
        assertNull(AppUpdater.inspectApkStructure(File(tempFolder.root, "missing.apk")))
    }

    @Test
    fun inspectApkStructureRejectsTruncatedZip() {
        val bytes = writeApkLikeZip(name = "truncated.apk").readBytes()
        val truncated = tempFolder.newFile("truncated-cut.apk")
        truncated.writeBytes(bytes.copyOf(bytes.size - 40))
        assertNull(AppUpdater.inspectApkStructure(truncated))
    }

    @Test
    fun inspectApkStructureRejectsCorruptedEntry() {
        val file = writeApkLikeZip(name = "corrupted.apk", stored = true)
        val bytes = file.readBytes()
        // 第一个条目（AndroidManifest.xml）的本地头：30 字节固定头 + 文件名 + 扩展字段
        val nameLen = (bytes[26].toInt() and 0xff) or ((bytes[27].toInt() and 0xff) shl 8)
        val extraLen = (bytes[28].toInt() and 0xff) or ((bytes[29].toInt() and 0xff) shl 8)
        val dataStart = 30 + nameLen + extraLen
        bytes[dataStart + 3] = (bytes[dataStart + 3].toInt() xor 0x5a).toByte()
        file.writeBytes(bytes)
        assertNull(AppUpdater.inspectApkStructure(file))
    }

    @Test
    fun versionComparatorHandlesSemverAndTagPrefixes() {
        assertTrue(VersionComparator.isNewer("v1.2.1", "1.2.0"))
        assertTrue(VersionComparator.isNewer("v1.10.0", "1.2.9"))
        assertTrue(VersionComparator.isNewer("2.0.0", "1.9.9"))
        assertFalse(VersionComparator.isNewer("v1.2.0", "1.2.0"))
        assertFalse(VersionComparator.isNewer("v1.1.1", "1.2.0"))
        assertFalse(VersionComparator.isNewer("V1.2.0-rc1", "1.2.0"))
    }

    @Test
    fun formatFileSizeHandlesKbAndMb() {
        assertEquals("", AppUpdater.formatFileSize(0L))
        assertEquals("16 KB", AppUpdater.formatFileSize(16L * 1024L + 100L))
        assertEquals("512 KB", AppUpdater.formatFileSize(512L * 1024L))
        assertEquals("12.4 MB", AppUpdater.formatFileSize(12_983_475L))
    }

    @Test
    fun parseReleaseJsonExtractsApkAssetAndReleaseNotes() {
        val sampleJson = """
            {
              "tag_name": "v1.3.0",
              "name": "筑账 v1.3.0",
              "body": "- 新增分类预算预警\n- 优化记账体验",
              "html_url": "https://github.com/nimeng1222/zhuzhang/releases/tag/v1.3.0",
              "published_at": "2026-12-10T08:00:00Z",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://github.com/nimeng1222/zhuzhang/releases/download/v1.3.0/checksums.txt",
                  "size": 256
                },
                {
                  "name": "zhuzhang-v1.3.0.apk",
                  "browser_download_url": "https://github.com/nimeng1222/zhuzhang/releases/download/v1.3.0/zhuzhang-v1.3.0.apk",
                  "size": 12800000
                }
              ]
            }
        """.trimIndent()

        val info = AppUpdater.parseReleaseJson(sampleJson)
        assertEquals("v1.3.0", info.tagName)
        assertEquals("1.3.0", info.versionName)
        assertEquals("2026-12-10", info.publishedAt)
        assertEquals("zhuzhang-v1.3.0.apk", info.apkFileName)
        assertEquals(12800000L, info.apkSizeBytes)
        assertTrue(info.apkDownloadUrl!!.endsWith(".apk"))
        assertTrue(info.releaseNotes.contains("分类预算预警"))
        assertEquals("12.2 MB", AppUpdater.formatFileSize(info.apkSizeBytes))
    }
}
