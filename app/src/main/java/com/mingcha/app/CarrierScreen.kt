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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 某个已知组件的本机命中情况。 */
private data class HitApp(val app: AppEntry, val markers: List<String>)

private data class CarrierStatus(
    val component: CarrierComponent,
    val packageApps: List<AppEntry>,
    val markerApps: List<HitApp>,
)

private fun buildStatuses(snap: Snapshot): List<CarrierStatus> =
    snap.carrierComponents.map { c ->
        val packageApps = ArrayList<AppEntry>()
        val markerApps = ArrayList<HitApp>()
        for (app in snap.apps) {
            val hit = app.carrierHits.firstOrNull { it.component.id == c.id } ?: continue
            if (hit.byPackage) packageApps.add(app) else markerApps.add(HitApp(app, hit.markers))
        }
        CarrierStatus(c, packageApps, markerApps)
    }.sortedWith(
        compareBy { s ->
            when {
                s.packageApps.isNotEmpty() -> 0
                s.markerApps.isNotEmpty() -> 1
                else -> 2
            }
        }
    )

/** 专门看运营商 / 系统上报组件的本机情况与处置办法。 */
@Composable
fun CarrierScreen(snap: Snapshot?, onOpenApp: (String) -> Unit) {
    if (snap == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MC.Primary, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
        return
    }

    val statuses = remember(snap) { buildStatuses(snap) }
    val found = statuses.filter { it.packageApps.isNotEmpty() || it.markerApps.isNotEmpty() }
    val missing = statuses.filter { it.packageApps.isEmpty() && it.markerApps.isEmpty() }
    val scanning = snap.carrierPending > 0
    val packageHits = found.count { it.packageApps.isNotEmpty() }
    val markerOnly = found.count { it.packageApps.isEmpty() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.padding(top = 4.dp)) {
                Text("上报组件", style = MaterialTheme.typography.headlineSmall, color = MC.Text)
                Spacer(Modifier.height(4.dp))
                Text(
                    "运营商和系统组件在本机的情况；要卸载去「清理」页",
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Dim,
                )
            }
        }

        item {
            CardBox {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("本机情况", style = MaterialTheme.typography.labelLarge, color = MC.Dim)
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (found.isEmpty()) "未命中" else "${found.size} 个组件",
                            style = MaterialTheme.typography.titleMedium,
                            color = MC.Text,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (found.isEmpty()) {
                            "本机没有命中内置名单里的上报组件。"
                        } else {
                            "命中 ${found.size} 个组件：包名命中 ${packageHits} 个，另有 ${markerOnly} 个只在 APK 内容里找到相关地址。"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MC.Text,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (scanning) {
                            "APK 内容扫描中，还剩 ${snap.carrierPending} 个应用；结果会继续更新。"
                        } else {
                            "APK 内容已扫描完成。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MC.Dim,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "命中只说明本机存在该组件，或安装包里出现相关字符串，不等于已确认上传。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MC.Dim,
                    )
                }
            }
        }

        if (found.isNotEmpty()) {
            item { SectionHeader("本机发现", trailing = "${found.size} 个组件") }
            items(found, key = { it.component.id }) { status ->
                FoundComponentCard(status, onOpenApp)
            }
        } else {
            item {
                CardBox {
                    Column {
                        Text("还没有命中", style = MaterialTheme.typography.titleMedium, color = MC.Text)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (scanning) {
                                "APK 内容还在扫描；点开应用详情也能看每个应用的事实。"
                            } else {
                                "内置名单里的组件没有在本机命中。未命中不等于不存在：原生库和加密字符串扫不到。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MC.Dim,
                        )
                    }
                }
            }
        }

        if (missing.isNotEmpty()) {
            item { SectionHeader("没有命中的组件", trailing = "${missing.size} 个") }
            items(missing, key = { "missing-${it.component.id}" }) { status ->
                MissingComponentCard(status, scanning)
            }
        }

        item { GeneralGuidanceCard() }
    }
}

@Composable
private fun FoundComponentCard(status: CarrierStatus, onOpenApp: (String) -> Unit) {
    val c = status.component
    CardBox {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${c.vendor} · ${c.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MC.Text,
                    modifier = Modifier.weight(1f),
                )
                if (status.packageApps.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    TagBox("包名命中", MC.Rose)
                }
                if (status.markerApps.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    TagBox("APK 命中", MC.Amber)
                }
            }
            if (c.summary.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(c.summary, style = MaterialTheme.typography.bodySmall, color = MC.Dim)
            }

            if (status.packageApps.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("包名命中", fontSize = 10.5.sp, color = MC.Dim)
                status.packageApps.forEach { app ->
                    AppHitRow(app, emptyList(), onOpenApp)
                }
            }

            if (status.markerApps.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("APK 内容命中", fontSize = 10.5.sp, color = MC.Dim)
                status.markerApps.forEach { hit ->
                    AppHitRow(hit.app, hit.markers, onOpenApp)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "只扫到字符串，不代表已经上报；先看应用详情，别只凭这个卸载某个 App。",
                    fontSize = 10.5.sp,
                    color = MC.Dim,
                )
            }

            Spacer(Modifier.height(12.dp))
            RemovalSection(c, status.packageApps.map { it.pkg })

            Spacer(Modifier.height(12.dp))
            BlockSection(c)

            if (c.sources.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "出处：" + c.sources.joinToString("；") { "${it.title}（${it.date}）" },
                    fontSize = 10.5.sp,
                    color = MC.Dim.copy(alpha = 0.82f),
                )
            }
        }
    }
}

@Composable
private fun AppHitRow(app: AppEntry, markers: List<String>, onOpenApp: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onOpenApp(app.pkg) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app.pkg, app.name, size = 38.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                app.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MC.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                app.pkg,
                fontSize = 10.5.sp,
                color = MC.Dim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (markers.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    "命中：" + markers.joinToString("、"),
                    fontSize = 10.sp,
                    color = MC.Dim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "风险 ${app.risk}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = when (app.level) {
                    RiskLevel.HIGH -> MC.Rose
                    RiskLevel.MID -> MC.Amber
                    RiskLevel.LOW -> MC.Mint
                },
            )
            Text("v${app.versionName}", fontSize = 10.sp, color = MC.Dim)
        }
    }
}

@Composable
private fun RemovalSection(c: CarrierComponent, foundPackages: List<String>) {
    val hasPackageHit = foundPackages.isNotEmpty()
    val applicable = c.removals.filter { r -> foundPackages.any { pkg -> r.command.contains(pkg) } }
    Text("怎么卸载 / 停用", style = MaterialTheme.typography.titleSmall, color = MC.Text)
    Spacer(Modifier.height(4.dp))
    when {
        applicable.isNotEmpty() -> {
            Text(
                "命令只供复制，适合电脑 ADB；要直接在手机上处理，去「清理」页用 Shizuku（需先授权）。",
                style = MaterialTheme.typography.bodySmall,
                color = MC.Dim,
            )
            applicable.forEach { r ->
                Spacer(Modifier.height(8.dp))
                Text(r.label, fontSize = 12.sp, color = MC.Text, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(3.dp))
                CommandBox(r.command)
                if (r.restore.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text("恢复：", fontSize = 10.5.sp, color = MC.Dim)
                    CommandBox(r.restore)
                }
            }
        }
        hasPackageHit -> {
            Text(
                "公开资料没有给出这个包的卸载命令；「清理」页可按内置清单用 Shizuku 处理通用情况（受保护组件需 Root 或 Dhizuku）。",
                style = MaterialTheme.typography.bodySmall,
                color = MC.Dim,
            )
        }
        c.removals.isNotEmpty() -> {
            Text(
                "这次只在 APK 里扫到相关地址，没有包名命中；不能确认组件装在哪里，先别按命令处理某个应用。",
                style = MaterialTheme.typography.bodySmall,
                color = MC.Amber,
            )
        }
        else -> {
            Text(
                if (c.packages.isEmpty()) {
                    "公开资料没有给出可用的包名，下面只列该组件的注意事项。"
                } else {
                    "公开资料没有给出这个组件的卸载命令。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MC.Dim,
            )
        }
    }
    // 只在 APK 里扫到地址、又没命中包名时，命令和恢复命令都不适用，别把这些注意事项当成操作步骤。
    val showNotes = hasPackageHit || c.packages.isEmpty()
    if (showNotes) {
        c.removalNotes.forEach { note ->
            Spacer(Modifier.height(6.dp))
            Text("· $note", style = MaterialTheme.typography.bodySmall, color = MC.Dim)
        }
    }
}

@Composable
private fun BlockSection(c: CarrierComponent) {
    Text("怎么屏蔽", style = MaterialTheme.typography.titleSmall, color = MC.Text)
    Spacer(Modifier.height(4.dp))
    Text(
        "在路由器、自建 DNS 或支持自定义屏蔽的私人 DNS 里，把这些地址加入屏蔽名单：",
        style = MaterialTheme.typography.bodySmall,
        color = MC.Dim,
    )
    Spacer(Modifier.height(4.dp))
    val addresses = buildList {
        if (c.domains.isNotEmpty()) add(c.domains.joinToString("、"))
        if (c.ips.isNotEmpty()) add("IP：" + c.ips.joinToString("、"))
    }.joinToString("\n")
    if (addresses.isNotBlank()) {
        CommandBox(addresses)
    } else {
        Text("公开资料没有给出可屏蔽地址。", style = MaterialTheme.typography.bodySmall, color = MC.Dim)
    }
    Spacer(Modifier.height(4.dp))
    Text(
        "域名和 IP 会变，需要定期更新；明察不联网，不会改 DNS。",
        fontSize = 10.sp,
        color = MC.Dim,
    )
}

@Composable
private fun MissingComponentCard(status: CarrierStatus, scanning: Boolean) {
    val c = status.component
    CardBox {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${c.vendor} · ${c.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MC.Text,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                TagBox(if (scanning) "扫描中" else "未发现", if (scanning) MC.Amber else MC.Dim)
            }
            if (c.summary.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(c.summary, style = MaterialTheme.typography.bodySmall, color = MC.Dim)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "公开包名：" + if (c.packages.isEmpty()) "公开资料未给出" else c.packages.joinToString("、"),
                fontSize = 11.sp,
                color = MC.Dim,
            )
            if (c.codePackages.isNotEmpty()) {
                Text("代码包：${c.codePackages.joinToString("、")}", fontSize = 11.sp, color = MC.Dim)
            }
            Spacer(Modifier.height(3.dp))
            Text(
                when {
                    scanning -> "APK 内容还在扫描；结果出来后会更新。"
                    c.packages.isEmpty() -> "公开资料没有给出包名，只能按 APK 内地址识别；未命中不等于不存在。"
                    else -> "本机没有发现这些包名，APK 扫描也没有命中相关字符串。"
                },
                fontSize = 11.sp,
                color = MC.Dim,
            )
        }
    }
}

@Composable
private fun GeneralGuidanceCard() {
    CardBox {
        Column {
            SectionHeader("通用：怎么卸载 / 怎么屏蔽")
            Spacer(Modifier.height(8.dp))
            GuideStep(
                "01",
                "先看系统设置",
                "设置 → 应用 → 显示系统应用 → 找到上面的包名；「卸载 / 停用」能点就点，灰掉就是系统不允许。",
            )
            GuideStep(
                "02",
                "再用电脑 ADB",
                "需要电脑连接手机并打开 USB 调试；或者去「清理」页用 Shizuku。命令只影响当前用户，系统分区里的包还在；先记下恢复命令。",
            )
            GuideStep(
                "03",
                "不想动组件就屏蔽",
                "在路由器、自建 DNS 或支持自定义屏蔽的私人 DNS 里，把组件卡片里的域名加入屏蔽列表；能直连 IP 的，把 IP 也一起封。",
            )
            GuideStep(
                "04",
                "先想清楚副作用",
                "停用 / 卸载可能影响通话、APN、VoLTE、首次开机激活；恢复出厂设置后组件会重新出现。",
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "明察不联网；这页只展示事实，卸载 / 停用在「清理」页由你确认后通过 Shizuku 执行。",
                fontSize = 10.5.sp,
                color = MC.Dim,
            )
        }
    }
}

@Composable
private fun GuideStep(index: String, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Box(
            Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MC.Primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(index, fontSize = 10.sp, color = MC.Primary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MC.Text)
            Spacer(Modifier.height(2.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = MC.Dim)
        }
    }
}

@Composable
private fun CommandBox(text: String) {
    SelectionContainer {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MC.Surface2)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(
                text,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = MC.Text,
            )
        }
    }
}
