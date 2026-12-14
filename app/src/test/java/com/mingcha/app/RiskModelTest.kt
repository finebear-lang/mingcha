package com.mingcha.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 风险模型是「详情页解释」的唯一依据：这里锁住归并规则和分数边界，
 * 免得哪天调参时界面上的拆解还是旧口径。
 */
class RiskModelTest {

    private fun perm(name: String, weight: Int) = PermItem(name, name, weight, weight >= 10)

    private fun component() = CarrierComponent(
        id = "test",
        vendor = "测试",
        name = "上报组件",
        summary = "",
        packages = listOf("com.example.reporter"),
        codePackages = emptyList(),
        domains = listOf("example.com"),
        ips = emptyList(),
        collects = emptyList(),
        conditions = "",
        frequency = "",
        transport = "",
        remoteControl = "",
        notes = emptyList(),
        sources = emptyList(),
    )

    @Test
    fun `上报组件按包名计二十五分，仅 APK 痕迹计八分`() {
        val c = component()
        val byPackage = RiskModel.carrierPart(listOf(CarrierHit(c, true, emptyList())))
        assertEquals(25.0, byPackage!!.points, 1e-9)
        assertEquals("包名命中", byPackage.detail)

        val byMarker = RiskModel.carrierPart(listOf(CarrierHit(c, false, listOf("example.com"))))
        assertEquals(8.0, byMarker!!.points, 1e-9)
        assertTrue(byMarker.detail.contains("1 个已知地址"))

        assertNull(RiskModel.carrierPart(emptyList()))
    }

    @Test
    fun `上报组件的拆解之和仍等于原始分`() {
        val parts = RiskModel.parts(
            listOf(perm("android.permission.CAMERA", 10)),
            emptyList(),
            RiskModel.carrierPart(listOf(CarrierHit(component(), true, emptyList()))),
        )
        assertEquals(2, parts.size)
        assertEquals(
            RiskModel.raw(
                listOf(perm("android.permission.CAMERA", 10)),
                emptyList(),
                false,
                RiskModel.carrierPart(listOf(CarrierHit(component(), true, emptyList()))),
            ),
            parts.sumOf { it.points },
            1e-9,
        )
    }

    @Test
    fun `同一类别只取最重的一条，其余按三成计入`() {
        val parts = RiskModel.parts(
            listOf(
                perm("android.permission.ACCESS_FINE_LOCATION", 12),
                perm("android.permission.ACCESS_COARSE_LOCATION", 6),
            ),
            emptyList(),
        )
        assertEquals(1, parts.size)
        assertEquals("位置", parts[0].label)
        assertEquals(12 + 6 * 0.3, parts[0].points, 1e-9)
    }

    @Test
    fun `特殊能力逐项列出，不并进权限类别`() {
        val parts = RiskModel.parts(
            listOf(perm("android.permission.CAMERA", 10)),
            listOf(SpecialItem("a11y", "无障碍服务", 25)),
        )
        assertEquals(listOf("无障碍服务", "相机与麦克风"), parts.map { it.label })
        assertEquals(25.0, parts[0].points, 1e-9)
        assertEquals("特殊能力", parts[0].detail)
    }

    @Test
    fun `拆解之和等于原始分`() {
        val perms = listOf(
            perm("android.permission.ACCESS_BACKGROUND_LOCATION", 26),
            perm("android.permission.CAMERA", 10),
            perm("android.permission.READ_CONTACTS", 10),
        )
        val specials = listOf(SpecialItem("overlay", "悬浮窗", 12))
        val parts = RiskModel.parts(perms, specials)
        assertEquals(RiskModel.raw(perms, specials, false), parts.sumOf { it.points }, 1e-9)
        assertEquals(RiskModel.raw(perms, specials, true), RiskModel.raw(perms, specials, false) * 0.85, 1e-9)
    }

    @Test
    fun `分数封顶九十七且随原始分单调`() {
        assertEquals(0, RiskModel.score(0.0))
        assertTrue(RiskModel.score(10_000.0) <= 97)
        val scores = (0..200 step 10).map { RiskModel.score(it.toDouble()) }
        assertEquals(scores.sorted(), scores)
    }

    @Test
    fun `体检分公式与钳制`() {
        assertEquals(100, RiskModel.overall(emptyList()))
        assertEquals(45, RiskModel.overall(listOf(50)))
        assertEquals(15, RiskModel.overall(listOf(97, 97)))
        assertEquals(97, RiskModel.overall(listOf(0, 0)))
    }
}
