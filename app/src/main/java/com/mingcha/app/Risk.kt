package com.mingcha.app

import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * 风险分的唯一实现。
 *
 * 分两处用到：Repo 扫完应用时算分，详情页解释「这笔分怎么来的」时复算拆分。
 * 放在一起是为了让展示和计算不可能对不上——改了这里，两边一起变。
 */
object RiskModel {

    /** 权限名 -> 类别。同类权限不直接相加，避免「权限多就分高」。 */
    fun categoryOf(name: String): String = when (name) {
        "android.permission.ACCESS_BACKGROUND_LOCATION",
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.ACCESS_COARSE_LOCATION",
        "android.permission.ACCESS_MEDIA_LOCATION" -> "location"

        "android.permission.CAMERA",
        "android.permission.RECORD_AUDIO" -> "camera_mic"

        "android.permission.READ_CONTACTS",
        "android.permission.WRITE_CONTACTS",
        "android.permission.GET_ACCOUNTS" -> "contacts"

        "android.permission.READ_SMS",
        "android.permission.RECEIVE_SMS",
        "android.permission.SEND_SMS",
        "android.permission.READ_CALL_LOG",
        "android.permission.WRITE_CALL_LOG",
        "android.permission.READ_PHONE_STATE",
        "android.permission.READ_PHONE_NUMBERS" -> "messages"

        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.MANAGE_EXTERNAL_STORAGE",
        "android.permission.READ_MEDIA_IMAGES",
        "android.permission.READ_MEDIA_VIDEO",
        "android.permission.READ_MEDIA_AUDIO",
        "android.permission.READ_CALENDAR",
        "android.permission.WRITE_CALENDAR" -> "files"

        "android.permission.WRITE_SETTINGS",
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "android.permission.REQUEST_DELETE_PACKAGES",
        "android.permission.QUERY_ALL_PACKAGES",
        "android.permission.PACKAGE_USAGE_STATS",
        "android.permission.POST_NOTIFICATIONS" -> "system"

        "android.permission.BODY_SENSORS",
        "android.permission.ACTIVITY_RECOGNITION" -> "sensors"

        "android.permission.NEARBY_WIFI_DEVICES",
        "android.permission.BLUETOOTH_SCAN",
        "android.permission.BLUETOOTH_CONNECT",
        "android.permission.BLUETOOTH",
        "android.permission.BLUETOOTH_ADMIN",
        "android.permission.INTERNET",
        "android.permission.ACCESS_NETWORK_STATE",
        "android.permission.CHANGE_WIFI_STATE",
        "android.permission.FOREGROUND_SERVICE" -> "network"

        else -> "other"
    }

    /** 类别在解释区里显示的名字。 */
    fun categoryLabel(category: String): String = when (category) {
        "location" -> "位置"
        "camera_mic" -> "相机与麦克风"
        "contacts" -> "通讯录"
        "messages" -> "短信与通话"
        "files" -> "文件与媒体"
        "system" -> "系统设置与悬浮窗"
        "sensors" -> "身体数据"
        "network" -> "网络与蓝牙"
        else -> "其他权限"
    }

    /** 同一类里取最重的一条，其余按 30% 计入。 */
    private fun groupPoints(group: List<PermItem>): Double {
        val weights = group.map { it.weight }.sortedDescending()
        return weights.first() + weights.drop(1).sum() * 0.3
    }

    /** 包名命中已知上报组件时的加分，和「无障碍服务」同档：都是确定的身份。 */
    const val CARRIER_PACKAGE_POINTS = 25.0

    /** 只在 APK 里扫到已知地址时的加分，低于包名命中。 */
    const val CARRIER_MARKER_POINTS = 8.0

    /**
     * 拆开后的每一项得分。权限按类别归并，特殊能力逐项列出（它们本来就不在权限弹窗里，
     * 合并反而说不清是哪一项）。上报组件单独一项，口径只在 carrierPart 里定义。
     */
    fun parts(
        perms: List<PermItem>,
        specials: List<SpecialItem>,
        carrier: RiskPart? = null,
    ): List<RiskPart> {
        val byCategory = perms.groupBy { categoryOf(it.name) }
        val permParts = byCategory.map { (category, group) ->
            val sorted = group.sortedByDescending { it.weight }
            val top = sorted.first()
            val rest = sorted.drop(1)
            RiskPart(
                label = categoryLabel(category),
                points = groupPoints(group),
                detail = if (rest.isEmpty()) {
                    "${top.label} ${top.weight}"
                } else {
                    "${top.label} ${top.weight} + ${rest.size} 项 ×30%"
                },
            )
        }
        val specialParts = specials.map {
            RiskPart(label = it.label, points = it.weight.toDouble(), detail = "特殊能力")
        }
        val carrierParts = listOfNotNull(carrier)
        return (permParts + specialParts + carrierParts).sortedByDescending { it.points }
    }

    /** 上报组件得分：包名命中 25；只在 APK 内扫到地址 8。 */
    fun carrierPart(hits: List<CarrierHit>): RiskPart? {
        if (hits.isEmpty()) return null
        if (hits.any { it.byPackage }) {
            return RiskPart("上报组件", CARRIER_PACKAGE_POINTS, "包名命中")
        }
        val markers = hits.flatMap { it.markers }.distinct()
        return RiskPart("上报地址痕迹", CARRIER_MARKER_POINTS, "APK 内含 ${markers.size} 个已知地址")
    }

    /** 原始分：各类得分相加；系统应用整体 ×0.85（系统预装没得选）。 */
    fun raw(
        perms: List<PermItem>,
        specials: List<SpecialItem>,
        system: Boolean,
        carrier: RiskPart? = null,
    ): Double {
        val sum = parts(perms, specials, carrier).sumOf { it.points }
        return if (system) sum * 0.85 else sum
    }

    /** 饱和曲线：避免「权限多就必然 100 分」，上限 97。 */
    fun score(raw: Double): Int = (100.0 * (1.0 - exp(-raw / 80.0))).roundToInt().coerceIn(0, 97)

    /** 隐私体检分：100 − 平均风险 × 1.1，钳制在 15–97。 */
    fun overall(risks: List<Int>): Int {
        if (risks.isEmpty()) return 100
        return (100 - risks.sum().toDouble() * 1.1 / risks.size)
            .roundToInt()
            .coerceIn(15, 97)
    }
}

/** 解释区的一行：哪一类、得了多少分、为什么。 */
data class RiskPart(
    val label: String,
    val points: Double,
    val detail: String,
)

/** 0.1 位小数，去掉多余的 .0，让「26」而不是「26.0」。 */
fun formatPoints(points: Double): String {
    val rounded = (points * 10).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString()
    else String.format(java.util.Locale.US, "%.1f", rounded)
}
