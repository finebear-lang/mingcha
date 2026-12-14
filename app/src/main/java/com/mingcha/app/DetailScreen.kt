package com.mingcha.app

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun DetailScreen(
    app: AppEntry,
    history: List<DayPoint>,
    hasUsage: Boolean,
    onGrantUsage: () -> Unit,
    onBack: () -> Unit,
    /** 截图回归时直接展开算分过程；正常运行从收起开始。 */
    initialShowMath: Boolean = false,
) {
    val ctx = LocalContext.current
    var showMath by remember { mutableStateOf(initialShowMath) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "返回", tint = MC.Text)
            }
            Text("应用详情", style = MaterialTheme.typography.titleMedium, color = MC.Text)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app.pkg, app.name, size = 64.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            app.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MC.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            app.pkg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MC.Dim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (app.system) Tag("系统应用")
                            Tag("v${app.versionName}")
                            Tag("SDK ${app.targetSdk}")
                        }
                    }
                }
            }

            item {
                CardBox {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("风险评分", style = MaterialTheme.typography.labelLarge, color = MC.Dim)
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${app.risk} / 100",
                                style = MaterialTheme.typography.titleMedium,
                                color = MC.Text,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MC.Line),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth((app.risk / 100f).coerceIn(0.02f, 1f))
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        when {
                                            app.risk >= 60 -> MC.Rose
                                            app.risk >= 30 -> MC.Amber
                                            else -> MC.Mint
                                        }
                                    ),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RiskPill(app.level)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                riskNote(app.risk),
                                style = MaterialTheme.typography.bodySmall,
                                color = MC.Dim,
                            )
                        }
                        ExplainButton(expanded = showMath, onClick = { showMath = !showMath })
                        if (showMath) {
                            RiskBreakdown(app)
                        }
                    }
                }
            }

            if (app.carrierHits.isNotEmpty() || app.carrierScanPending) {
                item { CarrierCard(app) }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        "今日屏幕时间",
                        when {
                            !hasUsage -> "需要授权"
                            app.usedToday > 0 -> formatDuration(app.usedToday)
                            else -> "未使用"
                        },
                        "本机统计",
                        Modifier.weight(1f),
                    )
                    StatTile(
                        "今日流量",
                        if (hasUsage) formatBytes(app.netToday) else "需要授权",
                        "Wi-Fi + 移动",
                        Modifier.weight(1f),
                    )
                }
            }

            item {
                AppHistoryCard(history, hasUsage, onGrantUsage)
            }

            if (app.specials.isNotEmpty()) {
                item {
                    CardBox {
                        Column {
                            SectionHeader("特殊能力", trailing = "不在权限弹窗里")
                            Spacer(Modifier.height(10.dp))
                            app.specials.forEach { s ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        Modifier
                                            .size(6.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(MC.Rose),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(s.label, style = MaterialTheme.typography.bodyLarge, color = MC.Text)
                                    Spacer(Modifier.weight(1f))
                                    Text("权重 ${s.weight}", style = MaterialTheme.typography.bodySmall, color = MC.Dim)
                                }
                            }
                        }
                    }
                }
            }

            item {
                CardBox {
                    Column {
                        SectionHeader("申请的权限", trailing = "${app.perms.size} 项")
                        Spacer(Modifier.height(8.dp))
                        if (app.perms.isEmpty()) {
                            Text("没有申请敏感权限", style = MaterialTheme.typography.bodySmall, color = MC.Dim)
                        }
                        app.perms.forEach { p ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            when {
                                                p.weight >= 15 -> MC.Rose
                                                p.weight >= 8 -> MC.Amber
                                                else -> MC.Mint
                                            }
                                        ),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(p.label, style = MaterialTheme.typography.bodyLarge, color = MC.Text)
                                Spacer(Modifier.weight(1f))
                                if (p.dangerous) Text("危险", fontSize = 11.sp, color = MC.Rose.copy(alpha = 0.8f))
                            }
                        }
                    }
                }
            }

            item {
                CardBox {
                    Column {
                        SectionHeader("安装信息")
                        Spacer(Modifier.height(8.dp))
                        InfoRow("安装来源", app.installer ?: "未知（侧载或系统预装）")
                        InfoRow("首次安装", formatDate(app.firstInstall))
                        InfoRow("最近更新", formatDate(app.lastUpdate))
                        InfoRow("安装包", formatBytes(app.apkBytes))
                        InfoRow("UID", "${app.uid}")
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        try {
                            ctx.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", app.pkg, null),
                                )
                            )
                        } catch (e: Exception) {
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MC.Primary,
                        contentColor = MC.OnPrimary,
                    ),
                ) {
                    Text("打开系统应用信息（可撤销权限）", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun riskNote(risk: Int): String = when {
    risk >= 60 -> "权限组合偏重，建议逐个关掉不用的"
    risk >= 30 -> "有敏感权限，但还算克制"
    else -> "要的东西不多"
}

@Composable
private fun Tag(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(MC.Surface2)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(text, fontSize = 10.5.sp, color = MC.Dim)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MC.Dim, modifier = Modifier.width(84.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MC.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AppHistoryCard(history: List<DayPoint>, hasUsage: Boolean, onGrant: () -> Unit) {
    if (!hasUsage) {
        CardBox {
            Column {
                Text("近 14 天", style = MaterialTheme.typography.titleMedium, color = MC.Text)
                Spacer(Modifier.height(6.dp))
                Text(
                    "趋势需要「使用情况访问」授权后才能生成。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Dim,
                )
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onGrant) { Text("去开启", color = MC.Primary) }
            }
        }
        return
    }

    var metric by remember { mutableStateOf(0) }
    val values = history.map { if (metric == 0) it.usage else it.net }
    val cur = history.takeLast(7)
    val prev = history.dropLast(7).takeLast(7)
    val curSum = if (metric == 0) cur.sumOf { it.usage } else cur.sumOf { it.net }
    val prevSum = if (metric == 0) prev.sumOf { it.usage } else prev.sumOf { it.net }
    val hasData = history.any { it.usage > 0 || it.net > 0 }

    CardBox {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("近 14 天", style = MaterialTheme.typography.titleMedium, color = MC.Text)
                Spacer(Modifier.weight(1f))
                MetricChip("时长", metric == 0) { metric = 0 }
                Spacer(Modifier.width(6.dp))
                MetricChip("流量", metric == 1) { metric = 1 }
            }
            Spacer(Modifier.height(12.dp))
            BarChart(
                values = values,
                barColor = if (metric == 0) MC.Primary else MC.Mint,
                height = 66.dp,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (metric == 0) "本周 ${formatDuration(curSum)}" else "本周 ${formatBytes(curSum)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Dim,
                )
                Spacer(Modifier.weight(1f))
                val d = deltaText(curSum, prevSum)
                Text(
                    when {
                        !hasData -> "暂无历史"
                        d == null -> ""
                        else -> "较前 7 天 $d"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Dim,
                )
            }
        }
    }
}

@Composable
private fun MetricChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) MC.Primary.copy(alpha = 0.18f) else MC.Surface2)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(text, fontSize = 11.5.sp, color = if (selected) MC.Primary else MC.Dim)
        }
    }
}

private fun deltaText(cur: Long, prev: Long): String? {
    if (prev <= 0) return null
    val pct = (cur - prev) * 100.0 / prev
    val sign = if (pct >= 0) "+" else "\u2212"
    return sign + String.format(Locale.US, "%.0f", kotlin.math.abs(pct)) + "%"
}

/**
 * 「这笔分怎么来的」：把 RiskModel 的拆分原样摊开，不另写一套说明。
 * 数字对不上的解释比不解释更糟，所以这里只搬运、不重算。
 */
@Composable
private fun RiskBreakdown(app: AppEntry) {
    val parts = app.riskParts
    if (parts.isEmpty()) {
        Text(
            "没有申请敏感权限，也没有特殊能力，所以是 0 分。",
            style = MaterialTheme.typography.bodySmall,
            color = MC.Dim,
        )
        return
    }
    Column {
        parts.forEach { part ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(part.label, style = MaterialTheme.typography.bodySmall, color = MC.Text)
                Spacer(Modifier.weight(1f))
                Text(
                    part.detail,
                    fontSize = 10.5.sp,
                    color = MC.Dim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    formatPoints(part.points),
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Dim,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(34.dp),
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        SumRow("原始分", formatPoints(app.riskRawSum))
        if (app.system) {
            SumRow("系统应用 ×0.85", formatPoints(app.riskRaw))
        }
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("饱和曲线", style = MaterialTheme.typography.bodySmall, color = MC.Text)
            Spacer(Modifier.weight(1f))
            Text(
                "100×(1−e^(−${formatPoints(app.riskRaw)}/80)) = ${app.risk}",
                style = MaterialTheme.typography.bodySmall,
                color = MC.Primary,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "同一类权限只取最重的一条，其余按 30% 计入；系统预装应用整体 ×0.85；结果封顶 97。",
            fontSize = 10.5.sp,
            color = MC.Dim.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun SumRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MC.Dim)
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, color = MC.Text)
    }
}

/** 已知上报组件的事实卡：只列公开事实与出处，不替用户下结论。 */
@Composable
private fun CarrierCard(app: AppEntry) {
    CardBox {
        Column {
            SectionHeader("上报组件", trailing = if (app.carrierScanPending) "APK 扫描中" else "已公开事实")
            Spacer(Modifier.height(8.dp))
            Text(
                "命中只说明本机存在该组件，或安装包里出现相关字符串，不等于已确认上传。",
                style = MaterialTheme.typography.bodySmall,
                color = MC.Dim,
            )
            if (app.carrierHits.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "APK 内容还在扫描，扫到后会显示在这里。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Amber,
                )
            }
            app.carrierHits.forEach { hit ->
                CarrierHitBlock(hit, app.pkg)
            }
        }
    }
}

@Composable
private fun CarrierHitBlock(hit: CarrierHit, appPkg: String) {
    val c = hit.component
    Column(Modifier.padding(top = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${c.vendor} · ${c.name}",
                style = MaterialTheme.typography.titleSmall,
                color = MC.Text,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Tag(if (hit.byPackage) "包名命中" else "APK 命中")
        }
        if (c.summary.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(c.summary, style = MaterialTheme.typography.bodySmall, color = MC.Dim)
        }

        val basis = if (hit.byPackage) {
            buildString {
                append("本机包名：$appPkg")
                if (hit.markers.isNotEmpty()) append("；APK 内另有：${hit.markers.joinToString("、")}")
            }
        } else {
            "APK 内：${hit.markers.joinToString("、")}"
        }
        FactBlock("命中依据", basis)
        if (c.domains.isNotEmpty() || c.ips.isNotEmpty()) {
            val addresses = buildList {
                if (c.domains.isNotEmpty()) add(c.domains.joinToString("、"))
                if (c.ips.isNotEmpty()) add("IP：" + c.ips.joinToString("、"))
            }.joinToString("\n")
            FactBlock("上报地址", addresses)
        }
        FactBlock("采集内容", c.collects.joinToString("；"))
        FactBlock("上报条件", c.conditions)
        FactBlock("频率", c.frequency)
        FactBlock("传输", c.transport)
        FactBlock("远程控制", c.remoteControl)
        FactBlock("备注", c.notes.joinToString("\n"))
        FactBlock(
            "出处",
            c.sources.joinToString("\n") { s ->
                buildString {
                    append(s.title)
                    if (s.date.isNotEmpty()) append("（${s.date}）")
                    if (s.url.isNotEmpty()) append("\n").append(s.url)
                }
            },
        )
    }
}

@Composable
private fun FactBlock(label: String, value: String) {
    if (value.isBlank()) return
    Column(Modifier.padding(top = 8.dp)) {
        Text(label, fontSize = 10.5.sp, color = MC.Dim)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = MC.Text)
    }
}
