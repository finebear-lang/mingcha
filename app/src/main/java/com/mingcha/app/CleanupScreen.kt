package com.mingcha.app

import androidx.compose.foundation.background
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 「清理」页要渲染的全部状态；截图测试用假数据，真机由 CleanupRoute 填充。 */
data class CleanupUi(
    val rows: List<CleanupRow>,
    val privilege: CleanupPrivilege = CleanupPrivilege.Checking,
    val busyPkg: String? = null,
    val logs: List<CleanupLog> = emptyList(),
    val scanning: Boolean = false,
    /** Shizuku 管理器是否已安装（决定按钮是「安装内置 Shizuku」还是「打开 Shizuku」）。 */
    val shizukuInstalled: Boolean = false,
)

/** 只读地展示状态；所有会改系统的事都由回调交给上层，确认弹窗也在这里。 */
@Composable
fun CleanupScreen(
    ui: CleanupUi,
    onRequestPermission: () -> Unit = {},
    onInstallShizuku: () -> Unit = {},
    onOpenShizuku: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onUninstall: (CleanupEntry) -> Unit = {},
    onRestore: (CleanupEntry) -> Unit = {},
) {
    var pending by remember { mutableStateOf<CleanupEntry?>(null) }

    val present = remember(ui.rows) {
        ui.rows.filter { it.state != CleanupState.ABSENT }
            .sortedWith(compareBy({ stateOrder(it.state) }, { it.entry.vendor }, { it.entry.pkg }))
    }
    val absent = remember(ui.rows) {
        ui.rows.filter { it.state == CleanupState.ABSENT }
            .sortedWith(compareBy({ it.entry.vendor }, { it.entry.pkg }))
    }
    val installed = ui.rows.count { it.state == CleanupState.INSTALLED || it.state == CleanupState.DISABLED }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.padding(top = 4.dp)) {
                Text("清理", style = MaterialTheme.typography.headlineSmall, color = MC.Text)
                Spacer(Modifier.height(4.dp))
                Text(
                    "用 Shizuku 以 shell 身份卸载遥测组件；不用 root，只处理当前用户",
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Dim,
                )
            }
        }

        item {
            ShizukuCard(
                privilege = ui.privilege,
                installed = ui.shizukuInstalled,
                onRequestPermission = onRequestPermission,
                onInstallShizuku = onInstallShizuku,
                onOpenShizuku = onOpenShizuku,
                onRefresh = onRefresh,
            )
        }

        item {
            SectionHeader("可清理组件", trailing = "${ui.rows.size} 个")
        }

        if (ui.scanning) {
            item {
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = MC.Primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("正在读取这些包在本机的状态…", fontSize = 11.sp, color = MC.Dim)
                }
            }
        }

        if (present.isEmpty() && absent.isNotEmpty()) {
            item {
                Text(
                    "本机没有发现清单里的组件。本页仍会列出完整名单，方便对照。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Dim,
                )
            }
        }

        if (present.isNotEmpty()) {
            item { SectionHeader("本机有", trailing = "${present.size} 个") }
            items(present, key = { "present-${it.entry.pkg}" }) { row ->
                ComponentCard(
                    row = row,
                    ui = ui,
                    onUninstall = { pending = it },
                    onRestore = onRestore,
                )
            }
        }

        if (absent.isNotEmpty()) {
            item { SectionHeader("本机没有", trailing = "${absent.size} 个") }
            items(absent, key = { "absent-${it.entry.pkg}" }) { row ->
                ComponentCard(
                    row = row,
                    ui = ui,
                    onUninstall = { pending = it },
                    onRestore = onRestore,
                )
            }
        }

        if (ui.logs.isNotEmpty()) {
            item { LogCard(ui.logs.last()) }
        }

        item {
            GuidanceCard(
                installed = installed,
                restorable = ui.rows.count { it.state == CleanupState.UNINSTALLED },
            )
        }
    }

    pending?.let { entry ->
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = MC.Surface,
            title = { Text("卸载 ${entry.name}？", color = MC.Text) },
            text = {
                Column {
                    Text(entry.pkg, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MC.Dim)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "只卸载当前用户（用户 0）里的这份组件；系统分区里的包还在，恢复出厂设置后会重新出现。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MC.Dim,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "会清掉它在这个用户里的数据。可能影响通话、APN、VoLTE、双卡；出问题用「恢复」装回来。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MC.Dim,
                    )
                    if (!entry.verified) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "TelemetryCleaner 对这个包的卸载标注为「未验证」。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MC.Amber,
                        )
                    }
                    if (entry.elevated) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "这个包受 ROM 保护；纯 shell 身份可能会被拦截，需要 Root 或 Dhizuku。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MC.Amber,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    onUninstall(entry)
                }) { Text("卸载", color = MC.Rose) }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text("取消", color = MC.Dim) }
            },
        )
    }
}

private fun stateOrder(state: CleanupState): Int = when (state) {
    CleanupState.INSTALLED -> 0
    CleanupState.DISABLED -> 1
    CleanupState.UNINSTALLED -> 2
    CleanupState.ABSENT -> 3
}

@Composable
private fun ShizukuCard(
    privilege: CleanupPrivilege,
    installed: Boolean,
    onRequestPermission: () -> Unit,
    onInstallShizuku: () -> Unit,
    onOpenShizuku: () -> Unit,
    onRefresh: () -> Unit,
) {
    CardBox {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Shizuku", style = MaterialTheme.typography.titleMedium, color = MC.Text, modifier = Modifier.weight(1f))
                when (privilege) {
                    CleanupPrivilege.Checking -> TagBox("检查中", MC.Dim)
                    CleanupPrivilege.NoShizuku -> TagBox(if (installed) "未运行" else "未安装", MC.Amber)
                    CleanupPrivilege.Denied -> TagBox("未授权", MC.Amber)
                    is CleanupPrivilege.Ready -> TagBox("已授权", MC.Mint)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                when (privilege) {
                    CleanupPrivilege.Checking -> "正在检查 Shizuku 状态…"
                    CleanupPrivilege.NoShizuku ->
                        if (installed) {
                            "Shizuku 已安装，但服务没在运行。打开 Shizuku，在开发者选项的无线调试里启动，再回来点「重新检测」；Android 11 及以上不用电脑。"
                        } else {
                            "Shizuku 还没安装。明查内置了 v${ShizukuBundle.VERSION} 安装包，点「安装内置 Shizuku」后仍需在系统弹窗里确认一次；装好再打开它，在无线调试里启动。"
                        }
                    CleanupPrivilege.Denied ->
                        "已连上 Shizuku，明察还没有权限。点「请求授权」，在弹窗里允许。"
                    is CleanupPrivilege.Ready -> if (privilege.uid == 0) {
                        "以 Root 身份执行（UID 0），可处理受 ROM 保护的组件。"
                    } else {
                        "以 shell 身份执行（UID ${privilege.uid}）；受 ROM 保护的组件会被拦截，随后尝试停用。"
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MC.Dim,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Shizuku 每次重启手机后需要重新启动；明察只有拿到授权才能执行卸载。",
                fontSize = 10.5.sp,
                color = MC.Dim.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (privilege is CleanupPrivilege.Denied) {
                    TextButton(onClick = onRequestPermission) { Text("请求授权", color = MC.Primary) }
                }
                if (privilege is CleanupPrivilege.NoShizuku) {
                    if (installed) {
                        TextButton(onClick = onOpenShizuku) { Text("打开 Shizuku", color = MC.Primary) }
                    } else {
                        TextButton(onClick = onInstallShizuku) { Text("安装内置 Shizuku", color = MC.Primary) }
                    }
                }
                TextButton(onClick = onRefresh) { Text("重新检测", color = MC.Dim) }
            }
        }
    }
}

@Composable
private fun ComponentCard(
    row: CleanupRow,
    ui: CleanupUi,
    onUninstall: (CleanupEntry) -> Unit,
    onRestore: (CleanupEntry) -> Unit,
) {
    val entry = row.entry
    val ready = ui.privilege is CleanupPrivilege.Ready
    val blocked = Cleanup.blockedByShell(entry, ui.privilege)
    val canAct = ready && !blocked && ui.busyPkg == null
    val showNote = row.state != CleanupState.ABSENT || entry.elevated || !entry.verified

    CardBox {
        Column {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${entry.vendor} · ${entry.name}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MC.Text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        entry.pkg,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        color = MC.Dim,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TagBox(stateLabel(row.state), stateColor(row.state))
                        if (!entry.verified) TagBox("未验证", MC.Amber)
                        if (blocked) TagBox("需 Root 或 Dhizuku", MC.Amber)
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (ui.busyPkg == entry.pkg) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = MC.Primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    when (row.state) {
                        CleanupState.INSTALLED -> TextButton(
                            onClick = { onUninstall(entry) },
                            enabled = canAct,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Text("卸载", color = if (canAct) MC.Rose else MC.Dim, fontWeight = FontWeight.Medium)
                        }
                        CleanupState.DISABLED, CleanupState.UNINSTALLED -> TextButton(
                            onClick = { onRestore(entry) },
                            enabled = canAct,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Text("恢复", color = if (canAct) MC.Mint else MC.Dim, fontWeight = FontWeight.Medium)
                        }
                        CleanupState.ABSENT -> Spacer(Modifier.width(8.dp))
                    }
                }
            }
            if (showNote && entry.note.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(entry.note, style = MaterialTheme.typography.bodySmall, color = MC.Dim)
            }
        }
    }
}

private fun stateLabel(state: CleanupState): String = when (state) {
    CleanupState.INSTALLED -> "已安装"
    CleanupState.DISABLED -> "已停用"
    CleanupState.UNINSTALLED -> "已卸载，可恢复"
    CleanupState.ABSENT -> "本机没有"
}

@Composable
private fun stateColor(state: CleanupState) = when (state) {
    CleanupState.INSTALLED, CleanupState.DISABLED -> MC.Amber
    CleanupState.UNINSTALLED -> MC.Mint
    CleanupState.ABSENT -> MC.Dim
}

@Composable
private fun LogCard(log: CleanupLog) {
    CardBox {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("最近操作", style = MaterialTheme.typography.labelLarge, color = MC.Dim)
                Spacer(Modifier.weight(1f))
                TagBox(if (log.ok) "成功" else "失败", if (log.ok) MC.Mint else MC.Rose)
            }
            Spacer(Modifier.height(6.dp))
            Text(log.title, style = MaterialTheme.typography.titleSmall, color = MC.Text)
            Spacer(Modifier.height(6.dp))
            SelectionContainer {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MC.Surface2)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(
                        log.detail,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MC.Text,
                    )
                }
            }
        }
    }
}

@Composable
private fun GuidanceCard(installed: Int, restorable: Int) {
    CardBox {
        Column {
            SectionHeader("说明")
            Spacer(Modifier.height(8.dp))
            GuideLine("只影响当前用户", "「卸载」调用包管理服务的 uninstall --user 0；系统分区里的包还在，恢复出厂设置后会重新出现。")
            GuideLine("会清数据", "卸载会清掉该组件在当前用户里的数据；恢复用 install-existing 装回系统保留的 APK。")
            GuideLine("先想副作用", "可能影响通话、APN、VoLTE、双卡和首次开机激活；有「恢复」按钮，出问题先装回来。")
            GuideLine("设备状态", "已安装或已停用 $installed 个，已卸载可恢复 $restorable 个。")
            GuideLine("来源与验证", "包名清单取自 TelemetryCleaner（MIT）；其 README 的验证状态照抄展示，不代表每台机器都成功。")
            Spacer(Modifier.height(4.dp))
            Text(
                "本页不联网；每次卸载都要你在弹窗里确认。Shizuku 不可用时按钮会置灰。",
                fontSize = 10.5.sp,
                color = MC.Dim,
            )
        }
    }
}

@Composable
private fun GuideLine(title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            title,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = MC.Text,
            modifier = Modifier.width(84.dp),
        )
        Text(body, style = MaterialTheme.typography.bodySmall, color = MC.Dim, modifier = Modifier.weight(1f))
    }
}
