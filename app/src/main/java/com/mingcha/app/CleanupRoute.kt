package com.mingcha.app

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

/** 「清理」页的胶水层：Shizuku 监听、读取包状态、实际执行和刷新。 */
@Composable
fun CleanupRoute(onChanged: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<CleanupRow>>(emptyList()) }
    var privilege by remember { mutableStateOf<CleanupPrivilege>(CleanupPrivilege.Checking) }
    var busyPkg by remember { mutableStateOf<String?>(null) }
    var shizukuInstalled by remember { mutableStateOf(false) }
    var logs by remember { mutableStateOf<List<CleanupLog>>(emptyList()) }
    var scanning by remember { mutableStateOf(true) }
    var tick by remember { mutableIntStateOf(0) }

    val main = remember { Handler(Looper.getMainLooper()) }

    fun refreshPrivilege() {
        privilege = Privilege.state()
        shizukuInstalled = ShizukuInstaller.isInstalled(ctx)
    }

    val received =
        remember { Shizuku.OnBinderReceivedListener { privilege = Privilege.state() } }
    val dead =
        remember { Shizuku.OnBinderDeadListener { privilege = Privilege.state() } }
    val permissionResult =
        remember { Shizuku.OnRequestPermissionResultListener { _, _ -> privilege = Privilege.state() } }

    DisposableEffect(Unit) {
        Shizuku.addBinderReceivedListenerSticky(received, main)
        Shizuku.addBinderDeadListener(dead, main)
        Shizuku.addRequestPermissionResultListener(permissionResult, main)
        onDispose {
            Shizuku.removeBinderReceivedListener(received)
            Shizuku.removeBinderDeadListener(dead)
            Shizuku.removeRequestPermissionResultListener(permissionResult)
        }
    }

    // 从 Shizuku 授权页 / 应用信息页回来时重读一次。
    val owner = LocalLifecycleOwner.current
    var firstResume by remember { mutableStateOf(true) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (firstResume) {
                    firstResume = false
                } else {
                    refreshPrivilege()
                    tick++
                }
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(tick) {
        refreshPrivilege()
        scanning = true
        rows = runCatching { withContext(Dispatchers.IO) { CleanupRepo.scan(ctx) } }
            .getOrDefault(emptyList())
        scanning = false
    }

    fun reload() {
        scope.launch {
            rows = runCatching { withContext(Dispatchers.IO) { CleanupRepo.scan(ctx) } }
                .getOrDefault(rows)
            refreshPrivilege()
        }
    }

    fun perform(entry: CleanupEntry, uninstall: Boolean) {
        if (busyPkg != null) return
        scope.launch {
            busyPkg = entry.pkg
            try {
                val outcome = withContext(Dispatchers.IO) {
                    if (uninstall) CleanupRepo.uninstall(ctx, entry) else CleanupRepo.restore(ctx, entry)
                }
                logs = (logs + outcome.log).takeLast(3)
                rows = withContext(Dispatchers.IO) { CleanupRepo.scan(ctx) }
                refreshPrivilege()
                if (outcome.log.ok) onChanged()
            } catch (t: Throwable) {
                logs = (logs + CleanupLog(
                    title = "操作出错",
                    ok = false,
                    detail = t.message ?: t.javaClass.simpleName,
                    packageName = entry.pkg,
                )).takeLast(3)
            } finally {
                busyPkg = null
            }
        }
    }

    CleanupScreen(
        ui = CleanupUi(
            rows = rows,
            privilege = privilege,
            busyPkg = busyPkg,
            logs = logs,
            scanning = scanning,
            shizukuInstalled = shizukuInstalled,
        ),
        onRequestPermission = {
            Privilege.requestPermission()
            main.postDelayed({ refreshPrivilege() }, 500)
        },
        onInstallShizuku = {
            if (!ctx.packageManager.canRequestPackageInstalls()) {
                try {
                    ctx.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${ctx.packageName}"),
                        )
                    )
                    Toast.makeText(ctx, "允许明察安装应用后，回来再点一次", Toast.LENGTH_LONG).show()
                } catch (_: Throwable) {
                    Toast.makeText(ctx, "无法打开安装权限设置", Toast.LENGTH_LONG).show()
                }
            } else {
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { ShizukuInstaller.install(ctx) }
                    } catch (t: Throwable) {
                        Toast.makeText(
                            ctx,
                            "Shizuku 安装包准备失败：${t.message ?: "未知错误"}",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            }
        },
        onOpenShizuku = {
            val launch = ctx.packageManager.getLaunchIntentForPackage("moe.shizuku.manager")
            try {
                if (launch != null) {
                    ctx.startActivity(launch)
                } else {
                    ctx.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))
                    )
                }
            } catch (_: Throwable) {
            }
        },
        onRefresh = { reload() },
        onUninstall = { perform(it, uninstall = true) },
        onRestore = { perform(it, uninstall = false) },
    )
}
