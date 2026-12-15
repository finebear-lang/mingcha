package com.mingcha.app

/** 「清理」页可执行的操作。命令只在这里拼，参数只接受内置清单里的包名。 */
enum class CleanupAction(val label: String) {
    UNINSTALL("卸载"),
    DISABLE("停用"),
    RESTORE_INSTALL("恢复安装"),
    RESTORE_ENABLE("恢复启用"),
}

/** 一个包在当前用户（用户 0）下的状态。 */
enum class CleanupState(val label: String) {
    INSTALLED("已安装"),
    DISABLED("已停用"),
    UNINSTALLED("已卸载，可恢复"),
    ABSENT("本机没有"),
}

data class CleanupRow(val entry: CleanupEntry, val state: CleanupState)

/** Shizuku 连接 / 授权状态。uid 为 0 表示 Shizuku 以 Root 启动。 */
sealed interface CleanupPrivilege {
    data object Checking : CleanupPrivilege
    data object NoShizuku : CleanupPrivilege
    data object Denied : CleanupPrivilege
    data class Ready(val uid: Int) : CleanupPrivilege
}

/** 一次操作的结果，直接显示在页面上，可复制。 */
data class CleanupLog(
    val title: String,
    val ok: Boolean,
    val detail: String,
    val packageName: String = "",
)

/** 内置的 Shizuku 管理器（assets 里的原始 APK，未修改）。 */
object ShizukuBundle {
    const val VERSION = "13.6.0"
    const val ASSET = "shizuku-$VERSION.apk"
    const val SIZE = 2_571_773L
    const val SHA256 = "6e273ab0e991c4e79bc8b1bbb9b9dd739ccac1a8712a541a214078886b7b790f"
}

object Cleanup {
    /**
     * 拼出给包管理服务的参数。包名必须在内置清理清单里：
     * 页面上的按钮只能操作清单内的组件，不接受外部传入的任意包名。
     */
    fun command(action: CleanupAction, pkg: String, known: Collection<String>): List<String> {
        require(pkg in known) { "不在清理清单里的包名：$pkg" }
        return when (action) {
            CleanupAction.UNINSTALL -> listOf("uninstall", "--user", "0", pkg)
            CleanupAction.DISABLE -> listOf("disable-user", "--user", "0", pkg)
            CleanupAction.RESTORE_INSTALL -> listOf("install-existing", "--user", "0", "--wait", pkg)
            CleanupAction.RESTORE_ENABLE -> listOf("enable", "--user", "0", pkg)
        }
    }

    /**
     * vivo Device Management 等受保护组件在纯 shell（UID 2000）下会被拦截；
     * Shizuku 以 Root 启动（UID 0）时不受此限。
     */
    fun blockedByShell(entry: CleanupEntry, privilege: CleanupPrivilege): Boolean =
        entry.elevated && privilege is CleanupPrivilege.Ready && privilege.uid != 0

    /** 卸载后如果状态没变，才值得走「停用」兜底。 */
    fun fallbackAction(after: CleanupState): CleanupAction? =
        if (after == CleanupState.INSTALLED) CleanupAction.DISABLE else null
}
