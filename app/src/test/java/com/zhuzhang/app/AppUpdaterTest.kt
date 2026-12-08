package com.zhuzhang.app

import com.zhuzhang.app.data.update.AppUpdater
import com.zhuzhang.app.data.update.VersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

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
