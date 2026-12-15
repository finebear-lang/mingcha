package com.mingcha.app

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val ctx = LocalContext.current
            var mode by remember { mutableStateOf(ThemePref.read(ctx)) }
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            MingChaTheme(darkTheme = dark) {
                MingChaApp(
                    themeMode = mode,
                    onThemeMode = {
                        mode = it
                        ThemePref.write(ctx, it)
                    },
                )
            }
        }
    }
}

sealed interface Dest {
    data object Home : Dest
    data object Apps : Dest
    data object Perms : Dest
    data object Carrier : Dest
    data object Clean : Dest
    data object About : Dest
    data class Detail(val pkg: String) : Dest
}

@Composable
fun MingChaApp(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeMode: (ThemeMode) -> Unit = {},
) {
    val ctx = LocalContext.current
    var dest by remember { mutableStateOf<Dest>(Dest.Home) }
    var detailOrigin by remember { mutableStateOf<Dest>(Dest.Apps) }
    var snap by remember { mutableStateOf<Snapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    var refreshJob by remember { mutableStateOf<Job?>(null) }

    // 先出主快照，再按批扫 APK 里的上报地址；每批扫完刷新一次，扫完才收工。
    val refresh: () -> Unit = {
        if (refreshJob?.isActive != true) {
            refreshJob = scope.launch {
                loading = true
                try {
                    var current = withContext(Dispatchers.IO) {
                        runCatching { Repo.load(ctx) }.getOrNull()
                    }
                    if (current != null) {
                        snap = current
                        loading = false
                    }
                    while (current != null && current.carrierPending > 0) {
                        val scanned = withContext(Dispatchers.IO) {
                            runCatching { Repo.scanCarrierBatch(ctx) }.getOrDefault(0)
                        }
                        if (scanned <= 0) break
                        val next = withContext(Dispatchers.IO) {
                            runCatching { Repo.load(ctx) }.getOrNull()
                        } ?: break
                        snap = next
                        current = next
                    }
                } finally {
                    loading = false
                }
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    val owner = LocalLifecycleOwner.current
    var firstResume by remember { mutableStateOf(true) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (firstResume) firstResume = false else refresh()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = dest !is Dest.Home) {
        dest = if (dest is Dest.Detail) detailOrigin else Dest.Home
    }

    val topLevel = dest is Dest.Home || dest is Dest.Apps || dest is Dest.Perms ||
        dest is Dest.Carrier || dest is Dest.Clean || dest is Dest.About

    Scaffold(
        containerColor = MC.Bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (topLevel) {
                BottomBar(current = dest) { dest = it }
            }
        },
    ) { inner ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .statusBarsPadding(),
        ) {
            when (val d = dest) {
                Dest.Home -> HomeScreen(
                    snap = snap,
                    loading = loading,
                    onRefresh = refresh,
                    onOpenApps = { dest = Dest.Apps },
                    onOpenPerms = { dest = Dest.Perms },
                    onOpenApp = { pkg ->
                        detailOrigin = Dest.Home
                        dest = Dest.Detail(pkg)
                    },
                    onGrantUsage = {
                        try {
                            ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        } catch (e: Exception) {
                            try {
                                ctx.startActivity(Intent(Settings.ACTION_SETTINGS))
                            } catch (e2: Exception) {
                            }
                        }
                    },
                )

                Dest.Apps -> AppsScreen(snap = snap, loading = loading) { pkg ->
                    detailOrigin = Dest.Apps
                    dest = Dest.Detail(pkg)
                }

                Dest.Perms -> PermsScreen(snap = snap)

                Dest.Carrier -> CarrierScreen(snap = snap) { pkg ->
                    detailOrigin = Dest.Carrier
                    dest = Dest.Detail(pkg)
                }

                Dest.Clean -> CleanupRoute(onChanged = refresh)

                Dest.About -> AboutScreen(
                    snap = snap,
                    themeMode = themeMode,
                    onThemeMode = onThemeMode,
                )

                is Dest.Detail -> {
                    val app = snap?.apps?.firstOrNull { it.pkg == d.pkg }
                    if (app == null) {
                        LaunchedEffect(d.pkg) { dest = detailOrigin }
                    } else {
                        val series by produceState(initialValue = emptyList<DayPoint>(), app.pkg) {
                            value = withContext(Dispatchers.IO) { Repo.appSeries(ctx, app.pkg) }
                        }
                        Box(Modifier.navigationBarsPadding()) {
                            DetailScreen(
                                app = app,
                                history = series,
                                hasUsage = snap?.hasUsageAccess == true,
                                onGrantUsage = {
                                    try {
                                        ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                    } catch (e: Exception) {
                                    }
                                },
                                onBack = { dest = detailOrigin },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BottomBar(current: Dest, onSelect: (Dest) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MC.Bar)
            .navigationBarsPadding()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        NavItem(Icons.Filled.Home, "首页", current is Dest.Home, modifier = Modifier.weight(1f)) { onSelect(Dest.Home) }
        NavItem(Icons.Filled.List, "应用", current is Dest.Apps, modifier = Modifier.weight(1f)) { onSelect(Dest.Apps) }
        NavItem(Icons.Filled.Lock, "权限", current is Dest.Perms, modifier = Modifier.weight(1f)) { onSelect(Dest.Perms) }
        NavItem(Icons.Filled.Warning, "上报", current is Dest.Carrier, modifier = Modifier.weight(1f)) { onSelect(Dest.Carrier) }
        NavItem(Icons.Filled.Delete, "清理", current is Dest.Clean, modifier = Modifier.weight(1f)) { onSelect(Dest.Clean) }
        NavItem(Icons.Filled.Info, "关于", current is Dest.About, modifier = Modifier.weight(1f)) { onSelect(Dest.About) }
    }
}

@Composable
private fun NavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (selected) MC.Primary else MC.Dim,
            modifier = Modifier.size(21.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            fontSize = 10.5.sp,
            color = if (selected) MC.Primary else MC.Dim,
        )
    }
}
