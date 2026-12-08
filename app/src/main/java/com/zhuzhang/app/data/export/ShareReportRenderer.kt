package com.zhuzhang.app.data.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.ui.state.MainUiState
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max

/**
 * Pure-Android high-DPI (1080px wide) editorial long-image renderer in Style D (Modern Terracotta & Dark Hero Card).
 * Designed for crisp sharing to WeChat/family chats completely offline.
 */
object ShareReportRenderer {

    private const val WIDTH = 1080
    private const val PAD_X = 56f
    private const val CARD_W = WIDTH - PAD_X * 2f

    private val colCanvas = Color.parseColor("#F2F0EC")
    private val colSurface = Color.parseColor("#FFFFFF")
    private val colBorder = Color.parseColor("#E5E1D9")
    private val colTextPrimary = Color.parseColor("#1A1A1A")
    private val colTextSecondary = Color.parseColor("#54504A")
    private val colTextMuted = Color.parseColor("#7B7771")
    private val colHeroStart = Color.parseColor("#232429")
    private val colHeroEnd = Color.parseColor("#141518")
    private val colHeroBorder = Color.parseColor("#34363E")
    private val colHeroText = Color.parseColor("#FAF8F5")
    private val colHeroMuted = Color.parseColor("#A8A49E")
    private val colHeroTrack = Color.parseColor("#28FFFFFF")
    private val colHeroDivider = Color.parseColor("#26FFFFFF")
    private val colTerracotta = Color.parseColor("#C85A32")
    private val colPaidGreen = Color.parseColor("#3DA37B")
    private val colDueOrange = Color.parseColor("#E07043")
    private val colDueSoft = Color.parseColor("#FFF6F0")
    private val colPlannedSlate = Color.parseColor("#8A9AB0")
    private val colOverrunRed = Color.parseColor("#D9383A")
    private val colTrackMuted = Color.parseColor("#ECE8E0")

    fun renderReportBitmap(uiState: MainUiState): Bitmap {
        val overview = uiState.overview
        val topCategories = uiState.stats.byCategory.filter { it.paidFen > 0L || it.dueFen > 0L }.take(7)
        val activeProjects = uiState.activeProjects.take(8)
        val upcomingPlans = uiState.upcomingPlans.take(6)
        val pendingDeposits = uiState.pendingDeposits.take(5)
        val plannedWishlist = uiState.plannedWishlistItems.take(6)

        // Pass 1: Measure exact height cleanly (matches Pass 2 pixel-for-pixel)
        var totalHeight = 64f + 96f + 38f // Top brand header (198f)
        totalHeight += 408f + 36f // Hero dark card + gap

        if (pendingDeposits.isNotEmpty()) {
            totalHeight += 126f + pendingDeposits.size * 82f + 36f
        }
        if (topCategories.isNotEmpty()) {
            totalHeight += 116f + topCategories.size * 86f + 36f
        }
        if (activeProjects.isNotEmpty()) {
            totalHeight += 116f + activeProjects.size * 114f + 36f
        }
        if (upcomingPlans.isNotEmpty()) {
            totalHeight += 116f + upcomingPlans.size * 76f + 36f
        }
        if (plannedWishlist.isNotEmpty()) {
            totalHeight += 116f + plannedWishlist.size * 66f + 36f
        }
        totalHeight += 96f // Footer

        val bmpHeight = max(totalHeight.toInt(), 900)
        val bitmap = Bitmap.createBitmap(WIDTH, bmpHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(colCanvas)

        var y = 64f

        // ---- 1. Brand Header ----
        val pillPaint = fillPaint(colTerracotta)
        val pillRect = RectF(PAD_X, y, PAD_X + 276f, y + 46f)
        canvas.drawRoundRect(pillRect, 23f, 23f, pillPaint)
        canvas.drawText(
            "筑账 · 装修进度简报",
            PAD_X + 24f,
            y + 32f,
            textPaint(24f, Color.WHITE, bold = true)
        )

        val dateStr = DateFormatters.formatDateCn(System.currentTimeMillis())
        val rightDatePaint = textPaint(24f, colTextMuted, align = Paint.Align.RIGHT)
        canvas.drawText(dateStr, WIDTH - PAD_X, y + 32f, rightDatePaint)

        y += 96f
        val bookTitle = ellipsize(uiState.config.bookName.ifBlank { "新家装修账本" }, textPaint(46f, colTextPrimary, bold = true), CARD_W)
        canvas.drawText(bookTitle, PAD_X, y, textPaint(46f, colTextPrimary, bold = true))
        y += 38f

        // ---- 2. Hero Dark Budget Card ----
        val heroH = 408f
        val heroRect = RectF(PAD_X, y, WIDTH - PAD_X, y + heroH)
        val heroBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                heroRect.left, heroRect.top, heroRect.right, heroRect.bottom,
                colHeroStart, colHeroEnd, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(heroRect, 34f, 34f, heroBgPaint)
        canvas.drawRoundRect(heroRect, 34f, 34f, strokePaint(colHeroBorder, 2f))

        val hx = PAD_X + 44f
        val hr = WIDTH - PAD_X - 44f
        var hy = y + 58f

        val remainTitle = if (overview.isOverBudget) "预计已超支"
        else if (overview.includeWishlistInRemaining) "真正剩余机动预算"
        else "剩余预算（不含待购）"
        canvas.drawText(remainTitle, hx, hy, textPaint(26f, if (overview.isOverBudget) colOverrunRed else colHeroMuted))
        canvas.drawText("总预算", hr, hy, textPaint(24f, colHeroMuted, align = Paint.Align.RIGHT))

        hy += 72f
        val remainVal = MoneyFormat.formatYuan(if (overview.isOverBudget) -overview.effectiveRemainingFen else overview.effectiveRemainingFen)
        canvas.drawText(remainVal, hx, hy, textPaint(64f, if (overview.isOverBudget) colOverrunRed else colHeroText, bold = true))
        canvas.drawText(
            MoneyFormat.formatYuan(overview.totalBudgetFen),
            hr,
            hy - 12f,
            textPaint(34f, colHeroText, bold = true, align = Paint.Align.RIGHT)
        )

        // Stacked 4-tier bar
        hy += 42f
        drawStackedBar(
            canvas = canvas,
            left = hx,
            top = hy,
            width = hr - hx,
            height = 22f,
            paidFraction = overview.paidBarFraction,
            dueFraction = overview.dueBarFraction,
            planFraction = overview.wishlistBarFraction,
            trackColor = colHeroTrack
        )

        hy += 50f
        canvas.drawLine(hx, hy, hr, hy, strokePaint(colHeroDivider, 2f))

        hy += 44f
        val colW = (hr - hx) / 3f
        drawHeroMetric(canvas, hx, hy, "已实付", MoneyFormat.formatYuan(overview.paidTotalFen), colPaidGreen)
        drawHeroMetric(canvas, hx + colW, hy, "已签待付", MoneyFormat.formatYuan(overview.committedDueFen), colDueOrange)
        drawHeroMetric(canvas, hx + colW * 2f, hy, "待购预估", MoneyFormat.formatYuan(overview.wishlistPlannedFen), colPlannedSlate)

        hy += 96f
        val usageStr = String.format(Locale.US, "总预算已占用 %.1f%% · 共 %d 个项目 · %d 笔付款", overview.usagePercent, uiState.projectSummaries.size, uiState.payments.size)
        canvas.drawText(usageStr, hx, hy, textPaint(22f, colHeroMuted))

        y += heroH + 36f

        // ---- 3. Pending Deposits Banner ----
        if (pendingDeposits.isNotEmpty()) {
            val cardH = 126f + pendingDeposits.size * 82f
            val rect = RectF(PAD_X, y, WIDTH - PAD_X, y + cardH)
            canvas.drawRoundRect(rect, 28f, 28f, fillPaint(colDueSoft))
            canvas.drawRoundRect(rect, 28f, 28f, strokePaint(colDueOrange, 2f))

            var cy = y + 54f
            canvas.drawText("待退押金提醒（${uiState.pendingDeposits.size} 笔）", hx, cy, textPaint(28f, colDueOrange, bold = true))
            canvas.drawText(
                "共 ${MoneyFormat.formatYuan(uiState.pendingDepositsTotalFen)}",
                hr,
                cy,
                textPaint(28f, colDueOrange, bold = true, align = Paint.Align.RIGHT)
            )
            cy += 24f
            canvas.drawLine(hx, cy, hr, cy, strokePaint(colBorder, 1.5f))
            cy += 48f

            val rowTitleP = textPaint(25f, colTextPrimary, bold = true)
            val rowSubP = textPaint(21f, colTextMuted)
            val rowAmtP = textPaint(26f, colDueOrange, bold = true, align = Paint.Align.RIGHT)

            pendingDeposits.forEach { dep ->
                val label = ellipsize(dep.stageLabel.ifBlank { "待退押金" }, rowTitleP, 620f)
                canvas.drawText(label, hx, cy, rowTitleP)
                canvas.drawText(MoneyFormat.formatYuan(dep.amountFen), hr, cy, rowAmtP)
                val sub = listOf(DateFormatters.formatDate(dep.paidAt), dep.vendorName)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                    .ifBlank { "待退押金" }
                canvas.drawText(ellipsize(sub, rowSubP, 720f), hx, cy + 30f, rowSubP)
                cy += 82f
            }
            y += cardH + 36f
        }

        // ---- 4. Category Breakdown Card ----
        if (topCategories.isNotEmpty()) {
            val cardH = 116f + topCategories.size * 86f
            drawWhiteCard(canvas, y, cardH)
            var cy = y + 56f
            canvas.drawText("大类花费分布", hx, cy, textPaint(30f, colTextPrimary, bold = true))
            canvas.drawText("已付 + 待付", hr, cy, textPaint(22f, colTextMuted, align = Paint.Align.RIGHT))
            cy += 48f

            val maxCat = topCategories.maxOf { (it.paidFen + it.dueFen).coerceAtLeast(1L) }
            val nameP = textPaint(25f, colTextPrimary, bold = true)
            val amtP = textPaint(24f, colTextPrimary, bold = true, align = Paint.Align.RIGHT)
            val subP = textPaint(20f, colTextMuted, align = Paint.Align.RIGHT)

            topCategories.forEach { cat ->
                val catCol = runCatching { Color.parseColor(cat.colorHex) }.getOrDefault(colTerracotta)
                canvas.drawCircle(hx + 10f, cy - 8f, 9f, fillPaint(catCol))
                canvas.drawText(cat.categoryName, hx + 32f, cy, nameP)

                val sumText = MoneyFormat.formatYuan(cat.paidFen + cat.dueFen)
                canvas.drawText(sumText, hr, cy, amtP)

                // Bar underneath
                val barTop = cy + 16f
                val barW = hr - hx
                val fillW = barW * ((cat.paidFen + cat.dueFen).toFloat() / maxCat.toFloat()).coerceIn(0.04f, 1f)
                canvas.drawRoundRect(RectF(hx, barTop, hr, barTop + 14f), 7f, 7f, fillPaint(colTrackMuted))
                canvas.drawRoundRect(RectF(hx, barTop, hx + fillW, barTop + 14f), 7f, 7f, fillPaint(catCol))

                val detailStr = buildString {
                    append("已付 ${MoneyFormat.formatYuan(cat.paidFen)}")
                    if (cat.dueFen > 0L) append(" · 待付 ${MoneyFormat.formatYuan(cat.dueFen)}")
                }
                canvas.drawText(detailStr, hr, cy + 48f, subP)
                cy += 86f
            }
            y += cardH + 36f
        }

        // ---- 5. Active Projects Progress ----
        if (activeProjects.isNotEmpty()) {
            val cardH = 116f + activeProjects.size * 114f
            drawWhiteCard(canvas, y, cardH)
            var cy = y + 56f
            canvas.drawText("进行中项目进度（${uiState.activeProjects.size} 项）", hx, cy, textPaint(30f, colTextPrimary, bold = true))
            canvas.drawText("右侧为待付尾款", hr, cy, textPaint(22f, colTextMuted, align = Paint.Align.RIGHT))
            cy += 50f

            val titleP = textPaint(26f, colTextPrimary, bold = true)
            val dueP = textPaint(27f, colDueOrange, bold = true, align = Paint.Align.RIGHT)
            val subP = textPaint(21f, colTextMuted)
            val pctP = textPaint(21f, colPaidGreen, bold = true, align = Paint.Align.RIGHT)

            activeProjects.forEach { ps ->
                val projTitle = ellipsize(ps.project.name, titleP, 620f)
                canvas.drawText(projTitle, hx, cy, titleP)
                val dueLabel = if (ps.remainingDueFen > 0L) "待付 ${MoneyFormat.formatYuan(ps.remainingDueFen)}" else "已付 ${MoneyFormat.formatYuan(ps.totalPaidNetFen)}"
                canvas.drawText(dueLabel, hr, cy, dueP)

                val barTop = cy + 16f
                val barW = hr - hx
                canvas.drawRoundRect(RectF(hx, barTop, hr, barTop + 12f), 6f, 6f, fillPaint(colTrackMuted))
                val fillW = barW * ps.progressFraction.coerceIn(0f, 1f)
                if (fillW > 2f) {
                    canvas.drawRoundRect(RectF(hx, barTop, hx + fillW, barTop + 12f), 6f, 6f, fillPaint(colPaidGreen))
                }

                val meta = buildString {
                    append("已付 ${MoneyFormat.formatYuan(ps.totalPaidNetFen)}")
                    ps.project.contractTotalFen?.let { append(" / 合同 ${MoneyFormat.formatYuan(it)}") }
                    if (ps.addonNetFen > 0L) append(" · 增项+${MoneyFormat.formatYuan(ps.addonNetFen, showSymbol = false)}")
                }
                canvas.drawText(ellipsize(meta, subP, 700f), hx, cy + 54f, subP)
                canvas.drawText(String.format(Locale.US, "%.0f%%", ps.progressFraction * 100f), hr, cy + 54f, pctP)

                cy += 114f
            }
            y += cardH + 36f
        }

        // ---- 6. Upcoming Pending Plans ----
        if (upcomingPlans.isNotEmpty()) {
            val cardH = 116f + upcomingPlans.size * 76f
            drawWhiteCard(canvas, y, cardH)
            var cy = y + 56f
            canvas.drawText("近期待付计划（${uiState.upcomingPlans.size} 笔）", hx, cy, textPaint(30f, colTextPrimary, bold = true))
            cy += 50f

            val titleP = textPaint(25f, colTextPrimary, bold = true)
            val subP = textPaint(21f, colTextMuted)
            val amtP = textPaint(26f, colDueOrange, bold = true, align = Paint.Align.RIGHT)

            upcomingPlans.forEach { up ->
                val line = ellipsize("${up.project.name} · ${up.plan.title}", titleP, 620f)
                canvas.drawText(line, hx, cy, titleP)
                canvas.drawText(MoneyFormat.formatYuan(up.plan.amountFen), hr, cy, amtP)
                val sub = listOfNotNull(
                    up.plan.dueDate?.let { "预计 ${DateFormatters.formatDate(it)}" },
                    up.plan.triggerCondition.takeIf { it.isNotBlank() }
                ).joinToString(" · ").ifBlank { "待付计划节点" }
                canvas.drawText(ellipsize(sub, subP, 720f), hx, cy + 30f, subP)
                cy += 76f
            }
            y += cardH + 36f
        }

        // ---- 7. Planned Wishlist ----
        if (plannedWishlist.isNotEmpty()) {
            val cardH = 116f + plannedWishlist.size * 66f
            drawWhiteCard(canvas, y, cardH)
            var cy = y + 56f
            canvas.drawText("预估待购清单（${uiState.plannedWishlistItems.size} 项）", hx, cy, textPaint(30f, colTextPrimary, bold = true))
            canvas.drawText(
                "合计 ${MoneyFormat.formatYuan(overview.wishlistPlannedFen)}",
                hr,
                cy,
                textPaint(26f, colPlannedSlate, bold = true, align = Paint.Align.RIGHT)
            )
            cy += 48f

            val titleP = textPaint(25f, colTextPrimary, bold = true)
            val amtP = textPaint(25f, colPlannedSlate, bold = true, align = Paint.Align.RIGHT)

            plannedWishlist.forEach { w ->
                val catName = uiState.categoryById(w.categoryId)?.name.orEmpty()
                val text = if (catName.isNotBlank()) "${w.name}（$catName）" else w.name
                canvas.drawText(ellipsize(text, titleP, 660f), hx, cy, titleP)
                canvas.drawText("估 ${MoneyFormat.formatYuan(w.estimatedAmountFen)}", hr, cy, amtP)
                cy += 66f
            }
            y += cardH + 36f
        }

        // ---- Footer ----
        canvas.drawText(
            "由「筑账」本地离线生成 · 仅作家庭装修对账参考",
            WIDTH / 2f,
            bmpHeight - 46f,
            textPaint(21f, colTextMuted, align = Paint.Align.CENTER)
        )

        return bitmap
    }

    /**
     * Writes rendered PNG into cache/exports and returns a FileProvider Uri ready for Intent.ACTION_SEND.
     */
    fun writeShareablePngUri(context: Context, bitmap: Bitmap): Uri {
        val dir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val file = File(dir, "筑账装修进度_${DateFormatters.formatFileTimestamp()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /**
     * Saves PNG directly into the device Gallery (Pictures/ZhuZhang) on Android 10+ via MediaStore (zero permissions!).
     * On Android 8/9 (API < 29), returns false immediately so caller falls back cleanly to SAF document picker.
     */
    fun saveToGallery(context: Context, bitmap: Bitmap): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val fileName = "筑账装修进度_${DateFormatters.formatFileTimestamp()}.png"
        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ZhuZhang")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: return false
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrDefault(false)
    }

    private fun drawWhiteCard(canvas: Canvas, top: Float, height: Float) {
        val rect = RectF(PAD_X, top, WIDTH - PAD_X, top + height)
        canvas.drawRoundRect(rect, 28f, 28f, fillPaint(colSurface))
        canvas.drawRoundRect(rect, 28f, 28f, strokePaint(colBorder, 2f))
    }

    private fun drawHeroMetric(canvas: Canvas, x: Float, y: Float, label: String, amount: String, dotColor: Int) {
        canvas.drawCircle(x + 8f, y - 8f, 8f, fillPaint(dotColor))
        canvas.drawText(label, x + 26f, y, textPaint(22f, colHeroMuted))
        canvas.drawText(amount, x, y + 42f, textPaint(30f, colHeroText, bold = true))
    }

    private fun drawStackedBar(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        paidFraction: Float,
        dueFraction: Float,
        planFraction: Float,
        trackColor: Int
    ) {
        val r = height / 2f
        canvas.drawRoundRect(RectF(left, top, left + width, top + height), r, r, fillPaint(trackColor))
        var curX = left
        val gap = 4f
        val segments = listOf(
            paidFraction.coerceIn(0f, 1f) to colPaidGreen,
            dueFraction.coerceIn(0f, 1f) to colDueOrange,
            planFraction.coerceIn(0f, 1f) to colPlannedSlate
        )
        for ((frac, color) in segments) {
            val segW = (width * frac).coerceAtMost(left + width - curX)
            if (segW > 4f) {
                canvas.drawRoundRect(RectF(curX, top, curX + segW, top + height), r, r, fillPaint(color))
                curX += segW + gap
            }
        }
    }

    private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    private fun strokePaint(color: Int, strokeW: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeW
        this.color = color
    }

    private fun textPaint(
        sizePx: Float,
        color: Int,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT
    ) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textSize = sizePx
        this.color = color
        textAlign = align
        typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
