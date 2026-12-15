package com.mingcha.app

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import java.io.File

/**
 * 内置的 Shizuku 管理器安装包。
 *
 * 只安装 APK 里自带的 v13.6.0，不接受外部路径；系统安装器仍会弹一次确认。
 * Shizuku 服务端必须由用户用无线调试 / ADB / Root 启动，明查不能代劳。
 */
object ShizukuInstaller {
    const val PACKAGE = "moe.shizuku.manager"

    fun isInstalled(ctx: Context): Boolean =
        runCatching { ctx.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess

    /** 用 PackageInstaller 会话安装内置 APK。调用方必须在 IO 线程执行。 */
    fun install(ctx: Context) {
        val apk = File(ctx.cacheDir, ShizukuBundle.ASSET)
        ctx.assets.open(ShizukuBundle.ASSET).use { input ->
            apk.outputStream().use { output -> input.copyTo(output) }
        }

        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL,
        ).apply { setSize(apk.length()) }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                session.openWrite("base.apk", 0, apk.length()).use { output ->
                    apk.inputStream().use { input -> input.copyTo(output) }
                    session.fsync(output)
                }
                var flags = PendingIntent.FLAG_UPDATE_CURRENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    flags = flags or PendingIntent.FLAG_MUTABLE
                }
                val callback = Intent(ctx, ShizukuInstallReceiver::class.java)
                val pending = PendingIntent.getBroadcast(ctx, sessionId, callback, flags)
                session.commit(pending.intentSender)
            }
        } catch (t: Throwable) {
            runCatching { installer.abandonSession(sessionId) }
            throw t
        }
    }
}
