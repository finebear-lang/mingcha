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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class SortMode(val label: String) {
    RISK("按风险"),
    USE("今天在用"),
    NAME("按名称"),
}

@Composable
fun AppsScreen(snap: Snapshot?, loading: Boolean, onOpenApp: (String) -> Unit) {
    if (snap == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MC.Primary, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
        return
    }

    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(SortMode.RISK) }

    val list = remember(snap, query, sort) {
        val filtered = snap.apps.filter {
            query.isBlank() ||
                it.name.contains(query, ignoreCase = true) ||
                it.pkg.contains(query, ignoreCase = true)
        }
        when (sort) {
            SortMode.RISK -> filtered.sortedByDescending { it.risk }
            SortMode.USE -> filtered.sortedByDescending { it.usedToday }
            SortMode.NAME -> filtered.sortedBy { it.name }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            Text("应用清单", style = MaterialTheme.typography.headlineSmall, color = MC.Text)
            Spacer(Modifier.height(4.dp))
            Text(
                "点开任意一个，看它要走了什么、今天用了多久",
                style = MaterialTheme.typography.bodySmall,
                color = MC.Dim,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MC.Surface)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = MC.Dim, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = MC.Text, fontSize = 15.sp),
                    cursorBrush = SolidColor(MC.Primary),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text("搜索应用名或包名", color = MC.Dim, fontSize = 15.sp)
                        }
                        inner()
                    },
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortMode.entries.forEach { mode ->
                    val selected = mode == sort
                    // 视觉上还是小药丸，但可点区域补到 48dp（Material/Apple 的最小触控标准）
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable { sort = mode },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) MC.Primary.copy(alpha = 0.18f) else MC.Surface)
                                .padding(horizontal = 13.dp, vertical = 7.dp),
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(list, key = { it.pkg }) { app ->
                AppRow(app = app, onClick = { onOpenApp(app.pkg) })
            }
        }
    }
}
