package com.mingcha.app

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AboutScreen(
    snap: Snapshot?,
    version: String = appVersion(LocalContext.current),
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeMode: (ThemeMode) -> Unit = {},
) {
    val ctx = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text("关于明察", style = MaterialTheme.typography.headlineSmall, color = MC.Text)
        Spacer(Modifier.height(4.dp))
        Text("一个能看、能清遥测的 Android 工具", style = MaterialTheme.typography.bodySmall, color = MC.Dim)
        Spacer(Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(MC.Surface, MC.Glow)))
                .padding(18.dp),
        ) {
            Column {
                Text("MINGCHA $version", fontSize = 11.sp, letterSpacing = 2.sp, color = MC.Primary)
                Spacer(Modifier.height(8.dp))
                Text(
                    "不用 Root，不用电脑。\n观察只借系统本来就有的公开接口；清理遥测用 Shizuku 以 shell 身份执行，每次都要你确认。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MC.Text,
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionHeader("三条硬规矩")
        Spacer(Modifier.height(8.dp))
        Rule("01", "没有网络权限", "清单里不申请 INTERNET。不是「承诺不上传」，是系统不给这个能力。")
        Rule("02", "改系统要你点头", "观察是只读的；卸载 / 停用只在弹窗确认后通过 Shizuku 执行。装内置 Shizuku 也走系统安装器。")
        Rule("03", "数据不出手机", "统计存在本机数据库，保留 90 天；随时可以一键清空，导出由你自己决定发给谁。")

        Spacer(Modifier.height(18.dp))
        SectionHeader("当前状态")
        Spacer(Modifier.height(8.dp))
        CardBox {
            Column {
                Row {
                    Text("已扫描应用", color = MC.Dim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text("${snap?.apps?.size ?: 0}", color = MC.Text, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(6.dp))
                Row {
                    Text("使用情况访问", color = MC.Dim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text(
                        if (snap?.hasUsageAccess == true) "已授权" else "未授权",
                        color = if (snap?.hasUsageAccess == true) MC.Mint else MC.Amber,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row {
                    Text("APK 内容扫描", color = MC.Dim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    val pending = snap?.carrierPending ?: 0
                    Text(
                        when {
                            snap == null -> "—"
                            pending > 0 -> "待扫描 $pending"
                            else -> "已完成"
                        },
                        color = if (pending > 0) MC.Amber else MC.Mint,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionHeader("外观")
        Spacer(Modifier.height(8.dp))
        CardBox {
            Column {
                Text(
                    "默认跟随系统的深色设置；也可以单独钉住，不影响其他设置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Dim,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = mode == themeMode
                        // 视觉上小药丸，可点区域补到 48dp
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable { onThemeMode(mode) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) MC.Primary.copy(alpha = 0.16f) else MC.Surface2)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    mode.label,
                                    fontSize = 12.sp,
                                    color = if (selected) MC.Primary else MC.Dim,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionHeader("历史数据")
        Spacer(Modifier.height(8.dp))
        CardBox {
            Column {
                Row {
                    Text("保留期", color = MC.Dim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text("90 天（超期自动修剪）", color = MC.Text, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "每天每应用只记两个数：前台时长、收发字节。不记事件、不记内容。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Dim,
                )
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { confirmClear = true }) {
                    Text("清除全部历史", color = MC.Rose)
                }
            }
        }

        if (confirmClear) {
            AlertDialog(
                onDismissRequest = { confirmClear = false },
                containerColor = MC.Surface,
                title = { Text("清除全部历史？", color = MC.Text) },
                text = { Text("会删掉本机保存的所有每日统计，无法恢复。", color = MC.Dim) },
                confirmButton = {
                    TextButton(onClick = {
                        Repo.clearHistory(ctx)
                        confirmClear = false
                    }) { Text("清除", color = MC.Rose) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmClear = false }) { Text("取消", color = MC.Dim) }
                },
            )
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                snap?.let { s ->
                    try {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "明察 · 本机应用诊断")
                            putExtra(Intent.EXTRA_TEXT, Repo.exportJson(s))
                        }
                        ctx.startActivity(Intent.createChooser(intent, "导出诊断数据"))
                    } catch (e: Exception) {
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MC.Surface, contentColor = MC.Text),
        ) {
            Text("导出 JSON（交给你自己）", fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "明察 $version · Apache-2.0 · 单模块、无广告 · 第三方只有 Shizuku（API + 内置安装包，Apache-2.0）",
            style = MaterialTheme.typography.bodySmall,
            color = MC.Dim.copy(alpha = 0.7f),
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Rule(index: String, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Box(
            Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(MC.Primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(index, fontSize = 11.sp, color = MC.Primary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MC.Text)
            Spacer(Modifier.height(2.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = MC.Dim)
        }
    }
}
