package com.mingcha.app

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PermsScreen(snap: Snapshot?) {
    if (snap == null) return

    var expanded by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column {
                Text("敏感权限总览", style = MaterialTheme.typography.headlineSmall, color = MC.Text)
                Spacer(Modifier.height(4.dp))
                Text(
                    "同一条权限，到底被多少应用要走了。点一条展开名单。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MC.Dim,
                )
                Spacer(Modifier.height(14.dp))
            }
        }

        items(snap.perms, key = { it.name }) { perm ->
            val isOpen = expanded == perm.name
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MC.Surface)
                    .clickable { expanded = if (isOpen) null else perm.name },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                when {
                                    perm.weight >= 15 -> MC.Rose
                                    perm.weight >= 8 -> MC.Amber
                                    else -> MC.Mint
                                }
                            ),
                    )
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(perm.label, style = MaterialTheme.typography.bodyLarge, color = MC.Text)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${perm.apps.size} 个应用申请",
                            style = MaterialTheme.typography.bodySmall,
                            color = MC.Dim,
                        )
                    }
                    Text(
                        "${perm.apps.size}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MC.Dim,
                    )
                    Icon(
                        Icons.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MC.Dim,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(if (isOpen) 90f else 0f),
                    )
                }
                AnimatedVisibility(visible = isOpen) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MC.Surface2)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        perm.apps.take(60).forEach { name ->
                            Text(
                                "· $name",
                                style = MaterialTheme.typography.bodySmall,
                                color = MC.Text.copy(alpha = 0.85f),
                            )
                        }
                        if (perm.apps.size > 60) {
                            Text(
                                "… 还有 ${perm.apps.size - 60} 个",
                                style = MaterialTheme.typography.bodySmall,
                                color = MC.Dim,
                            )
                        }
                    }
                }
            }
        }
    }
}
