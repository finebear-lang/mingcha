package com.mingcha.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Rule
import org.junit.Test
import java.io.File

class ScreenshotTest {

    /** 演示数据用中文标签，这里补上对应的真权限名，归类与算分才和真机一致。 */
    private val DEMO_PERM_NAMES = mapOf(
        "后台位置" to "android.permission.ACCESS_BACKGROUND_LOCATION",
        "精确位置" to "android.permission.ACCESS_FINE_LOCATION",
        "大致位置" to "android.permission.ACCESS_COARSE_LOCATION",
        "麦克风" to "android.permission.RECORD_AUDIO",
        "相机" to "android.permission.CAMERA",
        "读取通讯录" to "android.permission.READ_CONTACTS",
        "悬浮窗" to "android.permission.SYSTEM_ALERT_WINDOW",
        "读取设备信息" to "android.permission.READ_PHONE_STATE",
        "读取文件" to "android.permission.READ_EXTERNAL_STORAGE",
        "联网" to "android.permission.INTERNET",
    )

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false),
        theme = "android:Theme.Material.NoActionBar",
    )

    private val dataset: CarrierDataset by lazy {
        CarrierTelemetry.parse(
            File("src/main/assets/carrier-telemetry.json").readText(Charsets.UTF_8)
        )
    }

    private val carrierComponents: List<CarrierComponent> get() = dataset.entries

    /** 演示：两个已安装、一个已停用、一个按用户卸载过，其余本机没有。 */
    private val cleanupRows: List<CleanupRow> by lazy {
        val installed = setOf("com.miui.dmregservice", "com.mobiletools.systemhelper")
        val disabled = setOf("com.oppo.ctautoregist")
        val uninstalled = setOf("com.xiaomi.registration")
        dataset.cleanup.map { entry ->
            CleanupRow(
                entry,
                when {
                    entry.pkg in installed -> CleanupState.INSTALLED
                    entry.pkg in disabled -> CleanupState.DISABLED
                    entry.pkg in uninstalled -> CleanupState.UNINSTALLED
                    else -> CleanupState.ABSENT
                },
            )
        }
    }

    private val cleanupUi = CleanupUi(
        rows = cleanupRows,
        privilege = CleanupPrivilege.Ready(2000),
        logs = listOf(
            CleanupLog(
                title = "已卸载 com.xiaomi.registration",
                ok = true,
                detail = "pm uninstall --user 0 com.xiaomi.registration\n退出码：0\nSuccess\n\n当前状态：已卸载，可恢复",
                packageName = "com.xiaomi.registration",
            )
        ),
    )

    private fun app(
        pkg: String,
        name: String,
        used: Long,
        net: Long,
        system: Boolean = false,
        perms: List<Pair<String, Int>> = emptyList(),
        specials: List<Pair<String, Int>> = emptyList(),
        carrierHits: List<CarrierHit> = emptyList(),
    ): AppEntry {
        val permItems = perms.map {
            PermItem(DEMO_PERM_NAMES[it.first] ?: it.first, it.first, it.second, it.second >= 10)
        }
        val specialItems = specials.map { SpecialItem(it.first, it.first, it.second) }
        return AppEntry(
            pkg = pkg,
            name = name,
            uid = 10000 + pkg.hashCode().and(0xFFFF),
            system = system,
            versionName = "1.2.3",
            targetSdk = 34,
            firstInstall = 1_700_000_000_000L,
            lastUpdate = 1_760_000_000_000L,
            installer = if (system) null else "com.android.vending",
            apkBytes = 48L * 1024 * 1024,
            perms = permItems,
            specials = specialItems,
            // 不再手写分数：和 Repo 用同一个模型算，截图里的解释才对得上
            risk = RiskModel.score(
                RiskModel.raw(permItems, specialItems, system, RiskModel.carrierPart(carrierHits))
            ),
            usedToday = used,
            netToday = net,
            carrierHits = carrierHits,
        )
    }


    /** 14 天演示数据：前几天低、中间高、最后两天回落，看起来像真实使用。 */
    private val demoHistory: List<DayPoint> = run {
        val hours = listOf(1.4, 2.1, 1.9, 2.6, 3.4, 2.8, 4.1, 3.2, 2.4, 3.8, 4.6, 3.1, 2.2, 1.6)
        val gb = listOf(0.4, 0.6, 0.5, 0.9, 1.2, 0.8, 1.4, 1.1, 0.7, 1.3, 1.6, 1.0, 0.6, 0.3)
        val days = listOf(
            "2026-11-27", "2026-11-28", "2026-11-29", "2026-11-30", "2026-12-01", "2026-12-02",
            "2026-12-03", "2026-12-04", "2026-12-05", "2026-12-06", "2026-12-07", "2026-12-08",
            "2026-12-09", "2026-12-10",
        )
        days.mapIndexed { i, d ->
            DayPoint(
                day = d,
                usage = (hours[i] * 3600_000).toLong(),
                net = (gb[i] * 1024 * 1024 * 1024).toLong(),
            )
        }
    }

    private val demo: Snapshot = run {
        val apps = listOf(
            app(
                "com.ss.android.ugc.aweme", "抖音", 72L * 60_000, 320L * 1024 * 1024,
                perms = listOf("后台位置" to 26, "麦克风" to 12, "相机" to 10, "读取通讯录" to 10, "悬浮窗" to 12, "读取设备信息" to 6),
                specials = listOf("通知使用权" to 15),
            ),
            app(
                "com.xunmeng.pinduoduo", "拼多多", 21L * 60_000, 96L * 1024 * 1024,
                perms = listOf("后台位置" to 26, "精确位置" to 12, "读取通讯录" to 10, "悬浮窗" to 12, "读取设备信息" to 6),
            ),
            app(
                "com.taobao.taobao", "淘宝", 18L * 60_000, 140L * 1024 * 1024,
                perms = listOf("精确位置" to 12, "相机" to 10, "读取通讯录" to 10, "悬浮窗" to 12, "读取设备信息" to 6),
            ),
            app(
                "com.autonavi.minimap", "高德地图", 9L * 60_000, 12L * 1024 * 1024,
                perms = listOf("后台位置" to 26, "精确位置" to 12, "麦克风" to 12, "读取设备信息" to 6),
                specials = listOf("电池优化白名单" to 6),
            ),
            app(
                "com.eg.android.AlipayGphone", "支付宝", 6L * 60_000, 8L * 1024 * 1024,
                perms = listOf("精确位置" to 12, "相机" to 10, "读取通讯录" to 10, "读取文件" to 5, "读取设备信息" to 6),
            ),
            app(
                "com.tencent.mm", "微信", 41L * 60_000, 52L * 1024 * 1024,
                perms = listOf("麦克风" to 12, "相机" to 10, "读取通讯录" to 10, "大致位置" to 6, "读取文件" to 5, "读取设备信息" to 6),
            ),
            app(
                "com.sankuai.meituan", "美团", 4L * 60_000, 20L * 1024 * 1024,
                perms = listOf("精确位置" to 12, "读取通讯录" to 10, "相机" to 10, "读取文件" to 5, "读取设备信息" to 6),
            ),
            app(
                "com.xingin.xhs", "小红书", 15L * 60_000, 88L * 1024 * 1024,
                perms = listOf("大致位置" to 6, "相机" to 10, "麦克风" to 12, "读取文件" to 5),
            ),
            app(
                "tv.danmaku.bili", "哔哩哔哩", 26L * 60_000, 210L * 1024 * 1024,
                perms = listOf("相机" to 10, "麦克风" to 12, "读取文件" to 5),
            ),
            app(
                "com.sohu.inputmethod.sogou", "搜狗输入法", 0L, 2L * 1024 * 1024,
                perms = listOf("读取通讯录" to 10, "麦克风" to 12, "读取文件" to 5),
                specials = listOf("通知使用权" to 15),
            ),
            app(
                "com.miui.dmregservice", "RegService", 0L, 0L, system = true,
                perms = listOf("读取设备信息" to 6, "联网" to 2),
                carrierHits = listOf(
                    CarrierHit(
                        carrierComponents.first { it.id == "cmcc-regservice" },
                        byPackage = true,
                        markers = emptyList(),
                    )
                ),
            ),
            app(
                "com.android.updater", "系统更新", 0L, 0L, system = true,
                perms = listOf("读取设备信息" to 6, "联网" to 2),
            ),
            app(
                "com.miui.gallery", "相册", 3L * 60_000, 0L, system = true,
                perms = listOf("读取文件" to 5),
            ),
        ).sortedByDescending { it.risk }

        val perms = apps.flatMap { a -> a.perms.map { p -> p to a.name } }
            .groupBy { it.first.name }
            .map { (name, list) ->
                val item = list.first().first
                // 和 Repo 一致：显示中文 label，name 只用于归类
                PermUsage(item.name, item.label, item.weight, list.map { it.second }.distinct().sorted())
            }
            .sortedByDescending { it.apps.size * it.weight }

        Snapshot(
            apps = apps,
            perms = perms,
            hasUsageAccess = true,
            totalUsage = 3L * 3600_000 + 12L * 60_000,
            totalNet = 980L * 1024 * 1024,
            score = RiskModel.overall(apps.map { it.risk }),
            history = demoHistory,
            generatedAt = 1_764_000_000_000L,
            carrierComponents = carrierComponents,
        )
    }

    private fun shot(light: Boolean = false, block: @androidx.compose.runtime.Composable () -> Unit) {
        paparazzi.snapshot {
            MingChaTheme(darkTheme = !light) {
                Box(Modifier.fillMaxSize().background(MC.Bg)) { block() }
            }
        }
    }

    private val demoNoAccess = demo.copy(
        hasUsageAccess = false,
        history = demoHistory.map { DayPoint(it.day, 0, 0) },
    )

    @Test
    fun homeNoAccess() = shot {
        HomeScreen(demoNoAccess, false, {}, {}, {}, {}, {})
    }

    @Test
    fun detailNoAccess() = shot {
        DetailScreen(demoNoAccess.apps.first(), emptyList(), false, {}, {})
    }

    @Test
    fun home() = shot {
        HomeScreen(demo, false, {}, {}, {}, {}, {})
    }

    @Test
    fun apps() = shot {
        AppsScreen(demo, false) {}
    }

    @Test
    fun detail() = shot {
        DetailScreen(demo.apps.first(), demoHistory, true, {}, {})
    }

    @Test
    fun detailCarrier() = shot {
        DetailScreen(
            demo.apps.first { it.pkg == "com.miui.dmregservice" },
            demoHistory,
            true,
            {},
            {},
        )
    }

    @Test
    fun carrier() = shot {
        CarrierScreen(demo) {}
    }

    @Test
    fun carrierLight() = shot(light = true) {
        CarrierScreen(demo) {}
    }

    @Test
    fun perms() = shot {
        PermsScreen(demo)
    }

    @Test
    fun about() = shot {
        AboutScreen(demo, "1.2.0")
    }

    @Test
    fun bottomBar() = shot {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.weight(1f))
            BottomBar(Dest.Clean) {}
        }
    }

    @Test
    fun cleanup() = shot {
        CleanupScreen(cleanupUi)
    }

    @Test
    fun cleanupLight() = shot(light = true) {
        CleanupScreen(cleanupUi)
    }

    /** Shizuku 未安装：卡片应显示「安装内置 Shizuku」，而不是浏览器链接。 */
    @Test
    fun cleanupInstallShizuku() = shot {
        CleanupScreen(
            cleanupUi.copy(
                privilege = CleanupPrivilege.NoShizuku,
                shizukuInstalled = false,
            )
        )
    }

    // 浅色主题：同一份数据、同一套布局，只换配色。用来盯对比度和漏改的深色硬编码。
    @Test
    fun homeLight() = shot(light = true) {
        HomeScreen(demo, false, {}, {}, {}, {}, {})
    }

    @Test
    fun detailLight() = shot(light = true) {
        DetailScreen(demo.apps.first(), demoHistory, true, {}, {})
    }

    @Test
    fun aboutLight() = shot(light = true) {
        AboutScreen(demo, "1.2.0")
    }

    // 分数拆解默认收起，截图时显式展开，才能回归到这部分
    @Test
    fun detailBreakdown() = shot {
        DetailScreen(demo.apps.first(), demoHistory, true, {}, {}, initialShowMath = true)
    }
}
