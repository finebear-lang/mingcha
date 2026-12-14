package com.mingcha.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipFile

/**
 * APK 内的静态字符串扫描。
 *
 * 只读安装包，不执行它、不申请新权限。看的是 dex / 资源 / 小文本文件里的
 * 已知上报地址（域名、IP、代码包）；原生库 .so 和加密、混淆后的字符串扫不到。
 */
object CarrierScanner {
    private const val CHUNK = 1 shl 20
    private const val MAX_ENTRY = 64L * 1024 * 1024
    private val TEXT_SUFFIXES = listOf(".dex", ".xml", ".json", ".js", ".txt")

    /**
     * 要扫的字符串。去掉"有基域名时还单独扫子域名"的重复项：
     * a.fxltsbl.com 的文本里一定包含 fxltsbl.com。
     */
    fun markers(entries: List<CarrierComponent>): List<String> {
        val raw = entries.flatMap { it.domains + it.codePackages + it.ips }
            .filter { it.isNotBlank() }
            .map { it.lowercase(Locale.ROOT) }
            .distinct()
        return raw.filter { m ->
            raw.none { o -> o != m && o.length < m.length && m.endsWith(".$o") }
        }
    }

    fun scan(files: List<File>, markers: List<String>): List<String> {
        if (markers.isEmpty()) return emptyList()
        val lower = markers.map { it.lowercase(Locale.ROOT) }
        val needles8 = lower.map { it.toByteArray(Charsets.ISO_8859_1) }
        val needles16 = lower.map { m ->
            ByteArray(m.length * 2) { i -> if (i % 2 == 0) m[i / 2].code.toByte() else 0 }
        }
        val found = HashSet<Int>()

        for (file in files) {
            if (found.size == lower.size) break
            if (!file.isFile) continue
            try {
                ZipFile(file).use { zip ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements() && found.size < lower.size) {
                        val e = entries.nextElement()
                        if (e.isDirectory) continue
                        if (e.size <= 0 || e.size > MAX_ENTRY) continue
                        if (!wanted(e.name)) continue
                        try {
                            zip.getInputStream(e).use { input ->
                                search(input, needles8, needles16, found)
                            }
                        } catch (_: Exception) {
                            // 单个条目坏了不影响其他条目
                        }
                    }
                }
            } catch (_: Exception) {
                // 安装包损坏或不可读：当作没有命中
            }
        }
        return lower.filterIndexed { i, _ -> i in found }
    }

    private fun wanted(name: String): Boolean {
        val n = name.lowercase(Locale.ROOT)
        return n == "resources.arsc" || TEXT_SUFFIXES.any { n.endsWith(it) }
    }

    /**
     * 流式查找，不用把整个 dex 读进内存。块与块之间保留 maxNeedle-1 字节，
     * 避免命中被切在边界上。只把 ASCII 大写变小写（UTF-16LE 里的字母同样处理）。
     */
    private fun search(
        input: InputStream,
        needles8: List<ByteArray>,
        needles16: List<ByteArray>,
        found: MutableSet<Int>,
    ) {
        if (needles8.isEmpty()) return
        var maxLen = 0
        for (i in needles8.indices) {
            maxLen = maxOf(maxLen, needles8[i].size, needles16[i].size)
        }
        val buf = ByteArray(CHUNK)
        var carry = ByteArray(0)
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            for (i in 0 until n) {
                val b = buf[i].toInt() and 0xFF
                if (b in 65..90) buf[i] = (b + 32).toByte()
            }
            val data = if (carry.isEmpty()) {
                buf.copyOf(n)
            } else {
                ByteArray(carry.size + n).also {
                    System.arraycopy(carry, 0, it, 0, carry.size)
                    System.arraycopy(buf, 0, it, carry.size, n)
                }
            }
            for (i in needles8.indices) {
                if (i in found) continue
                if (contains(data, needles8[i]) || contains(data, needles16[i])) {
                    found.add(i)
                }
            }
            if (found.size == needles8.size) return
            val keep = minOf(maxLen - 1, data.size)
            carry = data.copyOfRange(data.size - keep, data.size)
        }
    }

    private fun contains(hay: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || needle.size > hay.size) return false
        val first = needle[0]
        val limit = hay.size - needle.size
        var i = 0
        while (i <= limit) {
            if (hay[i] == first) {
                var j = 1
                while (j < needle.size && hay[i + j] == needle[j]) j++
                if (j == needle.size) return true
            }
            i++
        }
        return false
    }
}

/** 一个 APK 的扫描结果；updated 变了就重扫。 */
private data class ScannedApk(val updated: Long, val markers: List<String>)

/**
 * 扫描结果的本机缓存（filesDir/carrier-scan.json）。
 *
 * 不联网，所以扫描放在下次刷新时继续。缓存按 lastUpdateTime 失效，
 * 卸载或升级应用后会重新扫。
 */
object CarrierScanStore {
    private const val FILE_NAME = "carrier-scan.json"
    private val lock = Any()
    private var dirPath: String? = null
    private var datasetVersion = -1
    private val entries = HashMap<String, ScannedApk>()

    fun cached(ctx: Context, version: Int, pkg: String, updated: Long): List<String>? =
        synchronized(lock) {
            ensure(ctx, version)
            val e = entries[pkg] ?: return null
            if (e.updated != updated) return null
            e.markers
        }

    fun put(ctx: Context, version: Int, pkg: String, updated: Long, markers: List<String>) {
        synchronized(lock) {
            ensure(ctx, version)
            entries[pkg] = ScannedApk(updated, markers)
        }
    }

    fun flush(ctx: Context, version: Int) {
        synchronized(lock) {
            ensure(ctx, version)
            val packages = JSONObject()
            entries.forEach { (pkg, e) ->
                packages.put(
                    pkg,
                    JSONObject().apply {
                        put("updated", e.updated)
                        put("markers", JSONArray(e.markers))
                    },
                )
            }
            val root = JSONObject().apply {
                put("dataset", version)
                put("packages", packages)
            }
            try {
                File(dirPath!!, FILE_NAME).writeText(root.toString())
            } catch (_: Exception) {
                // 写缓存失败不影响这次扫描结果（下次会重扫）
            }
        }
    }

    private fun ensure(ctx: Context, version: Int) {
        val dir = ctx.applicationContext.filesDir.absolutePath
        if (dirPath == dir && datasetVersion == version) return
        dirPath = dir
        datasetVersion = version
        entries.clear()
        val f = File(dir, FILE_NAME)
        if (!f.isFile) return
        try {
            val root = JSONObject(f.readText())
            if (root.optInt("dataset", -1) != version) return
            val packages = root.optJSONObject("packages") ?: return
            packages.keys().forEach { pkg ->
                val o = packages.optJSONObject(pkg) ?: return@forEach
                val arr = o.optJSONArray("markers")
                val markers = ArrayList<String>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i)
                        if (s.isNotEmpty()) markers.add(s)
                    }
                }
                entries[pkg] = ScannedApk(o.optLong("updated", Long.MIN_VALUE), markers)
            }
        } catch (_: Exception) {
            entries.clear()
        }
    }
}
