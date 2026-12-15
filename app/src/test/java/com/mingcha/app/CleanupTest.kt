package com.mingcha.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CleanupTest {

    private val dataset: CarrierDataset by lazy {
        CarrierTelemetry.parse(File("src/main/assets/carrier-telemetry.json").readText(Charsets.UTF_8))
    }
    private val known: List<String> = dataset.cleanup.map { it.pkg }

    @Test
    fun `四种操作的参数固定且只影响当前用户`() {
        val pkg = "com.miui.dmregservice"
        assertEquals(
            listOf("uninstall", "--user", "0", pkg),
            Cleanup.command(CleanupAction.UNINSTALL, pkg, known),
        )
        assertEquals(
            listOf("disable-user", "--user", "0", pkg),
            Cleanup.command(CleanupAction.DISABLE, pkg, known),
        )
        assertEquals(
            listOf("install-existing", "--user", "0", "--wait", pkg),
            Cleanup.command(CleanupAction.RESTORE_INSTALL, pkg, known),
        )
        assertEquals(
            listOf("enable", "--user", "0", pkg),
            Cleanup.command(CleanupAction.RESTORE_ENABLE, pkg, known),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `清单外的包名不能拼命令`() {
        Cleanup.command(CleanupAction.UNINSTALL, "com.example.evil", known)
    }

    @Test
    fun `卸载没变化才尝试停用`() {
        assertEquals(CleanupAction.DISABLE, Cleanup.fallbackAction(CleanupState.INSTALLED))
        assertNull(Cleanup.fallbackAction(CleanupState.UNINSTALLED))
        assertNull(Cleanup.fallbackAction(CleanupState.DISABLED))
        assertNull(Cleanup.fallbackAction(CleanupState.ABSENT))
    }

    @Test
    fun `受保护组件只在 shell 身份下被拦`() {
        val vivo = dataset.cleanup.first { it.pkg == "com.vivo.devicereg" }
        val reg = dataset.cleanup.first { it.pkg == "com.miui.dmregservice" }
        assertTrue(Cleanup.blockedByShell(vivo, CleanupPrivilege.Ready(2000)))
        assertFalse(Cleanup.blockedByShell(vivo, CleanupPrivilege.Ready(0)))
        assertFalse(Cleanup.blockedByShell(vivo, CleanupPrivilege.Denied))
        assertFalse(Cleanup.blockedByShell(vivo, CleanupPrivilege.NoShizuku))
        assertFalse(Cleanup.blockedByShell(reg, CleanupPrivilege.Ready(2000)))
    }
}
