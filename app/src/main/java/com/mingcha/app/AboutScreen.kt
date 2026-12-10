package com.mingcha.app

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AboutScreen(snap: Snapshot?) {
    val ctx = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text("关于明察", style = MaterialTheme.typography.headlineSmall, color = MC.Text)
        Spacer(Modifier.height(4.dp))
        Text("一个只读的 Android 应用行为观察工具", style = MaterialTheme.typography.bodySmall, color = MC.Dim)
        Spacer(Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(MC.Surface, Color(0xFF1B1338))))
                .padding(18.dp),
        ) {
            Column {
                Text("MINGCHA 1.0.0", fontSize = 11.sp, letterSpacing = 2.sp, color = MC.Primary)
                Spacer(Modifier.height(8.dp))
                Text(
                    "不用 Root，不用电脑，不用 ADB。\n只借系统本来就有的公开接口，把答案翻译成人话。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MC.Text,
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionHeader("三条硬规矩")
        Spacer(Modifier.height(8.dp))
        Rule("01", "没有网络权限", "清单里不申请 INTERNET。不是「承诺不上传」，是系统不给这个能力。")
        Rule("02", "只读，不改动", "不伪造系统状态，不偷偷撤销权限。要动手，我们把你送到系统设置页。")
        Rule("03", "数据不出手机", "全部统计在本地内存里算完就丢，导出由你自己决定发给谁。")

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
            }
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
            "明察 1.0.0 · Apache-2.0 · 单模块、无第三方 SDK、无广告",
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
