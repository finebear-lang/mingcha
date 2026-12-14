package com.mingcha.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    snap: Snapshot?,
    loading: Boolean,
    onRefresh: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenPerms: () -> Unit,
    onOpenApp: (String) -> Unit,
    onGrantUsage: () -> Unit,
) {
    if (snap == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MC.Primary, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
        return
    }

    val today = SimpleDateFormat("M 月 d 日 EEEE", Locale.CHINA).format(Date())
    var showExplain by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "明察 · MINGCHA",
                        fontSize = 10.5.sp,
                        letterSpacing = 2.sp,
                        color = MC.Primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("谁在背后看着你", style = MaterialTheme.typography.headlineSmall, color = MC.Text)
                    Spacer(Modifier.height(4.dp))
                    Text("$today · 全部统计只在本机完成", style = MaterialTheme.typography.bodySmall, color = MC.Dim)
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "重新检查", tint = MC.Dim)
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(MC.Surface, MC.Glow),
                        )
                    )
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScoreRing(score = snap.score, size = 118.dp, stroke = 11.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "隐私体检",
                            style = MaterialTheme.typography.labelSmall,
                            color = MC.Primary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            verdict(snap.score),
                            style = MaterialTheme.typography.titleMedium,
                            color = MC.Text,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "共 ${snap.apps.size} 个应用，${snap.highRisk} 个风险偏高",
                            style = MaterialTheme.typography.bodySmall,
                            color = MC.Dim,
                        )
                        ExplainButton(expanded = showExplain, onClick = { showExplain = !showExplain })
                        if (showExplain) {
                            Text(
                                "每个应用先按权限算 0–97 的风险分：同一类权限只取最重的一条，其余按 30% 计入，" +
                                    "再经饱和曲线压缩，系统应用整体 ×0.85。" +
                                    "全机体检分 = 100 − 平均风险 × 1.1，最低 15。" +
                                    "点开任意应用，能看到它自己的分数拆解。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MC.Dim,
                            )
                        }
                    }
                }
            }
        }

        if (!snap.hasUsageAccess) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MC.Amber.copy(alpha = 0.10f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("还缺一个只读授权", style = MaterialTheme.typography.labelLarge, color = MC.Amber)
                        Spacer(Modifier.height(2.dp))
                        Text("开启「使用情况访问」后，才能看到今天谁在被用、谁在耗流量", style = MaterialTheme.typography.bodySmall, color = MC.Dim)
                    }
                    TextButton(onClick = onGrantUsage) { Text("去开启", color = MC.Amber) }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("已装应用", "${snap.apps.size}", "含 ${snap.apps.count { it.system }} 个系统应用", Modifier.weight(1f))
                    StatTile("高风险", "${snap.highRisk}", "点了会展开细节", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        "今日屏幕时间",
                        if (snap.hasUsageAccess) formatDuration(snap.totalUsage) else "需要授权",
                        "全机前台时长",
                        Modifier.weight(1f),
                    )
                    StatTile(
                        "今日流量",
                        if (snap.hasUsageAccess) formatBytes(snap.totalNet) else "需要授权",
                        "Wi-Fi + 移动网络",
                        Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            HistoryTrendCard(history = snap.history, hasAccess = snap.hasUsageAccess, onGrant = onGrantUsage)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeader("最该看一眼", Modifier.weight(1f), trailing = "全部 ${snap.apps.size} 个")
                IconButton(onClick = onOpenApps, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = MC.Dim)
                }
            }
        }

        items(count = snap.apps.take(5).size) { index ->
            val app = snap.apps[index]
            AppRow(app = app, onClick = { onOpenApp(app.pkg) })
        }

        item {
            SectionHeader("被要得最多的权限", Modifier.padding(top = 6.dp), trailing = "全部")
        }

        items(count = snap.perms.take(3).size) { index ->
            val p = snap.perms[index]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MC.Surface)
                    .clickable { onOpenPerms() }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(p.label, style = MaterialTheme.typography.bodyLarge, color = MC.Text)
                    Spacer(Modifier.height(2.dp))
                    Text("${p.apps.size} 个应用申请", style = MaterialTheme.typography.bodySmall, color = MC.Dim)
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MC.Primary.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text("权重 ${p.weight}", fontSize = 11.sp, color = MC.Primary)
                }
            }
        }

        item {
            Column(Modifier.padding(top = 10.dp)) {
                Text(
                    "明察没有联网权限。这不是一句承诺，是系统层面的限制——它想传也传不出去。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Dim.copy(alpha = 0.8f),
                )
            }
        }
    }
}

private fun verdict(score: Int): String = when {
    score >= 85 -> "很干净，继续保持"
    score >= 70 -> "还行，有几处漏风"
    score >= 50 -> "值得花两分钟看一眼"
    else -> "问题不少，建议逐条处理"
}

@Composable
fun AppRow(app: AppEntry, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MC.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app.pkg, app.name, size = 42.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    app.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MC.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (app.system) {
                    Spacer(Modifier.width(6.dp))
                    Text("系统", fontSize = 10.sp, color = MC.Dim)
                }
                app.carrierBadge?.let { badge ->
                    Spacer(Modifier.width(6.dp))
                    Text(badge, fontSize = 10.sp, color = MC.Amber)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                buildString {
                    append("${app.perms.size} 项敏感权限")
                    if (app.specials.isNotEmpty()) append(" · ${app.specials.joinToString("、") { it.label }}")
                    if (app.usedToday > 0) append(" · 今日 ${formatDuration(app.usedToday)}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MC.Dim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        RiskPill(app.level)
    }
}

@Composable
private fun HistoryTrendCard(history: List<DayPoint>, hasAccess: Boolean, onGrant: () -> Unit) {
    if (!hasAccess) {
        CardBox {
            Column {
                Text("近 7 天", style = MaterialTheme.typography.titleMedium, color = MC.Text)
                Spacer(Modifier.height(6.dp))
                Text(
                    "趋势需要「使用情况访问」授权后才能生成。应用清单和风险评分不受影响。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Dim,
                )
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onGrant) {
                    Text("去开启", color = MC.Primary)
                }
            }
        }
        return
    }

    val last7 = history.takeLast(7)
    val prev7 = history.dropLast(7).takeLast(7)
    val hasData = last7.any { it.usage > 0 } || prev7.any { it.usage > 0 }

    CardBox {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("近 7 天", style = MaterialTheme.typography.titleMedium, color = MC.Text)
                Spacer(Modifier.weight(1f))
                if (!hasAccess) {
                    Text("需要授权", style = MaterialTheme.typography.bodySmall, color = MC.Amber)
                } else if (!hasData) {
                    Text("暂无历史", style = MaterialTheme.typography.bodySmall, color = MC.Dim)
                }
            }

            Spacer(Modifier.height(12.dp))
            TrendRow(
                label = "屏幕时间",
                value = formatDuration(last7.sumOf { it.usage }),
                delta = deltaOf(last7.sumOf { it.usage }, prev7.sumOf { it.usage }),
                values = last7.map { it.usage },
                color = MC.Primary,
            )
            Spacer(Modifier.height(14.dp))
            TrendRow(
                label = "流量",
                value = formatBytes(last7.sumOf { it.net }),
                delta = deltaOf(last7.sumOf { it.net }, prev7.sumOf { it.net }),
                values = last7.map { it.net },
                color = MC.Mint,
            )
        }
    }
}

@Composable
private fun TrendRow(
    label: String,
    value: String,
    delta: String?,
    values: List<Long>,
    color: Color,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MC.Dim)
            Spacer(Modifier.width(8.dp))
            Text(value, style = MaterialTheme.typography.labelLarge, color = MC.Text)
            Spacer(Modifier.weight(1f))
            if (delta != null) {
                val up = !delta.startsWith("\u2212")
                Text(
                    delta,
                    fontSize = 11.sp,
                    color = if (up) MC.Amber else MC.Mint,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        BarChart(values = values, barColor = color, height = 52.dp)
    }
}

/** 和前 7 天比；没有基数时不显示，免得出现 ∞ 或 -100%。 */
private fun deltaOf(cur: Long, prev: Long): String? {
    if (prev <= 0) return null
    val pct = (cur - prev) * 100.0 / prev
    val sign = if (pct >= 0) "+" else "\u2212"
    return sign + String.format(Locale.US, "%.0f", kotlin.math.abs(pct)) + "%"
}
