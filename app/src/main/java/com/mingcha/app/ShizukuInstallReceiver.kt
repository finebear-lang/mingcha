package com.mingcha.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.widget.Toast

/** 接收 PackageInstaller 的安装状态；需要时把系统确认界面拉起来。 */
class ShizukuInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val prompt = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (prompt != null) {
                    prompt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(prompt) }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                Toast.makeText(context, "Shizuku 已安装，回到明察点「打开 Shizuku」", Toast.LENGTH_LONG).show()
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                Toast.makeText(context, "已取消安装 Shizuku", Toast.LENGTH_SHORT).show()
            }
            else -> {
                Toast.makeText(context, "Shizuku 安装未完成", Toast.LENGTH_LONG).show()
            }
        }
    }
}
