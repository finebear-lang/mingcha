package com.mingcha.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 内置数据文件本身的守门：格式、关键事实和出处。 */
class CarrierDataTest {

    private val dataset: CarrierDataset by lazy {
        CarrierTelemetry.parse(File("src/main/assets/carrier-telemetry.json").readText(Charsets.UTF_8))
    }

    private fun entry(id: String) = dataset.entries.first { it.id == id }

    @Test
    fun `数据文件可解析且版本明确`() {
        assertEquals(2, dataset.version)
        assertEquals("2026-12-15", dataset.updated)
        assertEquals(
            listOf("cmcc-regservice", "cta-autoregist", "cu-systemhelper", "mi-security"),
            dataset.entries.map { it.id },
        )
    }

    @Test
    fun `三家运营商和已知包名都在`() {
        assertEquals(
            listOf(
                "com.miui.dmregservice",
                "com.coloros.regservice",
                "com.vivo.devicereg",
                "com.huawei.regservice",
                "com.hihonor.regservice",
                "com.meizu.regservice",
            ),
            entry("cmcc-regservice").packages,
        )
        assertEquals(
            listOf(
                "com.oppo.ctautoregist",
                "com.xiaomi.registration",
                "com.huawei.android.UEInfoCheck",
                "com.huawei.android.AutoRegSms",
                "com.hihonor.android.UEInfoCheck",
                "com.hihonor.android.AutoRegSms",
                "cn.nubia.register",
            ),
            entry("cta-autoregist").packages,
        )
        assertEquals(listOf("com.mobiletools.systemhelper"), entry("cu-systemhelper").packages)
        assertTrue(entry("cmcc-regservice").domains.contains("fxltsbl.com"))
        assertTrue(entry("cta-autoregist").domains.contains("typdm.tydevice.com"))
        assertTrue(entry("cu-systemhelper").domains.contains("dm.wo.com.cn"))
    }

    @Test
    fun `小米安全组件包名未知时只能靠域名识别`() {
        val entry = entry("mi-security")
        assertTrue(entry.packages.isEmpty())
        assertTrue(entry.domains.contains("fraud-detection.engine.miui.com"))
        assertTrue(entry.sources.isNotEmpty())
    }

    @Test
    fun `卸载说明覆盖已知包名，小米组件只能靠域名`() {
        val cmcc = entry("cmcc-regservice")
        assertEquals(2, cmcc.removals.size)
        assertTrue(cmcc.removals.any { it.command.contains("com.miui.dmregservice") })
        assertTrue(cmcc.removals.any { it.command.contains("com.coloros.regservice") })

        val mi = entry("mi-security")
        assertTrue(mi.removals.isEmpty())
        assertTrue(mi.removalNotes.isNotEmpty())

        for (e in dataset.entries) {
            assertTrue("${e.id} 既没有卸载办法也没有注意事项", e.removals.isNotEmpty() || e.removalNotes.isNotEmpty())
            for (r in e.removals) {
                assertTrue("${e.id} 卸载条目标签为空", r.label.isNotBlank())
                assertTrue("${e.id} 命令为空", r.command.isNotBlank())
                assertTrue("${e.id} 缺少恢复命令", r.restore.isNotBlank())
                assertTrue(
                    "${e.id} 的命令包名不在数据里：${r.command}",
                    e.packages.any { pkg -> r.command.contains(pkg) },
                )
            }
        }
    }

    @Test
    fun `清理清单覆盖 14 个包且每个包都能在事实表里找到`() {
        assertEquals(14, dataset.cleanup.size)
        val names = dataset.cleanup.map { it.pkg }
        assertEquals(names.size, names.toSet().size)
        assertEquals(
            dataset.entries.flatMap { it.packages }.toSet(),
            names.toSet(),
        )
        for (c in dataset.cleanup) {
            assertTrue("${c.pkg} 缺厂商", c.vendor.isNotBlank())
            assertTrue("${c.pkg} 缺运营商", c.carrier.isNotBlank())
            assertTrue("${c.pkg} 缺名称", c.name.isNotBlank())
            assertTrue("${c.pkg} 缺说明", c.note.isNotBlank())
        }
        assertEquals(listOf("com.vivo.devicereg"), dataset.cleanup.filter { it.elevated }.map { it.pkg })
        assertEquals(listOf("cn.nubia.register"), dataset.cleanup.filter { !it.verified }.map { it.pkg })
    }

    @Test
    fun `每条事实都有公开出处，采集字段和条件不为空`() {
        for (e in dataset.entries) {
            assertTrue("${e.id} 缺出处", e.sources.isNotEmpty())
            assertTrue("${e.id} 缺采集字段", e.collects.isNotEmpty())
            assertTrue("${e.id} 缺条件", e.conditions.isNotBlank())
            for (s in e.sources) {
                assertTrue("${e.id} 出处标题为空", s.title.isNotBlank())
                assertTrue("${e.id} 出处 URL 不是 https", s.url.startsWith("https://"))
            }
        }
    }
}
