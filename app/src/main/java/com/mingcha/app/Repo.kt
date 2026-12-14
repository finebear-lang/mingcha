package com.mingcha.app

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.net.ConnectivityManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.util.Log
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar

/**
 * 只读的数据层：把"系统里本来就有、但没人替你翻译"的事实收集起来。
 * 不申请 INTERNET 权限，因此这里的任何数据都不可能离开设备。
 */
object Repo {

    // 权限名 -> 中文名 / 风险权重
    private val PERM_META: Map<String, Pair<String, Int>> = mapOf(
        "android.permission.ACCESS_BACKGROUND_LOCATION" to ("后台位置" to 26),
        "android.permission.ACCESS_FINE_LOCATION" to ("精确位置" to 12),
        "android.permission.ACCESS_COARSE_LOCATION" to ("大致位置" to 6),
        "android.permission.CAMERA" to ("相机" to 10),
        "android.permission.RECORD_AUDIO" to ("麦克风" to 12),
        "android.permission.READ_CONTACTS" to ("读取通讯录" to 10),
        "android.permission.WRITE_CONTACTS" to ("修改通讯录" to 6),
        "android.permission.READ_SMS" to ("读取短信" to 18),
        "android.permission.RECEIVE_SMS" to ("接收短信" to 15),
        "android.permission.SEND_SMS" to ("发送短信" to 14),
        "android.permission.READ_CALL_LOG" to ("读取通话记录" to 14),
        "android.permission.WRITE_CALL_LOG" to ("修改通话记录" to 10),
        "android.permission.READ_PHONE_STATE" to ("读取设备信息" to 6),
        "android.permission.READ_PHONE_NUMBERS" to ("读取手机号" to 8),
        "android.permission.BODY_SENSORS" to ("身体传感器" to 10),
        "android.permission.ACTIVITY_RECOGNITION" to ("运动识别" to 6),
        "android.permission.READ_EXTERNAL_STORAGE" to ("读取文件" to 5),
        "android.permission.WRITE_EXTERNAL_STORAGE" to ("写入文件" to 4),
        "android.permission.MANAGE_EXTERNAL_STORAGE" to ("所有文件访问" to 20),
        "android.permission.READ_CALENDAR" to ("读取日历" to 6),
        "android.permission.WRITE_CALENDAR" to ("修改日历" to 4),
        "android.permission.ACCESS_MEDIA_LOCATION" to ("照片位置信息" to 6),
        "android.permission.READ_MEDIA_IMAGES" to ("读取图片" to 6),
        "android.permission.READ_MEDIA_VIDEO" to ("读取视频" to 6),
        "android.permission.READ_MEDIA_AUDIO" to ("读取音频" to 6),
        "android.permission.POST_NOTIFICATIONS" to ("发送通知" to 2),
        "android.permission.SYSTEM_ALERT_WINDOW" to ("悬浮窗" to 12),
        "android.permission.REQUEST_INSTALL_PACKAGES" to ("安装其他应用" to 9),
        "android.permission.REQUEST_DELETE_PACKAGES" to ("卸载其他应用" to 3),
        "android.permission.QUERY_ALL_PACKAGES" to ("查看全部应用" to 4),
        "android.permission.NEARBY_WIFI_DEVICES" to ("附近 Wi-Fi" to 8),
        "android.permission.BLUETOOTH_SCAN" to ("扫描蓝牙" to 5),
        "android.permission.BLUETOOTH_CONNECT" to ("连接蓝牙" to 5),
        "android.permission.BLUETOOTH" to ("蓝牙" to 4),
        "android.permission.BLUETOOTH_ADMIN" to ("管理蓝牙" to 4),
        "android.permission.GET_ACCOUNTS" to ("读取账户" to 6),
        "android.permission.USE_BIOMETRIC" to ("生物识别" to 4),
        "android.permission.BIND_ACCESSIBILITY_SERVICE" to ("无障碍服务" to 25),
        "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE" to ("通知使用权" to 15),
        "android.permission.BIND_DEVICE_ADMIN" to ("设备管理员" to 25),
        "android.permission.PACKAGE_USAGE_STATS" to ("使用情况访问" to 10),
        "android.permission.WRITE_SETTINGS" to ("修改系统设置" to 10),
        "android.permission.CHANGE_WIFI_STATE" to ("开关 Wi-Fi" to 2),
        "android.permission.FOREGROUND_SERVICE" to ("常驻前台" to 3),
        "android.permission.ACCESS_NETWORK_STATE" to ("查看网络状态" to 1),
        "android.permission.INTERNET" to ("联网" to 2),
    )

    /** 首次打开或跨天后回填的天数；系统通常能保留 7–14 天。 */
    private const val BACKFILL_DAYS = 14

    /** 历史库结构版本；改动计算口径时 +1，老数据会被丢弃并重新回填。 */
    private const val HISTORY_SCHEMA = 4

    private var storeRef: HistoryStore? = null

    private fun store(ctx: Context): HistoryStore =
        storeRef ?: HistoryStore(ctx).also { storeRef = it }

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences("mingcha", Context.MODE_PRIVATE)

    fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    // ---------------- 权限 ----------------

    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        return appOpMode(ops, AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) ==
            AppOpsManager.MODE_ALLOWED
    }

    private fun appOpMode(ops: AppOpsManager, op: String, uid: Int, pkg: String): Int = try {
        if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(op, uid, pkg)
        } else {
            legacyOpMode(ops, op, uid, pkg)
        }
    } catch (e: Exception) {
        AppOpsManager.MODE_DEFAULT
    }

    @Suppress("DEPRECATION")
    private fun legacyOpMode(ops: AppOpsManager, op: String, uid: Int, pkg: String): Int =
        ops.checkOpNoThrow(op, uid, pkg)

    private fun permItem(pm: PackageManager, name: String): PermItem? {
        PERM_META[name]?.let { (label, weight) ->
            return PermItem(name, label, weight, weight >= 10)
        }
        val info: PermissionInfo = try {
            pm.getPermissionInfo(name, 0)
        } catch (e: Exception) {
            return null
        }
        val base = info.protectionLevel and 0x0F
        if (base != PermissionInfo.PROTECTION_DANGEROUS) return null
        val label = try {
            info.loadLabel(pm).toString()
        } catch (e: Exception) {
            name.substringAfterLast('.')
        }
        return PermItem(name, label, 6, true)
    }

    // ---------------- 特殊能力 ----------------

    private fun accessibilityPackages(ctx: Context): Set<String> {
        val raw = try {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        } catch (e: Exception) {
            null
        } ?: return emptySet()
        return raw.split(':')
            .map { it.substringBefore('/') }
            .filter { it.isNotBlank() }
            .toSet()
    }

    private fun buildSpecials(
        ctx: Context,
        pkg: String,
        uid: Int,
        listeners: Set<String>,
        a11y: Set<String>,
        admins: Set<String>,
        overlay: Set<String>,
        power: PowerManager,
    ): List<SpecialItem> = buildList {
        if (pkg in a11y) add(SpecialItem("a11y", "无障碍服务", 25))
        if (pkg in admins) add(SpecialItem("admin", "设备管理员", 25))
        if (pkg in listeners) add(SpecialItem("listener", "通知使用权", 15))
        if (pkg in overlay) add(SpecialItem("overlay", "悬浮窗", 12))
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
        if (ops != null && appOpMode(ops, "android:get_usage_stats", uid, pkg) == AppOpsManager.MODE_ALLOWED) {
            add(SpecialItem("usage", "使用情况访问", 10))
        }
        val ignoring = try {
            power.isIgnoringBatteryOptimizations(pkg)
        } catch (e: Exception) {
            false
        }
        if (ignoring) add(SpecialItem("battery", "电池优化白名单", 6))
    }

    // ---------------- 使用与流量 ----------------

    /**
     * 今日用量从 usage 事件流现算：按包名 + Activity 配对 RESUMED/PAUSED。
     * 系统日桶要等落盘、可能滞后半小时以上，事件流是实时的，和系统设置里看到的一致。
     */
    private fun usageToday(ctx: Context, start: Long, end: Long): Map<String, Long> {
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()
        val out = HashMap<String, Long>()
        // 每个包只记一个"当前前台起点"：系统转场时可能先 RESUMED 新 Activity 再 PAUSED 旧的，
        // 按包去重比按 Activity 统计更稳，和系统设置里显示的时长一致。
        val running = HashMap<String, Long>()
        try {
            val events = usm.queryEvents(start, end) ?: return emptyMap()
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                val pkg = e.packageName ?: continue
                when (e.eventType) {
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> running[pkg] = e.timeStamp
                    UsageEvents.Event.MOVE_TO_BACKGROUND, UsageEvents.Event.ACTIVITY_STOPPED -> {
                        val began = running.remove(pkg) ?: continue
                        if (pkg == ctx.packageName) continue
                        out[pkg] = (out[pkg] ?: 0L) + (e.timeStamp - began).coerceAtLeast(0L)
                    }
                }
            }
            running.forEach { (pkg, began) ->
                if (pkg != ctx.packageName) {
                    out[pkg] = (out[pkg] ?: 0L) + (end - began).coerceAtLeast(0L)
                }
            }
        } catch (e: Exception) {
            Log.w("MingChaHistory", "queryEvents failed: ${e.javaClass.simpleName}: ${e.message}")
        }
        return out
    }

    private fun netToday(ctx: Context, start: Long, end: Long): Map<Int, Long> {
        val nsm = ctx.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager ?: return emptyMap()
        val out = HashMap<Int, Long>()
        for (type in intArrayOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)) {
            var stats: NetworkStats? = null
            try {
                stats = nsm.querySummary(type, null, start, end)
                val bucket = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    out[bucket.uid] = (out[bucket.uid] ?: 0L) + bucket.rxBytes + bucket.txBytes
                }
            } catch (e: Exception) {
                // 部分机型不允许无卡查询移动流量，忽略即可
            } finally {
                try {
                    stats?.close()
                } catch (e: Exception) {
                }
            }
        }
        return out
    }

    // ---------------- 主流程 ----------------

    // ---------------- 历史 ----------------

    /**
     * 从系统回填最近 14 天（同一天只做一次完整回填，之后每次只刷新今天）。
     * 系统统计保留多久由 ROM 决定，所以自己存一份，历史才不会随手丢掉。
     */
    private fun backfill(ctx: Context): List<DayPoint> {
        val h = store(ctx)
        val today = Days.key(System.currentTimeMillis())
        val schema = prefs(ctx).getInt("history_schema", 0)
        val schemaChanged = schema < HISTORY_SCHEMA
        if (schemaChanged) {
            // 统计口径变了：旧数据不可信，整表清空后重算
            h.clear()
            prefs(ctx).edit().putInt("history_schema", HISTORY_SCHEMA).apply()
        }
        val full = schemaChanged || prefs(ctx).getString("last_backfill_day", null) != today
        val keys = Days.lastN(if (full) BACKFILL_DAYS else 1)
        val keySet = keys.toHashSet()
        val now = System.currentTimeMillis()
        Log.d("MingChaHistory", "backfill days=${keys.size} full=$full")

        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        val nsm = ctx.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
        val pm = ctx.packageManager

        // 使用统计：一次查完整个区间，按每个桶自己的起始时间归日。
        // 不能按天分别查——部分 ROM 会把窗口相交的整桶都返回，导致同一天被算两遍。
        val usageByDay = HashMap<String, HashMap<String, Long>>()
        if (usm != null) {
            try {
                val rangeStart = Days.startOf(keys.first())
                usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, rangeStart, now)?.forEach { st ->
                    if (st.packageName == ctx.packageName) return@forEach
                    if (st.totalTimeInForeground <= 0) return@forEach
                    val day = Days.key(st.firstTimeStamp)
                    if (day !in keySet) return@forEach
                    val m = usageByDay.getOrPut(day) { HashMap() }
                    m[st.packageName] = (m[st.packageName] ?: 0L) + st.totalTimeInForeground
                }
            } catch (e: Exception) {
                Log.w("MingChaHistory", "queryUsageStats failed: ${e.javaClass.simpleName}: ${e.message}")
            }
        }

        // 流量：按天单独查。querySummary 在部分系统上会把整个区间聚成一个桶，
        // 按桶起始时间归日会全部堆到第一天，所以这里一天一次、直接归属当天。
        for (day in keys) {
            val dayStart = Days.startOf(day)
            val dayEnd = minOf(dayStart + 86_400_000L, now)
            if (dayEnd <= dayStart) continue

            val rows = HashMap<String, LongArray>()
            usageByDay[day]?.forEach { (pkg, ms) ->
                rows.getOrPut(pkg) { LongArray(3) }[0] = ms
            }

            if (nsm != null) {
                for (type in intArrayOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)) {
                    var stats: NetworkStats? = null
                    try {
                        stats = nsm.querySummary(type, null, dayStart, dayEnd)
                        val bucket = NetworkStats.Bucket()
                        val perUid = HashMap<Int, LongArray>()
                        while (stats.hasNextBucket()) {
                            stats.getNextBucket(bucket)
                            val acc = perUid.getOrPut(bucket.uid) { LongArray(2) }
                            acc[0] += bucket.rxBytes
                            acc[1] += bucket.txBytes
                        }
                        perUid.forEach { (uid, bytes) ->
                            val pkgs = try {
                                pm.getPackagesForUid(uid)?.filter { it != ctx.packageName }.orEmpty()
                            } catch (e: Exception) {
                                emptyList()
                            }
                            if (pkgs.isEmpty()) return@forEach
                            val n = pkgs.size
                            val shareRx = bytes[0] / n
                            val shareTx = bytes[1] / n
                            pkgs.forEachIndexed { i, pkg ->
                                val arr = rows.getOrPut(pkg) { LongArray(3) }
                                arr[1] += if (i == 0) bytes[0] - shareRx * (n - 1) else shareRx
                                arr[2] += if (i == 0) bytes[1] - shareTx * (n - 1) else shareTx
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("MingChaHistory", "querySummary type=$type day=$day: ${e.javaClass.simpleName}: ${e.message}")
                    } finally {
                        try {
                            stats?.close()
                        } catch (e: Exception) {
                        }
                    }
                }
            }

            h.merge(day, rows)
        }

        h.prune(Days.shift(today, -(HistoryStore.RETENTION_DAYS - 1)))
        prefs(ctx).edit().putString("last_backfill_day", today).apply()
        return h.totals(Days.lastN(14))
    }

    /** 某个应用最近 14 天的曲线。 */
    fun appSeries(ctx: Context, pkg: String): List<DayPoint> =
        store(ctx).series(pkg, Days.lastN(14))

    fun clearHistory(ctx: Context) {
        store(ctx).clear()
        prefs(ctx).edit().remove("last_backfill_day").apply()
    }

    fun load(ctx: Context): Snapshot {
        val pm = ctx.packageManager
        val now = System.currentTimeMillis()
        val start = startOfToday()
        val hasUsage = hasUsageAccess(ctx)
        val dataset = CarrierTelemetry.load(ctx)
        val carrierComponents = dataset.entries

        val pkgs = installedPackages(pm)

        val listeners: Set<String> = try {
            NotificationManagerCompat.getEnabledListenerPackages(ctx)
        } catch (e: Exception) {
            emptySet()
        }
        val a11y = accessibilityPackages(ctx)
        val admins: Set<String> = try {
            val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            dpm.activeAdmins?.map { it.packageName }?.toSet() ?: emptySet()
        } catch (e: Exception) {
            emptySet()
        }
        val overlay: Set<String> = try {
            @Suppress("DEPRECATION")
            pm.getPackagesHoldingPermissions(arrayOf("android.permission.SYSTEM_ALERT_WINDOW"), 0)
                .map { it.packageName }
                .toSet()
        } catch (e: Exception) {
            emptySet()
        }
        val power = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager

        val usage = if (hasUsage) usageToday(ctx, start, now) else emptyMap()
        val netByUid = if (hasUsage) netToday(ctx, start, now) else emptyMap()
        val history = if (hasUsage) {
            backfill(ctx)
            // 事件流算出来的今日数据更及时，合并进当天那一行（MAX 只增不减）
            if (usage.isNotEmpty()) {
                val todayKey = Days.key(now)
                val rows = HashMap<String, LongArray>()
                usage.forEach { (pkg, ms) ->
                    rows.getOrPut(pkg) { LongArray(3) }[0] = ms
                }
                store(ctx).merge(todayKey, rows)
            }
            store(ctx).totals(Days.lastN(14))
        } else {
            store(ctx).totals(Days.lastN(14))
        }

        val entries = ArrayList<AppEntry>(pkgs.size)
        var carrierPending = 0
        for (pi in pkgs) {
            val ai = pi.applicationInfo ?: continue
            val pkg = pi.packageName
            if (pkg == ctx.packageName) continue

            val system = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val label = try {
                ai.loadLabel(pm).toString()
            } catch (e: Exception) {
                pkg
            }

            val perms = buildList {
                pi.requestedPermissions?.forEach { name ->
                    permItem(pm, name)?.let { add(it) }
                }
            }
                .distinctBy { it.name }
                .sortedWith(compareByDescending<PermItem> { it.weight }.thenBy { it.label })

            val specials = buildSpecials(ctx, pkg, ai.uid, listeners, a11y, admins, overlay, power)

            // 包名命中的组件不用再扫 APK；其余应用看缓存，没有缓存就排进后台扫描队列。
            val byPackage = carrierComponents.filter { pkg in it.packages }
            val scannedMarkers = if (byPackage.isEmpty()) {
                CarrierScanStore.cached(ctx, dataset.version, pkg, pi.lastUpdateTime)
            } else {
                null
            }
            val carrierScanPending = byPackage.isEmpty() && scannedMarkers == null
            if (carrierScanPending) carrierPending++
            val carrierHits = CarrierMatcher.installed(pkg, scannedMarkers.orEmpty(), carrierComponents)

            // 算分只在 RiskModel 里做：详情页要把同一套拆分原样展示出来解释分数。
            val risk = RiskModel.score(
                RiskModel.raw(perms, specials, system, RiskModel.carrierPart(carrierHits))
            )

            val size = try {
                File(ai.sourceDir).length()
            } catch (e: Exception) {
                0L
            }

            entries.add(
                AppEntry(
                    pkg = pkg,
                    name = label,
                    uid = ai.uid,
                    system = system,
                    versionName = pi.versionName ?: "—",
                    targetSdk = ai.targetSdkVersion,
                    firstInstall = pi.firstInstallTime,
                    lastUpdate = pi.lastUpdateTime,
                    installer = installerOf(pm, pkg),
                    apkBytes = size,
                    perms = perms,
                    specials = specials,
                    risk = risk,
                    usedToday = usage[pkg] ?: 0L,
                    netToday = netByUid[ai.uid] ?: 0L,
                    carrierHits = carrierHits,
                    carrierScanPending = carrierScanPending,
                )
            )
        }

        entries.sortWith(
            compareByDescending<AppEntry> { it.risk }
                .thenByDescending { it.usedToday }
                .thenBy { it.name }
        )

        val permIndex = entries
            .flatMap { app -> app.perms.map { p -> p to app.name } }
            .groupBy { it.first.name }
            .map { (_, list) ->
                val item = list.first().first
                PermUsage(
                    name = item.name,
                    label = item.label,
                    weight = item.weight,
                    apps = list.map { it.second }.distinct().sorted(),
                )
            }
            .sortedWith(
                compareByDescending<PermUsage> { it.apps.size * it.weight }
                    .thenByDescending { it.apps.size }
            )

        val score = RiskModel.overall(entries.map { it.risk })

        return Snapshot(
            apps = entries,
            perms = permIndex,
            hasUsageAccess = hasUsage,
            totalUsage = usage.values.sum(),
            totalNet = netByUid.values.sum(),
            score = score,
            history = history,
            generatedAt = now,
            carrierPending = carrierPending,
            carrierComponents = carrierComponents,
        )
    }

    /** 已安装包列表：应用清单和后台扫描共用同一份取法。 */
    private fun installedPackages(pm: PackageManager): List<PackageInfo> =
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                pm.getInstalledPackages(
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } catch (e: Exception) {
                emptyList()
            }
        } else {
            @Suppress("DEPRECATION")
            try {
                pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            } catch (e: Exception) {
                emptyList()
            }
        }

    /**
     * 扫描一批 APK 里的已知上报地址，结果写本机缓存。
     * 由界面在 IO 线程按批调用，每批扫完刷新一次；返回本批扫了几个。
     */
    fun scanCarrierBatch(ctx: Context, limit: Int = 16): Int {
        val dataset = CarrierTelemetry.load(ctx)
        val markers = CarrierScanner.markers(dataset.entries)
        if (markers.isEmpty()) return 0
        val pm = ctx.packageManager
        val packages = installedPackages(pm)
        var scanned = 0
        for (pi in packages) {
            val ai = pi.applicationInfo ?: continue
            val pkg = pi.packageName
            if (pkg == ctx.packageName) continue
            if (dataset.entries.any { pkg in it.packages }) continue
            if (CarrierScanStore.cached(ctx, dataset.version, pkg, pi.lastUpdateTime) != null) continue

            val files = buildList {
                ai.sourceDir?.let { add(File(it)) }
                ai.splitSourceDirs?.forEach { add(File(it)) }
            }.filter { it.isFile }
            val found = try {
                CarrierScanner.scan(files, markers)
            } catch (e: Exception) {
                emptyList()
            }
            CarrierScanStore.put(ctx, dataset.version, pkg, pi.lastUpdateTime, found)
            scanned++
            if (scanned >= limit) break
        }
        if (scanned > 0) CarrierScanStore.flush(ctx, dataset.version)
        return scanned
    }

    @Suppress("DEPRECATION")
    private fun installerOf(pm: PackageManager, pkg: String): String? = try {
        if (Build.VERSION.SDK_INT >= 30) {
            pm.getInstallSourceInfo(pkg).installingPackageName
        } else {
            pm.getInstallerPackageName(pkg)
        }
    } catch (e: Exception) {
        null
    }

    // ---------------- 导出 ----------------

    fun exportJson(snap: Snapshot): String {
        val root = JSONObject()
        root.put("app", "明察 MingCha")
        root.put("generatedAt", snap.generatedAt)
        root.put("score", snap.score)
        val arr = JSONArray()
        for (a in snap.apps) {
            arr.put(
                JSONObject().apply {
                    put("package", a.pkg)
                    put("name", a.name)
                    put("risk", a.risk)
                    put("system", a.system)
                    put("usedTodayMs", a.usedToday)
                    put("netTodayBytes", a.netToday)
                    put("permissions", JSONArray(a.perms.map { it.label }))
                    put("specials", JSONArray(a.specials.map { it.label }))
                    put("apkScanPending", a.carrierScanPending)
                    put(
                        "carrier",
                        JSONArray(a.carrierHits.map { hit ->
                            JSONObject().apply {
                                put("vendor", hit.component.vendor)
                                put("component", hit.component.name)
                                put("byPackage", hit.byPackage)
                                put("markers", JSONArray(hit.markers))
                            }
                        })
                    )
                }
            )
        }
        root.put("apps", arr)
        return root.toString(2)
    }
}
