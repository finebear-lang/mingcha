package com.mingcha.app

/** 一条被申请的敏感权限。weight 是该权限在风险模型里的权重。 */
data class PermItem(
    val name: String,
    val label: String,
    val weight: Int,
    val dangerous: Boolean,
)

/** 不写在清单里、但实际能"看着你"的能力：无障碍、通知使用权、设备管理员等。 */
data class SpecialItem(
    val key: String,
    val label: String,
    val weight: Int,
)

data class AppEntry(
    val pkg: String,
    val name: String,
    val uid: Int,
    val system: Boolean,
    val versionName: String,
    val targetSdk: Int,
    val firstInstall: Long,
    val lastUpdate: Long,
    val installer: String?,
    val apkBytes: Long,
    val perms: List<PermItem>,
    val specials: List<SpecialItem>,
    val risk: Int,
    val usedToday: Long,
    val netToday: Long,
    /** 命中的已知上报组件：包名命中，或 APK 内扫到相关域名 / 代码包。 */
    val carrierHits: List<CarrierHit> = emptyList(),
    /** APK 内容还没扫完（没有缓存）。 */
    val carrierScanPending: Boolean = false,
) {
    val level: RiskLevel
        get() = when {
            risk >= 60 -> RiskLevel.HIGH
            risk >= 30 -> RiskLevel.MID
            else -> RiskLevel.LOW
        }

    /** 列表里用的短标记。 */
    val carrierBadge: String?
        get() = when {
            carrierHits.any { it.byPackage } -> "上报组件"
            carrierHits.isNotEmpty() -> "上报地址痕迹"
            else -> null
        }

    /** 详情页解释用：risk 拆成各项来源。算法与 Repo 共用 RiskModel，不会各算各的。 */
    val riskParts: List<RiskPart> get() = RiskModel.parts(perms, specials, RiskModel.carrierPart(carrierHits))

    /** 折扣前的原始分。 */
    val riskRawSum: Double get() = riskParts.sumOf { it.points }

    /** 打完系统应用折扣后的原始分，喂给饱和曲线的那一个。 */
    val riskRaw: Double get() = RiskModel.raw(perms, specials, system, RiskModel.carrierPart(carrierHits))
}

enum class RiskLevel(val label: String) { HIGH("高"), MID("中"), LOW("低") }

/** 同一条权限，被哪些应用要走了。 */
data class PermUsage(
    val name: String,
    val label: String,
    val weight: Int,
    val apps: List<String>,
)

data class Snapshot(
    val apps: List<AppEntry>,
    val perms: List<PermUsage>,
    val hasUsageAccess: Boolean,
    val totalUsage: Long,
    val totalNet: Long,
    val score: Int,
    val history: List<DayPoint>,
    val generatedAt: Long,
    /** 还没有 APK 扫描结果的应用数；0 表示扫完了。 */
    val carrierPending: Int = 0,
    /** 内置的上报组件事实表；新专栏用它展示「已发现 / 未发现」。 */
    val carrierComponents: List<CarrierComponent> = emptyList(),
) {
    val highRisk: Int get() = apps.count { it.risk >= 60 }
}
