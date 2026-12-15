package com.mingcha.app

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** 一次清理操作的结果：给界面显示的日志，以及操作后的包状态。 */
data class CleanupOutcome(
    val log: CleanupLog,
    val finalState: CleanupState?,
)

/**
 * 读当前用户（用户 0）下这些组件的安装状态，并执行卸载 / 停用 / 恢复。
 * 真正的命令只由 [Cleanup.command] 生成，包名限定在内置清单内。
 */
object CleanupRepo {

    fun scan(ctx: Context): List<CleanupRow> {
        val removed = removedPackages(ctx)
        return CarrierTelemetry.load(ctx).cleanup.map { entry ->
            val state = stateOf(ctx, entry.pkg)
            // 个别 ROM 在按用户卸载后不再返回 PackageInfo；记住自己删过的包，保证还能恢复。
            val shown = if (state == CleanupState.ABSENT && entry.pkg in removed) {
                CleanupState.UNINSTALLED
            } else {
                state
            }
            CleanupRow(entry, shown)
        }
    }

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("cleanup", Context.MODE_PRIVATE)

    private fun removedPackages(ctx: Context): Set<String> =
        prefs(ctx).getStringSet("removed", emptySet()) ?: emptySet()

    private fun markRemoved(ctx: Context, pkg: String) {
        prefs(ctx).edit().putStringSet("removed", removedPackages(ctx) + pkg).apply()
    }

    private fun markRestored(ctx: Context, pkg: String) {
        prefs(ctx).edit().putStringSet("removed", removedPackages(ctx) - pkg).apply()
    }

    fun stateOf(ctx: Context, pkg: String): CleanupState {
        val pm = ctx.packageManager
        val installed = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull()
        if (installed != null) {
            val enabled = runCatching { pm.getApplicationInfo(pkg, 0).enabled }.getOrDefault(true)
            return if (enabled) CleanupState.INSTALLED else CleanupState.DISABLED
        }
        // 系统分区里还在、只是当前用户卸载了：PackageManager 能查到它，可恢复。
        val onDevice = runCatching {
            pm.getPackageInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES)
        }.getOrNull()
        return if (onDevice != null) CleanupState.UNINSTALLED else CleanupState.ABSENT
    }

    suspend fun uninstall(ctx: Context, entry: CleanupEntry): CleanupOutcome = withContext(Dispatchers.IO) {
        val known = CarrierTelemetry.load(ctx).cleanup.map { it.pkg }
        val command = Cleanup.command(CleanupAction.UNINSTALL, entry.pkg, known)
        val first = PackageShell.execute(command)
        var state = awaitState(ctx, entry.pkg) { it != CleanupState.INSTALLED }

        if (state != CleanupState.INSTALLED) {
            markRemoved(ctx, entry.pkg)
            outcome(
                title = "已卸载 ${entry.pkg}",
                ok = true,
                command = command,
                result = first,
                state = state,
                fallback = null,
            )
        } else {
            // 卸载被 ROM 拒绝时，照 TelemetryCleaner 的做法再试一次停用。
            val disable = Cleanup.command(CleanupAction.DISABLE, entry.pkg, known)
            val second = PackageShell.execute(disable)
            state = awaitState(ctx, entry.pkg) { it == CleanupState.DISABLED }
            val stopped = state == CleanupState.DISABLED
            outcome(
                title = if (stopped) "已停用 ${entry.pkg}" else "卸载 / 停用失败",
                ok = stopped,
                command = command,
                result = first,
                state = state,
                fallback = disable to second,
            )
        }
    }

    suspend fun restore(ctx: Context, entry: CleanupEntry): CleanupOutcome = withContext(Dispatchers.IO) {
        val known = CarrierTelemetry.load(ctx).cleanup.map { it.pkg }
        val before = stateOf(ctx, entry.pkg)
        val action = when (before) {
            CleanupState.DISABLED -> CleanupAction.RESTORE_ENABLE
            CleanupState.UNINSTALLED, CleanupState.ABSENT -> CleanupAction.RESTORE_INSTALL
            CleanupState.INSTALLED -> return@withContext CleanupOutcome(
                CleanupLog("本来就在", true, "${entry.pkg} 已安装，无需恢复", entry.pkg),
                before,
            )
        }
        val command = Cleanup.command(action, entry.pkg, known)
        val result = PackageShell.execute(command)
        val state = awaitState(ctx, entry.pkg, 5_000) { it == CleanupState.INSTALLED }
        if (state == CleanupState.INSTALLED) markRestored(ctx, entry.pkg)
        outcome(
            title = if (state == CleanupState.INSTALLED) "已恢复 ${entry.pkg}" else "恢复失败",
            ok = state == CleanupState.INSTALLED,
            command = command,
            result = result,
            state = state,
            fallback = null,
        )
    }

    private suspend fun awaitState(
        ctx: Context,
        pkg: String,
        timeoutMs: Long = 5_000,
        done: (CleanupState) -> Boolean,
    ): CleanupState {
        val deadline = System.currentTimeMillis() + timeoutMs
        var state = stateOf(ctx, pkg)
        while (!done(state) && System.currentTimeMillis() < deadline) {
            delay(200)
            state = stateOf(ctx, pkg)
        }
        return state
    }

    private fun outcome(
        title: String,
        ok: Boolean,
        command: List<String>,
        result: ShellResult,
        state: CleanupState,
        fallback: Pair<List<String>, ShellResult>?,
    ): CleanupOutcome {
        val text = buildString {
            append("pm ").append(command.joinToString(" "))
            append("\n退出码：").append(result.exitCode)
            result.failure?.let { append("\n错误：").append(it) }
            val out = result.output.trim()
            if (out.isNotEmpty()) append("\n").append(out.take(4_000))
            if (fallback != null) {
                append("\n\n兜底：pm ").append(fallback.first.joinToString(" "))
                append("\n退出码：").append(fallback.second.exitCode)
                fallback.second.failure?.let { append("\n错误：").append(it) }
                val fallbackOut = fallback.second.output.trim()
                if (fallbackOut.isNotEmpty()) append("\n").append(fallbackOut.take(4_000))
            }
            append("\n\n当前状态：").append(state.label)
        }
        return CleanupOutcome(
            CleanupLog(title = title, ok = ok, detail = text, packageName = command.last()),
            state,
        )
    }
}
