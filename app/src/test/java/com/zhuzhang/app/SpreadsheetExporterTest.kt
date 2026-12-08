package com.zhuzhang.app

import com.zhuzhang.app.data.export.SpreadsheetExporter
import com.zhuzhang.app.data.local.BudgetConfigEntity
import com.zhuzhang.app.data.local.CategoryEntity
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.ProjectEntity
import com.zhuzhang.app.data.local.VendorEntity
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.domain.AccountingEngine
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class SpreadsheetExporterTest {

    @Test
    fun exportExcelCreatesValidFourSheetWorkbook() {
        val config = BudgetConfigEntity(bookName = "测试新家 & 账本", totalBudgetFen = 30_000_000L)
        val cats = listOf(CategoryEntity(id = 1, name = "门窗定制"))
        val proj = ProjectEntity(id = 1, name = "断桥铝窗户", categoryId = 1, contractTotalFen = 3_000_000L)
        val pay = PaymentEntity(id = 1, projectId = 1, categoryId = 1, type = PaymentType.CONTRACT.name, stageLabel = "定金", amountFen = 500_000L)
        val wish = WishlistItemEntity(id = 1, name = "美的冰箱", categoryId = 1, estimatedAmountFen = 650_000L)

        val summary = AccountingEngine.computeProjectSummary(proj, cats[0], emptyList(), listOf(pay), emptyList(), emptyList())
        val vendorSummaries = AccountingEngine.computeVendorSummaries(
            listOf(VendorEntity(id = 1, name = "红星五金店", contact = "陈老板")),
            listOf(summary),
            listOf(pay)
        )
        val overview = AccountingEngine.computeBudgetOverview(config, listOf(summary), listOf(pay), listOf(wish))

        val out = ByteArrayOutputStream()
        SpreadsheetExporter.exportExcel(out, config, overview, cats, listOf(summary), listOf(pay), listOf(wish), vendorSummaries)

        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entries[e.name] = zis.readBytes().toString(Charsets.UTF_8)
                zis.closeEntry()
                e = zis.nextEntry
            }
        }

        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertTrue(entries.containsKey("xl/styles.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet2.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet3.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet4.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet5.xml"))
        assertTrue(entries["xl/worksheets/sheet1.xml"]!!.contains("测试新家 &amp; 账本"))
        assertTrue(entries["xl/worksheets/sheet2.xml"]!!.contains("断桥铝窗户"))
        assertTrue(entries["xl/worksheets/sheet3.xml"]!!.contains("定金"))
        assertTrue(entries["xl/worksheets/sheet4.xml"]!!.contains("美的冰箱"))
        assertTrue(entries["xl/worksheets/sheet5.xml"]!!.contains("红星五金店"))
    }

    @Test
    fun exportCsvIncludesUtf8BomAndEscapedValues() {
        val cats = listOf(CategoryEntity(id = 1, name = "硬装施工"))
        val proj = ProjectEntity(id = 1, name = "装修公司", categoryId = 1)
        val pay = PaymentEntity(
            id = 1, projectId = 1, categoryId = 1, type = PaymentType.CONTRACT.name,
            stageLabel = "首期,含定金", amountFen = 4_000_000L, note = "包含\"水电\"预算"
        )
        val out = ByteArrayOutputStream()
        SpreadsheetExporter.exportPaymentsCsv(out, cats, listOf(proj), listOf(pay))

        val text = out.toByteArray().toString(Charsets.UTF_8)
        assertTrue(text.startsWith("\uFEFF"))
        assertTrue(text.contains("\"首期,含定金\""))
        assertTrue(text.contains("\"包含\"\"水电\"\"预算\""))
    }
}
