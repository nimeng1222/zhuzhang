package com.zhuzhang.app

import com.zhuzhang.app.data.export.BackupCodec
import com.zhuzhang.app.data.export.BackupSnapshot
import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.AttachmentOwnerType
import com.zhuzhang.app.data.local.BudgetConfigEntity
import com.zhuzhang.app.data.local.CategoryEntity
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.ProjectEntity
import com.zhuzhang.app.data.local.VendorEntity
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

class BackupSerializationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun zipBackupRoundTripsDataVendorsDepositsAndAttachmentImages() {
        val srcAttDir = tempFolder.newFolder("src_att")
        val fakeImageBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 4, 5)
        File(srcAttDir, "invoice_01.jpg").writeBytes(fakeImageBytes)

        val snapshot = BackupSnapshot(
            budgetConfig = BudgetConfigEntity(bookName = "阳光城120平", totalBudgetFen = 35_000_000L),
            categories = listOf(CategoryEntity(id = 1, name = "门窗定制")),
            vendors = listOf(VendorEntity(id = 1, name = "红星五金店", phone = "13700137666")),
            projects = listOf(ProjectEntity(id = 10, name = "全屋窗户", categoryId = 1, contractTotalFen = 3_000_000L)),
            payments = listOf(
                PaymentEntity(
                    id = 100,
                    projectId = 10,
                    categoryId = 1,
                    stageLabel = "物业押金",
                    amountFen = 300_000L,
                    isDeposit = true
                )
            ),
            attachments = listOf(
                AttachmentEntity(
                    id = 1,
                    ownerType = AttachmentOwnerType.PAYMENT.name,
                    ownerId = 100,
                    relativePath = "invoice_01.jpg"
                )
            )
        )

        val out = ByteArrayOutputStream()
        val count = BackupCodec.writeZipBackup(snapshot, srcAttDir, out)
        assertEquals(1, count)

        val dstAttDir = tempFolder.newFolder("dst_att")
        val restored = BackupCodec.readZipBackup(ByteArrayInputStream(out.toByteArray()), dstAttDir)

        assertEquals("阳光城120平", restored.snapshot.budgetConfig.bookName)
        assertEquals(35_000_000L, restored.snapshot.budgetConfig.totalBudgetFen)
        assertEquals(1, restored.snapshot.vendors.size)
        assertEquals("红星五金店", restored.snapshot.vendors.first().name)
        assertEquals(1, restored.snapshot.projects.size)
        assertTrue(restored.snapshot.payments.first().isDeposit)
        assertEquals(1, restored.restoredImagesCount)

        val restoredFile = File(dstAttDir, "invoice_01.jpg")
        assertTrue(restoredFile.exists())
        assertArrayEquals(fakeImageBytes, restoredFile.readBytes())
    }

    @Test
    fun stagedExtractLeavesLiveAttachmentsUntouchedWhenDiscardedOnDbFailure() {
        val srcAttDir = tempFolder.newFolder("src_att2")
        File(srcAttDir, "new_img.jpg").writeBytes(byteArrayOf(9, 8, 7))

        val snapshot = BackupSnapshot(
            attachments = listOf(
                AttachmentEntity(id = 1, ownerType = AttachmentOwnerType.PAYMENT.name, ownerId = 1, relativePath = "new_img.jpg")
            )
        )
        val zipOut = ByteArrayOutputStream()
        BackupCodec.writeZipBackup(snapshot, srcAttDir, zipOut)

        val rootDir = tempFolder.newFolder("app_files")
        val liveDir = File(rootDir, "attachments").apply { mkdirs() }
        val existingBytes = byteArrayOf(1, 2, 3, 4)
        File(liveDir, "existing_precious.jpg").writeBytes(existingBytes)

        // Extract to staging, then simulate DB transaction failure by discarding staging
        val staged = BackupCodec.extractZipToStaging(ByteArrayInputStream(zipOut.toByteArray()), rootDir)
        BackupCodec.discardStagingDir(staged.stagingDir)

        assertFalse(staged.stagingDir.exists())
        assertTrue(File(liveDir, "existing_precious.jpg").exists())
        assertArrayEquals(existingBytes, File(liveDir, "existing_precious.jpg").readBytes())
        assertFalse(File(liveDir, "new_img.jpg").exists())
    }
}
