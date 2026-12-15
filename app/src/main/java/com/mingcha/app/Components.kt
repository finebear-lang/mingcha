package com.mingcha.app

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ScoreRing(score: Int, modifier: Modifier = Modifier, size: Dp = 132.dp, stroke: Dp = 12.dp) {
    val progress by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100)) / 100f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "score",
    )
    // Canvas 的绘制 lambda 不是 @Composable，颜色要在这之前读好。
    val trackColor = MC.Line
    val sweep = Brush.sweepGradient(listOf(MC.Primary, MC.Mint))
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val inset = s / 2f
            val arcSize = Size(this.size.width - s, this.size.height - s)
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = s, cap = StrokeCap.Round),
            )
            drawArc(
                brush = sweep,
                startAngle = 135f,
                sweepAngle = 270f * progress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = s, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score",
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = MC.Text,
            )
            Text("隐私分", fontSize = 11.sp, color = MC.Dim)
        }
    }
}

@Composable
fun RiskPill(level: RiskLevel, modifier: Modifier = Modifier) {
    val (bg, fg) = when (level) {
        RiskLevel.HIGH -> MC.Rose.copy(alpha = 0.16f) to MC.Rose
        RiskLevel.MID -> MC.Amber.copy(alpha = 0.16f) to MC.Amber
        RiskLevel.LOW -> MC.Mint.copy(alpha = 0.14f) to MC.Mint
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = "风险·${level.label}",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
        )
    }
}

private val iconCache = object : LruCache<String, ImageBitmap>(160) {}

@Composable
fun AppIcon(pkg: String, label: String? = null, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(initialValue = iconCache.get(pkg), pkg) {
        val cached = iconCache.get(pkg)
        if (cached != null) {
            value = cached
            return@produceState
        }
        val loaded = withContext(Dispatchers.IO) {
            try {
                val d: Drawable = ctx.packageManager.getApplicationIcon(pkg)
                val px = 144
                val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
                val c = android.graphics.Canvas(b)
                d.setBounds(0, 0, px, px)
                d.draw(c)
                b.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
        if (loaded != null) iconCache.put(pkg, loaded)
        value = loaded
    }
    val tints = MC.IconTints
    val shape = RoundedCornerShape(size * 0.26f)
    if (bmp != null) {
        Image(
            bitmap = bmp!!,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size).clip(shape),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(tints[((pkg.hashCode() % tints.size) + tints.size) % tints.size]),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = (label ?: pkg).take(1),
                color = MC.IconLetter,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp,
            )
        }
    }
}

@Composable
fun TagBox(text: String, color: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(text, fontSize = 10.5.sp, color = color)
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MC.Text,
        )
        if (trailing != null) {
            Text(text = trailing, style = MaterialTheme.typography.labelLarge, color = MC.Dim)
        }
    }
}

@Composable
fun CardBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MC.Surface)
            .padding(16.dp),
    ) {
        content()
    }
}

@Composable
fun StatTile(label: String, value: String, hint: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MC.Surface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(label, fontSize = 11.5.sp, color = MC.Dim)
        Spacer(Modifier.height(6.dp))
        Text(
            value,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = MC.Text,
            maxLines = 2,
            lineHeight = 22.sp,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(hint, fontSize = 11.sp, color = MC.Dim.copy(alpha = 0.75f))
    }
}

/** 极简柱状图：不引图表库，够看趋势就行。 */
@Composable
fun BarChart(
    values: List<Long>,
    modifier: Modifier = Modifier,
    barColor: Color = MC.Primary,
    height: Dp = 58.dp,
) {
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Canvas(modifier.fillMaxWidth().height(height)) {
        if (values.isEmpty()) return@Canvas
        val gap = 4.dp.toPx()
        val n = values.size
        val rawW = ((size.width - gap * (n - 1)) / n)
        val barW = minOf(rawW, 24.dp.toPx())
        val totalW = barW * n + gap * (n - 1)
        val startX = (size.width - totalW) / 2f
        val radius = CornerRadius(barW / 2f, barW / 2f)
        values.forEachIndexed { i, v ->
            val h = (v.toFloat() / max) * size.height
            val hh = if (v > 0) h.coerceAtLeast(barW * 0.55f) else 0f
            val x = startX + i * (barW + gap)
            val color = if (i == values.lastIndex) barColor else barColor.copy(alpha = 0.32f)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, size.height - hh),
                size = Size(barW, hh),
                cornerRadius = radius,
            )
        }
    }
}

/** 可展开的「这笔分怎么算的」开关。 */
@Composable
fun ExplainButton(expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
    ) {
        Text(
            if (expanded) "收起算分过程" else "这笔分怎么算的",
            fontSize = 11.5.sp,
            color = if (expanded) MC.Primary else MC.Dim,
        )
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = if (expanded) MC.Primary else MC.Dim,
            modifier = Modifier.size(16.dp).rotate(if (expanded) 180f else 0f),
        )
    }
}
