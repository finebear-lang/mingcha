package com.mingcha.app

import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Parcel
import android.os.ParcelFileDescriptor
import android.os.ResultReceiver
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** 包管理服务返回的退出码与输出。 */
data class ShellResult(
    val exitCode: Int,
    val output: String,
    val failure: String? = null,
)

/** Shizuku 连接 / 授权状态。 */
object Privilege {
    const val REQUEST_CODE = 0x4D43

    fun state(): CleanupPrivilege = try {
        if (!Shizuku.pingBinder() || Shizuku.isPreV11()) {
            CleanupPrivilege.NoShizuku
        } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            CleanupPrivilege.Ready(Shizuku.getUid())
        } else {
            CleanupPrivilege.Denied
        }
    } catch (_: Throwable) {
        CleanupPrivilege.NoShizuku
    }

    fun requestPermission() {
        try {
            Shizuku.requestPermission(REQUEST_CODE)
        } catch (_: Throwable) {
        }
    }
}

/**
 * 以 Shizuku 的身份调用包管理服务的 shellCommand 事务。
 *
 * 参考 Eynnzerr/TelemetryCleaner 的 PackageBinder（MIT）：
 * 不经过 `pm` 命令行入口，直接向 system_server 的 package 服务发 shellCommand，
 * 以 shell 身份（UID 2000）执行 `uninstall` / `disable-user` / `install-existing`。
 */
object PackageShell {
    // IBinder.SHELL_COMMAND_TRANSACTION，隐藏常量；值是 '_CMD'。
    private const val SHELL_COMMAND_TRANSACTION = 0x5F434D44
    private const val COMMAND_TIMEOUT_SECONDS = 30L
    private const val OUTPUT_TIMEOUT_SECONDS = 5L
    private const val RESULT_TIMEOUT_SECONDS = 5L
    private const val MAX_OUTPUT = 64 * 1024

    /** 只接受 Cleanup.command 拼好的固定参数，调用方不得传任意命令。 */
    fun execute(args: List<String>): ShellResult {
        return try {
            val service = SystemServiceHelper.getSystemService("package")
                ?: return ShellResult(-1, "", "拿不到 package 服务")
            val binder = ShizukuBinderWrapper(service)
            val result = CommandResult()
            val (readEnd, writeEnd) = ParcelFileDescriptor.createPipe()
            val output = FutureTask {
                ParcelFileDescriptor.AutoCloseInputStream(readEnd).bufferedReader().use { reader ->
                    readBounded(reader)
                }
            }
            val failure = AtomicReference<Throwable?>(null)
            val done = CountDownLatch(1)
            val producer = Thread({
                try {
                    writeEnd.use { descriptor ->
                        ParcelFileDescriptor.open(File("/dev/null"), ParcelFileDescriptor.MODE_READ_ONLY).use { input ->
                            val data = Parcel.obtain()
                            val reply = Parcel.obtain()
                            try {
                                // 对应 BinderProxy.shellCommand：
                                // stdin、stdout、stderr、参数、ShellCallback、ResultReceiver。
                                data.writeFileDescriptor(input.fileDescriptor)
                                data.writeFileDescriptor(descriptor.fileDescriptor)
                                data.writeFileDescriptor(descriptor.fileDescriptor)
                                data.writeStringArray(args.toTypedArray())
                                data.writeStrongBinder(null)
                                result.writeToParcel(data, 0)
                                binder.transact(SHELL_COMMAND_TRANSACTION, data, reply, 0)
                                reply.readException()
                            } finally {
                                reply.recycle()
                                data.recycle()
                            }
                        }
                    }
    
        } catch (throwable: Throwable) {
                failure.set(throwable)
            } finally {
                done.countDown()
            }
        }, "mingcha-package-shell").apply { isDaemon = true }

        try {
            Thread(output, "mingcha-package-output").apply {
                isDaemon = true
                start()
            }
            producer.start()

            if (!done.await(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                return ShellResult(-1, "", "包管理服务超时")
            }
            failure.get()?.let {
                return ShellResult(-1, "", it.message ?: it.javaClass.simpleName)
            }
            val text = try {
                output.get(OUTPUT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            } catch (_: Throwable) {
                ""
            }
            ShellResult(result.awaitCode(), text)
        } finally {
            producer.interrupt()
            output.cancel(true)
            runCatching { readEnd.close() }
        }
        } catch (throwable: Throwable) {
            ShellResult(-1, "", throwable.message ?: throwable.javaClass.simpleName)
        }
    }

    private fun readBounded(reader: java.io.Reader): String {
        val buffer = CharArray(8 * 1024)
        val builder = StringBuilder()
        while (true) {
            val read = reader.read(buffer)
            if (read < 0) break
            if (builder.length < MAX_OUTPUT) {
                builder.append(buffer, 0, minOf(read, MAX_OUTPUT - builder.length))
            }
        }
        return builder.toString()
    }

    private class CommandResult : ResultReceiver(null) {
        private val completed = CountDownLatch(1)
        private var exitCode = -1

        override fun onReceiveResult(resultCode: Int, resultData: Bundle?) {
            exitCode = resultCode
            completed.countDown()
        }

        fun awaitCode(): Int =
            if (completed.await(RESULT_TIMEOUT_SECONDS, TimeUnit.SECONDS)) exitCode else -1
    }
}
