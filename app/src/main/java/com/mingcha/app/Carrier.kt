package com.mingcha.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** 一条公开出处的记录。url 留空表示只有文字记录（目前没有这种情况）。 */
data class CarrierSource(
    val title: String,
    val url: String,
    val date: String,
)

/** 已知组件的一条卸载 / 停用办法；命令是给用户看的，明察不执行。 */
data class CarrierRemoval(
    val label: String,
    val command: String,
    val restore: String,
)

/**
 * 一个已知的上报组件（运营商终端管理 / 系统反诈）。
 *
 * 放事实：包名、域名、IP、采集字段、触发条件和出处。
 * 加分类、下结论留给界面，数据层不替用户判断。
 */
data class CarrierComponent(
    val id: String,
    val vendor: String,
    val name: String,
    val summary: String,
    val packages: List<String>,
    val codePackages: List<String>,
    val domains: List<String>,
    val ips: List<String>,
    val collects: List<String>,
    val conditions: String,
    val frequency: String,
    val transport: String,
    val remoteControl: String,
    val notes: List<String>,
    val sources: List<CarrierSource>,
    /** 公开资料里记录过的卸载 / 停用办法，按机型分条。 */
    val removals: List<CarrierRemoval> = emptyList(),
    /** 卸载 / 停用要注意的事；没有可执行办法时也要在这里说清楚。 */
    val removalNotes: List<String> = emptyList(),
) {
    /** APK 里扫到的字符串是否属于这个组件（域名允许子域）。 */
    fun matchesMarker(marker: String): Boolean {
        val m = marker.lowercase(Locale.ROOT)
        return domains.any { m == it || m.endsWith(".$it") } ||
            codePackages.any { m == it } ||
            ips.any { m == it }
    }
}

/** 本机某个应用和某个组件的对应关系。 */
data class CarrierHit(
    val component: CarrierComponent,
    /** true = 包名命中；false = 只在 APK 里扫到相关字符串。 */
    val byPackage: Boolean,
    /** 扫到的字符串（域名 / 代码包 / IP），包名命中时可能为空。 */
    val markers: List<String>,
)

/** 一条可在「清理」页处理的已知遥测组件包。 */
data class CleanupEntry(
    val pkg: String,
    val vendor: String,
    val carrier: String,
    val name: String,
    /** TelemetryCleaner 是否标注已真机验证。 */
    val verified: Boolean,
    /** 纯 shell（UID 2000）会被系统拦截，仅 Root / Dhizuku 可处理。 */
    val elevated: Boolean,
    val note: String,
)

data class CarrierDataset(
    val version: Int,
    val updated: String,
    val licenseNote: String,
    val ipNote: String,
    val disclaimer: String,
    val entries: List<CarrierComponent>,
    /** 可清理的遥测组件包清单（「清理」页用）。 */
    val cleanup: List<CleanupEntry> = emptyList(),
)

/** 读取内置的 carrier-telemetry.json（资产，不联网）。 */
object CarrierTelemetry {
    private const val ASSET = "carrier-telemetry.json"

    @Volatile
    private var cached: CarrierDataset? = null

    fun load(ctx: Context): CarrierDataset =
        cached ?: synchronized(this) {
            cached ?: run {
                val json = ctx.applicationContext.assets.open(ASSET)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                parse(json).also { cached = it }
            }
        }

    fun parse(json: String): CarrierDataset {
        val root = JSONObject(json)
        val arr = root.optJSONArray("entries") ?: JSONArray()
        val entries = ArrayList<CarrierComponent>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            entries.add(
                CarrierComponent(
                    id = o.optString("id"),
                    vendor = o.optString("vendor"),
                    name = o.optString("name"),
                    summary = o.optString("summary"),
                    packages = o.optJSONArray("packages").strings(),
                    codePackages = o.optJSONArray("codePackages").strings(),
                    domains = o.optJSONArray("domains").strings(),
                    ips = o.optJSONArray("ips").strings(),
                    collects = o.optJSONArray("collects").strings(),
                    conditions = o.optString("conditions"),
                    frequency = o.optString("frequency"),
                    transport = o.optString("transport"),
                    remoteControl = o.optString("remoteControl"),
                    notes = o.optJSONArray("notes").strings(),
                    sources = o.optJSONArray("sources").objects().map { s ->
                        CarrierSource(
                            title = s.optString("title"),
                            url = s.optString("url"),
                            date = s.optString("date"),
                        )
                    },
                    removals = o.optJSONArray("removals").objects().map { r ->
                        CarrierRemoval(
                            label = r.optString("label"),
                            command = r.optString("command"),
                            restore = r.optString("restore"),
                        )
                    },
                    removalNotes = o.optJSONArray("removalNotes").strings(),
                )
            )
        }
        return CarrierDataset(
            version = root.optInt("version", 1),
            updated = root.optString("updated"),
            licenseNote = root.optString("licenseNote"),
            ipNote = root.optString("ipNote"),
            disclaimer = root.optString("disclaimer"),
            entries = entries,
            cleanup = root.optJSONArray("cleanup").objects().map { o ->
                CleanupEntry(
                    pkg = o.optString("package"),
                    vendor = o.optString("vendor"),
                    carrier = o.optString("carrier"),
                    name = o.optString("name"),
                    verified = o.optBoolean("verified", false),
                    elevated = o.optBoolean("elevated", false),
                    note = o.optString("note"),
                )
            },
        )
    }

    private fun JSONArray?.strings(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull {
            optString(it).takeIf { s -> s.isNotEmpty() }
        }
    }

    private fun JSONArray?.objects(): List<JSONObject> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optJSONObject(it) }
    }
}

/** 把已安装包名和 APK 扫描结果对到组件上。 */
object CarrierMatcher {
    fun installed(
        pkg: String,
        markers: List<String>,
        components: List<CarrierComponent>,
    ): List<CarrierHit> = components.mapNotNull { c ->
        val byPackage = pkg in c.packages
        val matched = markers.filter { c.matchesMarker(it) }
        if (!byPackage && matched.isEmpty()) null
        else CarrierHit(c, byPackage, matched)
    }
}
