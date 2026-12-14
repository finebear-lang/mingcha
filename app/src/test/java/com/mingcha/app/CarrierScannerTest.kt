package com.mingcha.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CarrierScannerTest {

    private fun zip(entries: Map<String, ByteArray>): File {
        val f = Files.createTempFile("mingcha-scan", ".apk").toFile()
        ZipOutputStream(f.outputStream().buffered()).use { z ->
            for ((name, bytes) in entries) {
                z.putNextEntry(ZipEntry(name))
                z.write(bytes)
                z.closeEntry()
            }
        }
        return f
    }

    @Test
    fun `dex 里的域名大小写不敏感`() {
        val f = zip(mapOf("classes.dex" to "xx HTTPS://A.FXLTSBL.COM/a".toByteArray()))
        assertEquals(
            listOf("fxltsbl.com"),
            CarrierScanner.scan(listOf(f), listOf("fxltsbl.com", "dm.wo.com.cn")),
        )
    }

    @Test
    fun `资源表里的 UTF-16LE 字符串也能扫到`() {
        val f = zip(mapOf("resources.arsc" to "zzhc.vnet.cn".toByteArray(Charsets.UTF_16LE)))
        assertEquals(
            listOf("zzhc.vnet.cn"),
            CarrierScanner.scan(listOf(f), listOf("zzhc.vnet.cn")),
        )
    }

    @Test
    fun `多个 dex 条目合起来找`() {
        val f = zip(
            mapOf(
                "classes.dex" to "x".repeat(4096).toByteArray(),
                "classes2.dex" to "https://dm.wo.com.cn:18080/register".toByteArray(),
            )
        )
        assertEquals(listOf("dm.wo.com.cn"), CarrierScanner.scan(listOf(f), listOf("dm.wo.com.cn")))
    }

    @Test
    fun `不扫描图片等二进制资源`() {
        val f = zip(mapOf("res/drawable/logo.png" to "fxltsbl.com".toByteArray()))
        assertTrue(CarrierScanner.scan(listOf(f), listOf("fxltsbl.com")).isEmpty())
    }

    @Test
    fun `块边界上的命中不会漏`() {
        val marker = "fxltsbl.com"
        val prefix = ByteArray((1 shl 20) - 3) { 'x'.code.toByte() }
        val bytes = prefix + marker.toByteArray() + ByteArray(64)
        val f = zip(mapOf("classes.dex" to bytes))
        assertEquals(listOf(marker), CarrierScanner.scan(listOf(f), listOf(marker)))
    }

    @Test
    fun `有基域名时不再重复扫子域名`() {
        val dataset = CarrierTelemetry.parse(
            File("src/main/assets/carrier-telemetry.json").readText(Charsets.UTF_8)
        )
        val markers = CarrierScanner.markers(dataset.entries)
        assertTrue(markers.contains("fxltsbl.com"))
        assertFalse(markers.contains("a.fxltsbl.com"))
        assertFalse(markers.contains("b.fxltsbl.com"))
        assertTrue(markers.contains("cn.richinfo.dm"))
        assertTrue(markers.contains("dm.wo.com.cn"))
    }

    @Test
    fun `组件按域名或代码包匹配上`() {
        val dataset = CarrierTelemetry.parse(
            File("src/main/assets/carrier-telemetry.json").readText(Charsets.UTF_8)
        )
        val cmcc = dataset.entries.first { it.id == "cmcc-regservice" }
        assertTrue(cmcc.matchesMarker("a.fxltsbl.com"))
        assertTrue(cmcc.matchesMarker("cn.richinfo.dm"))
        assertFalse(cmcc.matchesMarker("dm.wo.com.cn"))
    }
}
