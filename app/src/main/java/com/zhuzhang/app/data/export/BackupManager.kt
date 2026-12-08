package com.zhuzhang.app.data.export

import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.BudgetConfigEntity
import com.zhuzhang.app.data.local.CategoryEntity
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.PaymentTagCrossRef
import com.zhuzhang.app.data.local.ProjectEntity
import com.zhuzhang.app.data.local.ProjectTagCrossRef
import com.zhuzhang.app.data.local.TagEntity
import com.zhuzhang.app.data.local.VendorEntity
import com.zhuzhang.app.data.local.WishlistItemEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupMeta(
    val formatVersion: Int = 1,
    val appName: String = "筑账",
    val exportedAt: Long = System.currentTimeMillis(),
    val attachmentCount: Int = 0
)

@Serializable
data class BackupSnapshot(
    val meta: BackupMeta = BackupMeta(),
    val budgetConfig: BudgetConfigEntity = BudgetConfigEntity(),
    val categories: List<CategoryEntity> = emptyList(),
    val projects: List<ProjectEntity> = emptyList(),
    val paymentPlans: List<PaymentPlanEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val wishlistItems: List<WishlistItemEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val projectTags: List<ProjectTagCrossRef> = emptyList(),
    val paymentTags: List<PaymentTagCrossRef> = emptyList(),
    val attachments: List<AttachmentEntity> = emptyList(),
    val vendors: List<VendorEntity> = emptyList()
)

data class StagedBackup(
    val snapshot: BackupSnapshot,
    val stagingDir: File,
    val restoredImagesCount: Int
)

data class RestoredBackupResult(
    val snapshot: BackupSnapshot,
    val restoredImagesCount: Int
)

object BackupCodec {
    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private const val ENTRY_DATA_JSON = "data.json"
    private const val ENTRY_META_JSON = "backup_meta.json"
    private const val ATTACHMENTS_PREFIX = "attachments/"

    fun encodeSnapshot(snapshot: BackupSnapshot): String = json.encodeToString(snapshot)

    fun decodeSnapshot(raw: String): BackupSnapshot = json.decodeFromString(raw)

    /**
     * Writes full snapshot JSON + all referenced attachment image files into a ZIP archive.
     */
    fun writeZipBackup(
        snapshot: BackupSnapshot,
        attachmentsDir: File,
        outputStream: OutputStream
    ): Int {
        var bundledImages = 0
        val existingFiles = snapshot.attachments
            .map { it.relativePath }
            .distinct()
            .mapNotNull { rel ->
                val f = File(attachmentsDir, rel)
                if (f.exists() && f.isFile) rel to f else null
            }

        val updatedMeta = snapshot.meta.copy(
            exportedAt = System.currentTimeMillis(),
            attachmentCount = existingFiles.size
        )
        val finalSnapshot = snapshot.copy(meta = updatedMeta)

        ZipOutputStream(outputStream).use { zos ->
            zos.putNextEntry(ZipEntry(ENTRY_META_JSON))
            zos.write(json.encodeToString(updatedMeta).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry(ENTRY_DATA_JSON))
            zos.write(encodeSnapshot(finalSnapshot).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            for ((relPath, file) in existingFiles) {
                val safeName = File(relPath).name
                zos.putNextEntry(ZipEntry("$ATTACHMENTS_PREFIX$safeName"))
                file.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
                bundledImages++
            }
        }
        return bundledImages
    }

    /**
     * Streams a ZIP backup archive directly into a fresh staging directory on disk (zero OOM risk
     * for large photo libraries) WITHOUT touching the live attachments directory yet.
     * Caller should commit the DB transaction first, then call [commitStagingDir] on success
     * or [discardStagingDir] on failure.
     */
    fun extractZipToStaging(
        inputStream: InputStream,
        parentDir: File
    ): StagedBackup {
        val stagingDir = File(parentDir, "attachments_staging_${UUID.randomUUID().toString().take(8)}")
        if (!stagingDir.exists()) stagingDir.mkdirs()

        try {
            var snapshotJson: String? = null
            var restoredCount = 0

            ZipInputStream(inputStream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name
                        when {
                            name == ENTRY_DATA_JSON -> {
                                snapshotJson = zis.readBytes().toString(Charsets.UTF_8)
                            }
                            name.startsWith(ATTACHMENTS_PREFIX) -> {
                                val fileName = File(name).name
                                if (fileName.isNotEmpty() && !fileName.contains("..")) {
                                    val outFile = File(stagingDir, fileName)
                                    FileOutputStream(outFile).use { fos ->
                                        zis.copyTo(fos)
                                    }
                                    restoredCount++
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val rawJson = snapshotJson ?: throw IllegalArgumentException("备份文件无效：未找到 data.json")
            val snapshot = decodeSnapshot(rawJson)
            return StagedBackup(
                snapshot = snapshot,
                stagingDir = stagingDir,
                restoredImagesCount = restoredCount
            )
        } catch (t: Throwable) {
            discardStagingDir(stagingDir)
            throw t
        }
    }

    /**
     * Atomically swaps staged attachment files into [targetAttachmentsDir] after DB commit succeeds.
     */
    fun commitStagingDir(stagingDir: File, targetAttachmentsDir: File) {
        val backupOldDir = File(
            targetAttachmentsDir.parentFile ?: stagingDir.parentFile,
            "attachments_old_${UUID.randomUUID().toString().take(6)}"
        )
        val movedOld = targetAttachmentsDir.exists() && targetAttachmentsDir.renameTo(backupOldDir)
        if (movedOld) {
            if (stagingDir.renameTo(targetAttachmentsDir)) {
                backupOldDir.deleteRecursively()
                return
            } else {
                // Roll back rename and fall back to in-place copy
                backupOldDir.renameTo(targetAttachmentsDir)
            }
        }
        // Fallback path (e.g., cross-mount or target didn't exist)
        if (!targetAttachmentsDir.exists()) targetAttachmentsDir.mkdirs()
        targetAttachmentsDir.listFiles()?.forEach { it.delete() }
        stagingDir.listFiles()?.forEach { src ->
            src.copyTo(File(targetAttachmentsDir, src.name), overwrite = true)
        }
        stagingDir.deleteRecursively()
    }

    fun discardStagingDir(stagingDir: File) {
        runCatching { stagingDir.deleteRecursively() }
    }

    /**
     * Convenience wrapper for single-step extraction + commit (used in tests).
     */
    fun readZipBackup(
        inputStream: InputStream,
        targetAttachmentsDir: File
    ): RestoredBackupResult {
        val parent = targetAttachmentsDir.parentFile ?: targetAttachmentsDir
        val staged = extractZipToStaging(inputStream, parent)
        commitStagingDir(staged.stagingDir, targetAttachmentsDir)
        return RestoredBackupResult(
            snapshot = staged.snapshot,
            restoredImagesCount = staged.restoredImagesCount
        )
    }
}
