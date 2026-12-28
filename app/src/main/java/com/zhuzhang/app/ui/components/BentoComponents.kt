package com.zhuzhang.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

/** Bento 卡片：24 圆角、纯色面、轻投影。 */
@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = ZhuZhangTheme.palette.surface,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp),
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val p = ZhuZhangTheme.palette
    val base = modifier
        .fillMaxWidth()
        .shadow(
            elevation = if (p.isDark) 0.dp else 3.dp,
            shape = shape,
            clip = false,
            ambientColor = p.dockShadow,
            spotColor = p.dockShadow
        )
        .clip(shape)
        .background(color)
    Column(
        modifier = (if (onClick != null) base.clickable(onClick = onClick) else base).padding(contentPadding),
        content = content
    )
}

/** 胶囊标签。 */
@Composable
fun BentoBadge(
    text: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    fontSize: androidx.compose.ui.unit.TextUnit = 10.sp
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = fontSize,
            lineHeight = fontSize * 1.5f,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

enum class PillStyle { Primary, Soft, Danger, Neutral }

/** 胶囊按钮：主操作（蓝）、次操作（浅蓝）、危险（浅红）、中性（灰）。 */
@Composable
fun BentoPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PillStyle = PillStyle.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 30.dp,
    fontSize: androidx.compose.ui.unit.TextUnit = 12.sp
) {
    val p = ZhuZhangTheme.palette
    val bg = when (style) {
        PillStyle.Primary -> p.accent
        PillStyle.Soft -> p.accentSoft
        PillStyle.Danger -> p.redSoft
        PillStyle.Neutral -> p.chipBg
    }
    val fg = when (style) {
        PillStyle.Primary -> p.accentOn
        PillStyle.Soft -> p.accent
        PillStyle.Danger -> p.redText
        PillStyle.Neutral -> p.textPrimary
    }
    Row(
        modifier = modifier
            .heightIn(min = height)
            .clip(CircleShape)
            .background(if (enabled) bg else p.chipBg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) fg else p.textMuted,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = text,
            color = if (enabled) fg else p.textMuted,
            fontSize = fontSize,
            lineHeight = fontSize * 1.4f,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** 圆角图标块。 */
@Composable
fun BentoIconTile(
    icon: ImageVector,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

/** 右上角分段切换（黑底选中）。 */
@Composable
fun <T> SegmentedPill(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(p.surface)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSelected) p.textPrimary else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (isSelected) p.canvas else p.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

/** 抽屉内类型切换（灰底轨道、白底选中、蓝字）。 */
@Composable
fun <T> SegmentedMini(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(p.segmentedBg)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSelected) p.segmentedOn else Color.Transparent)
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (isSelected) p.segmentedOnFg else p.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

/** 二级页顶栏：标题胶囊 + 右侧操作。 */
@Composable
fun SubBar(
    title: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    onTitleClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    val p = ZhuZhangTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .height(34.dp)
                .clip(CircleShape)
                .background(p.surface)
                .then(if (onTitleClick != null) Modifier.clickable(onClick = onTitleClick) else Modifier)
                .padding(start = if (leadingIcon != null) 9.dp else 13.dp, end = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = p.textPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = title,
                color = p.textPrimary,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = trailing
        )
    }
}

/** 圆形图标按钮（顶栏用）。 */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    tint: Color = ZhuZhangTheme.palette.textPrimary,
    badge: Boolean = false
) {
    val p = ZhuZhangTheme.palette
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(p.surface)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(size * 0.53f)
            )
        }
        if (badge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(p.red)
                    .border(1.5.dp, p.canvas, CircleShape)
            )
        }
    }
}

/** 全屏页顶栏：返回 + 标题 + 操作。 */
@Composable
fun BentoTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val p = ZhuZhangTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            RoundIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                onClick = onBack,
                modifier = Modifier.padding(end = 10.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                color = p.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = actions
        )
    }
}

/** 底部弹出面板（对话框实现，避免手势冲突）。 */
@Composable
fun BentoSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = ZhuZhangTheme.palette
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.scrim)
                .clickable(onClick = onDismiss)
        ) {
            AnimatedVisibility(
                visible = visible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(animationSpec = tween(240)) { it } + fadeIn(animationSpec = tween(200))
            ) {
                Column(
                    modifier = modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(p.surfaceElevated)
                        .clickable(enabled = false) {}
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                    content = {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(36.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(p.hairline)
                        )
                        Spacer(Modifier.height(10.dp))
                        content()
                    }
                )
            }
        }
    }
}

/** 票据撕线：虚线 + 两侧半圆缺口。父卡片需 clip，缺口颜色传页面底色。 */
@Composable
fun TicketCut(
    notchColor: Color,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val y = size.height / 2f
            drawLine(
                color = p.hairline,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-5).dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(notchColor)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 5.dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(notchColor)
        )
    }
}

/** 资金三环：外圈已实付、中圈待付、内圈待购。 */
@Composable
fun BudgetRings(
    paidFraction: Float,
    dueFraction: Float,
    wishFraction: Float,
    centerText: String,
    centerCaption: String,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val paid by animateFloatAsState(paidFraction.coerceIn(0f, 1f), tween(420), label = "paid")
    val due by animateFloatAsState(dueFraction.coerceIn(0f, 1f), tween(420), label = "due")
    val wish by animateFloatAsState(wishFraction.coerceIn(0f, 1f), tween(420), label = "wish")

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val half = size.minDimension / 2f
            val stroke = half * (10f / 60f)
            val rings = listOf(
                Triple(half * (50f / 60f), p.green, paid),
                Triple(half * (37f / 60f), p.orange, due),
                Triple(half * (24f / 60f), p.indigo, wish)
            )
            rings.forEach { (radius, color, fraction) ->
                val diameter = radius * 2f
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                drawArc(
                    color = color.copy(alpha = 0.16f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                if (fraction > 0.004f) {
                    drawArc(
                        color = color,
                        startAngle = -90f,
                        sweepAngle = 360f * fraction,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerText,
                color = p.textPrimary,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(
                text = centerCaption,
                color = p.textMuted,
                fontSize = 9.sp,
                lineHeight = 12.sp,
                maxLines = 1
            )
        }
    }
}

/** 迷你趋势线（首页深色卡）。 */
@Composable
fun Sparkline(
    values: List<Long>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    highlightIndex: Int? = null,
    highlightColor: Color = Color(0xFF34C759)
) {
    val p = ZhuZhangTheme.palette
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val padH = 5.dp.toPx()
        val padV = 6.dp.toPx()
        val w = size.width - padH * 2f
        val h = size.height - padV * 2f
        val maxV = (values.maxOrNull() ?: 0L).coerceAtLeast(1L).toFloat()
        val minV = (values.minOrNull() ?: 0L).coerceAtLeast(0L).toFloat()
        val range = (maxV - minV).coerceAtLeast(1f)
        val n = values.size
        val pts = values.mapIndexed { i, v ->
            val x = if (n == 1) padH + w / 2f else padH + w * i / (n - 1).toFloat()
            val y = padV + h * (1f - (v.toFloat() - minV) / range)
            Offset(x, y)
        }

        val linePath = Path()
        val fillPath = Path()
        linePath.moveTo(pts[0].x, pts[0].y)
        fillPath.moveTo(pts[0].x, size.height)
        fillPath.lineTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) {
            val prev = pts[i - 1]
            val cur = pts[i]
            val midX = (prev.x + cur.x) / 2f
            linePath.cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
            fillPath.cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
        }
        fillPath.lineTo(pts.last().x, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.45f), lineColor.copy(alpha = 0f)),
                startY = 0f,
                endY = size.height
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        pts.forEachIndexed { i, pt ->
            val isHighlight = i == highlightIndex
            val r = if (isHighlight) 4.dp.toPx() else 3.5.dp.toPx()
            drawCircle(color = p.heroStart, radius = r + 2.dp.toPx(), center = pt)
            drawCircle(color = if (isHighlight) highlightColor else lineColor, radius = r, center = pt)
        }
    }
}

/** 资金水柱：玻璃柱 + 液面 + 刻度。 */
@Composable
fun WaterTank(
    fraction: Float,
    liquidTop: Color,
    liquidBottom: Color,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(320), label = "tank")
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .height(156.dp)
            .then(
                if (selected) Modifier.border(3.dp, p.accent, shape)
                else Modifier.border(1.dp, p.surface, shape)
            )
            .shadow(if (p.isDark) 0.dp else 4.dp, shape, clip = false, ambientColor = p.dockShadow, spotColor = p.dockShadow)
            .clip(shape)
            .background(if (p.isDark) p.surfaceElevated else p.surface.copy(alpha = 0.72f))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stepPx = 13.dp.toPx()
            var y = 14.dp.toPx()
            val x0 = 10.dp.toPx()
            while (y < size.height - 10.dp.toPx()) {
                drawLine(
                    color = p.textMuted.copy(alpha = 0.22f),
                    start = Offset(x0, y),
                    end = Offset(x0 + 7.dp.toPx(), y),
                    strokeWidth = 1.dp.toPx()
                )
                y += stepPx
            }
        }
        if (animated > 0.004f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(animated.coerceAtLeast(0.03f))
                    .background(Brush.verticalGradient(listOf(liquidTop, liquidBottom)))
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-7).dp)
                        .fillMaxWidth(1.2f)
                        .height(14.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.42f))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = 30.dp, y = (-18).dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.4f))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = 44.dp, y = (-38).dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.4f))
                )
            }
        }
    }
}

/** 迷你环形占比（付款人）。 */
@Composable
fun MiniDonut(
    shares: List<Pair<Float, Color>>,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.16f
        val diameter = size.minDimension - stroke
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = Size(diameter, diameter),
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        var start = -90f
        shares.forEach { (share, color) ->
            val sweep = 360f * share.coerceIn(0f, 1f)
            if (sweep > 0.5f) {
                drawArc(
                    color = color,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
            }
            start += sweep
        }
    }
}

/** 横向分段占比条（付款渠道）。 */
@Composable
fun StackedShareBar(
    shares: List<Pair<Float, Color>>,
    modifier: Modifier = Modifier,
    height: Dp = 9.dp
) {
    val p = ZhuZhangTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(p.trackMuted),
        horizontalArrangement = Arrangement.spacedBy(1.5.dp)
    ) {
        shares.filter { it.first > 0.004f }.forEach { (share, color) ->
            Box(
                modifier = Modifier
                    .weight(share)
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}

/** 区块标题：左标题 + 右操作。 */
@Composable
fun BentoSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val p = ZhuZhangTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = p.textPrimary,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold
        )
        if (actionText != null && onActionClick != null) {
            Text(
                text = actionText,
                color = p.accent,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

/** 细描边胶囊（用于次要信息）。 */
@Composable
fun OutlinedPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    leadingDot: Color? = null
) {
    val p = ZhuZhangTheme.palette
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) p.accent else p.surface)
            .border(BorderStroke(1.dp, if (selected) p.accent else p.border), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (leadingDot != null) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(leadingDot)
            )
        }
        Text(
            text = text,
            color = if (selected) p.accentOn else p.textSecondary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
