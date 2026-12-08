package com.zhuzhang.app.data.export

import com.zhuzhang.app.data.local.BudgetConfigEntity
import com.zhuzhang.app.data.local.CategoryEntity
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.ProjectEntity
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.data.local.WishlistStatus
import com.zhuzhang.app.domain.AccountingEngine
import com.zhuzhang.app.domain.BudgetOverview
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.ProjectSummary
import com.zhuzhang.app.domain.VendorSummary
import java.io.OutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin, zero-dependency OpenXML (.xlsx) and UTF-8 BOM (.csv) exporter.
 * Produces a 4-sheet Excel workbook compatible with Microsoft Excel, WPS, and Apple Numbers:
 * 1. 预算总览
 * 2. 项目进度
 * 3. 支付明细
 * 4. 待购清单
 */
object SpreadsheetExporter {

    sealed class CellValue {
        data class Text(val value: String) : CellValue()
        data class Number(val value: Double) : CellValue()
    }

    data class SheetData(
        val name: String,
        val headers: List<String>,
        val rows: List<List<CellValue>>,
        val colWidths: List<Double> = emptyList()
    )

    private fun fenToYuanDouble(fen: Long): Double =
        BigDecimal(fen).divide(BigDecimal(100), 2, RoundingMode.HALF_UP).toDouble()

    fun exportExcel(
        outputStream: OutputStream,
        config: BudgetConfigEntity,
        overview: BudgetOverview,
        categories: List<CategoryEntity>,
        projectSummaries: List<ProjectSummary>,
        payments: List<PaymentEntity>,
        wishlistItems: List<WishlistItemEntity>,
        vendorSummaries: List<VendorSummary> = emptyList()
    ) {
        val catMap = categories.associateBy { it.id }
        val projMap = projectSummaries.associate { it.project.id to it.project }

        val sheets = buildList {
            add(buildOverviewSheet(config, overview))
            add(buildProjectsSheet(projectSummaries))
            add(buildPaymentsSheet(payments, catMap, projMap))
            add(buildWishlistSheet(wishlistItems, catMap))
            if (vendorSummaries.isNotEmpty()) {
                add(buildVendorsSheet(vendorSummaries))
            }
        }

        writeXlsxWorkbook(sheets, outputStream)
    }

    fun exportPaymentsCsv(
        outputStream: OutputStream,
        categories: List<CategoryEntity>,
        projects: List<ProjectEntity>,
        payments: List<PaymentEntity>
    ) {
        val catMap = categories.associateBy { it.id }
        val projMap = projects.associateBy { it.id }
        val sorted = payments.sortedByDescending { it.paidAt }

        val sb = StringBuilder()
        // UTF-8 BOM so Excel on Windows/Mac opens Chinese cleanly without garbling
        sb.append('\uFEFF')
        sb.appendLine("日期,所属项目,大类,款项类型,款项节点,金额(元),付款方式,付款人,商家/收款方,备注")

        for (p in sorted) {
            val signed = AccountingEngine.signedPaymentFen(p)
            val cols = listOf(
                DateFormatters.formatDate(p.paidAt),
                p.projectId?.let { projMap[it]?.name } ?: "零星支出",
                catMap[p.categoryId]?.name ?: "未分类",
                paymentTypeLabel(p.paymentTypeEnum()),
                p.stageLabel,
                BigDecimal(signed).divide(BigDecimal(100), 2, RoundingMode.HALF_UP).toPlainString(),
                p.paymentMethod,
                p.payer,
                p.vendorName,
                p.note
            )
            sb.appendLine(cols.joinToString(",") { escapeCsv(it) })
        }

        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    private fun buildOverviewSheet(config: BudgetConfigEntity, overview: BudgetOverview): SheetData {
        val rows = listOf(
            listOf(CellValue.Text("账本名称"), CellValue.Text(config.bookName), CellValue.Text("")),
            listOf(CellValue.Text("导出日期"), CellValue.Text(DateFormatters.formatDateCn(System.currentTimeMillis())), CellValue.Text("")),
            listOf(CellValue.Text("总预算"), CellValue.Number(fenToYuanDouble(overview.totalBudgetFen)), CellValue.Text("顶层设定总预算")),
            listOf(CellValue.Text("已实付总额"), CellValue.Number(fenToYuanDouble(overview.paidTotalFen)), CellValue.Text("含项目已付、增项、零星支出，已冲减退款")),
            listOf(CellValue.Text("已签待付尾款"), CellValue.Number(fenToYuanDouble(overview.committedDueFen)), CellValue.Text("所有未结清项目的剩余待付总额")),
            listOf(CellValue.Text("待购清单预估"), CellValue.Number(fenToYuanDouble(overview.wishlistPlannedFen)), CellValue.Text("尚未下单的规划采购预估总额")),
            listOf(CellValue.Text("剩余预算（不含待购）"), CellValue.Number(fenToYuanDouble(overview.remainingWithoutWishlistFen)), CellValue.Text("总预算 - 已实付 - 已签待付")),
            listOf(CellValue.Text("真正剩余机动预算（含待购）"), CellValue.Number(fenToYuanDouble(overview.remainingWithWishlistFen)), CellValue.Text("总预算 - 已实付 - 已签待付 - 待购预估"))
        )
        return SheetData(
            name = "预算总览",
            headers = listOf("统计项", "金额(元)", "说明"),
            rows = rows,
            colWidths = listOf(28.0, 18.0, 42.0)
        )
    }

    private fun buildProjectsSheet(summaries: List<ProjectSummary>): SheetData {
        val rows = summaries.map { s ->
            val p = s.project
            listOf(
                CellValue.Text(p.name),
                CellValue.Text(s.category?.name ?: "未分类"),
                CellValue.Text(if (p.isSettled()) "已结清" else "进行中"),
                if (p.contractTotalFen != null) CellValue.Number(fenToYuanDouble(p.contractTotalFen)) else CellValue.Text("未设合同价"),
                CellValue.Number(fenToYuanDouble(s.contractPaidNetFen)),
                CellValue.Number(fenToYuanDouble(s.addonNetFen)),
                CellValue.Number(fenToYuanDouble(s.totalPaidNetFen)),
                CellValue.Number(fenToYuanDouble(s.remainingDueFen)),
                CellValue.Text(p.vendorName),
                CellValue.Text(listOf(p.vendorContact, p.vendorPhone).filter { it.isNotBlank() }.joinToString(" ")),
                CellValue.Text(p.note)
            )
        }
        return SheetData(
            name = "项目进度",
            headers = listOf("项目名称", "大类", "状态", "原合同总价(元)", "合同内已付(元)", "合同外增项(元)", "实际总已付(元)", "待付尾款(元)", "商家", "联系人/电话", "备注"),
            rows = rows,
            colWidths = listOf(22.0, 12.0, 10.0, 15.0, 15.0, 15.0, 15.0, 15.0, 18.0, 20.0, 28.0)
        )
    }

    private fun buildPaymentsSheet(
        payments: List<PaymentEntity>,
        catMap: Map<Long, CategoryEntity>,
        projMap: Map<Long, ProjectEntity>
    ): SheetData {
        val rows = payments.sortedByDescending { it.paidAt }.map { p ->
            val signed = AccountingEngine.signedPaymentFen(p)
            listOf(
                CellValue.Text(DateFormatters.formatDate(p.paidAt)),
                CellValue.Text(p.projectId?.let { projMap[it]?.name } ?: "零星支出"),
                CellValue.Text(catMap[p.categoryId]?.name ?: "未分类"),
                CellValue.Text(paymentTypeLabel(p.paymentTypeEnum())),
                CellValue.Text(p.stageLabel),
                CellValue.Number(fenToYuanDouble(signed)),
                CellValue.Text(p.paymentMethod),
                CellValue.Text(p.payer),
                CellValue.Text(p.vendorName),
                CellValue.Text(p.note)
            )
        }
        return SheetData(
            name = "支付明细",
            headers = listOf("日期", "所属项目", "大类", "款项类型", "款项节点", "实付金额(元)", "付款方式", "付款人", "商家", "备注"),
            rows = rows,
            colWidths = listOf(13.0, 22.0, 12.0, 12.0, 16.0, 15.0, 12.0, 10.0, 18.0, 28.0)
        )
    }

    private fun buildWishlistSheet(
        items: List<WishlistItemEntity>,
        catMap: Map<Long, CategoryEntity>
    ): SheetData {
        val rows = items.map { item ->
            val statusStr = when (item.status) {
                WishlistStatus.PLANNED.name -> "待购规划中"
                WishlistStatus.CONVERTED.name -> "已转正式购买"
                else -> "已取消"
            }
            listOf(
                CellValue.Text(item.name),
                CellValue.Text(catMap[item.categoryId]?.name ?: "未分类"),
                CellValue.Number(fenToYuanDouble(item.estimatedAmountFen)),
                CellValue.Text(statusStr),
                CellValue.Text(item.note)
            )
        }
        return SheetData(
            name = "待购清单",
            headers = listOf("物品/项目名", "大类", "预估金额(元)", "状态", "备注"),
            rows = rows,
            colWidths = listOf(24.0, 14.0, 16.0, 14.0, 32.0)
        )
    }

    private fun buildVendorsSheet(vendors: List<VendorSummary>): SheetData {
        val rows = vendors.map { v ->
            listOf(
                CellValue.Text(v.name),
                CellValue.Number(v.payments.size.toDouble()),
                CellValue.Number(v.loosePaymentsCount.toDouble()),
                CellValue.Number(v.projects.size.toDouble()),
                CellValue.Number(fenToYuanDouble(v.totalPaidNetFen)),
                CellValue.Number(fenToYuanDouble(v.remainingDueFen)),
                CellValue.Text(listOf(v.contact, v.phone).filter { it.isNotBlank() }.joinToString(" ")),
                CellValue.Text(v.address),
                CellValue.Text(v.note)
            )
        }
        return SheetData(
            name = "商家汇总",
            headers = listOf("商家/店铺名", "总支付笔数", "零星笔数", "关联项目数", "累计实付(元)", "关联待付(元)", "联系人/电话", "摊位/地址", "备注"),
            rows = rows,
            colWidths = listOf(22.0, 12.0, 10.0, 12.0, 15.0, 15.0, 20.0, 24.0, 26.0)
        )
    }

    private fun paymentTypeLabel(type: PaymentType): String = when (type) {
        PaymentType.CONTRACT -> "合同分期"
        PaymentType.ADDON -> "合同增项"
        PaymentType.REFUND -> "退款冲减"
        PaymentType.LOOSE -> "零星单笔"
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun xmlEscape(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\n' || ch == '\r' || ch == '\t') sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun colIndexToLetter(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun writeXlsxWorkbook(sheets: List<SheetData>, outputStream: OutputStream) {
        ZipOutputStream(outputStream).use { zos ->
            // 1. [Content_Types].xml
            val sheetOverrides = sheets.indices.joinToString("\n") { i ->
                """  <Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
            }
            writeZipEntry(
                zos,
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
$sheetOverrides
</Types>"""
            )

            // 2. _rels/.rels
            writeZipEntry(
                zos,
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            // 3. xl/workbook.xml
            val sheetDefs = sheets.mapIndexed { i, sheet ->
                """    <sheet name="${xmlEscape(sheet.name)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>"""
            }.joinToString("\n")
            writeZipEntry(
                zos,
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
$sheetDefs
  </sheets>
</workbook>"""
            )

            // 4. xl/_rels/workbook.xml.rels
            val wbRels = sheets.indices.joinToString("\n") { i ->
                """  <Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>"""
            }
            val stylesRelId = sheets.size + 1
            writeZipEntry(
                zos,
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
$wbRels
  <Relationship Id="rId$stylesRelId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )

            // 5. xl/styles.xml (style 0 = default, style 1 = bold charcoal header with white text, style 2 = currency #,##0.00)
            writeZipEntry(
                zos,
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="1">
    <numFmt numFmtId="164" formatCode="#,##0.00"/>
  </numFmts>
  <fonts count="2">
    <font><sz val="11"/><name val="Arial"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Arial"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1F2024"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""
            )

            // 6. Worksheets
            sheets.forEachIndexed { idx, sheet ->
                writeZipEntry(zos, "xl/worksheets/sheet${idx + 1}.xml", buildSheetXml(sheet))
            }
        }
    }

    private fun buildSheetXml(sheet: SheetData): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")

        if (sheet.colWidths.isNotEmpty()) {
            sb.append("<cols>")
            sheet.colWidths.forEachIndexed { i, w ->
                sb.append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""")
            }
            sb.append("</cols>")
        }

        sb.append("<sheetData>")

        // Header row (row 1, style 1)
        sb.append("""<row r="1">""")
        sheet.headers.forEachIndexed { cIdx, title ->
            val ref = "${colIndexToLetter(cIdx)}1"
            sb.append("""<c r="$ref" t="inlineStr" s="1"><is><t>${xmlEscape(title)}</t></is></c>""")
        }
        sb.append("</row>")

        // Data rows
        sheet.rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 2
            sb.append("""<row r="$rowNum">""")
            row.forEachIndexed { cIdx, cell ->
                val ref = "${colIndexToLetter(cIdx)}$rowNum"
                when (cell) {
                    is CellValue.Text -> {
                        sb.append("""<c r="$ref" t="inlineStr"><is><t>${xmlEscape(cell.value)}</t></is></c>""")
                    }
                    is CellValue.Number -> {
                        sb.append("""<c r="$ref" s="2"><v>${cell.value}</v></c>""")
                    }
                }
            }
            sb.append("</row>")
        }

        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun writeZipEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }
}
