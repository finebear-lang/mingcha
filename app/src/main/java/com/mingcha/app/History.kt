package com.mingcha.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 一天的全机汇总，或某一天某个应用的数值。 */
data class DayPoint(val day: String, val usage: Long, val net: Long)

/** 日期键工具：一律用本地时区的 yyyy-MM-dd。 */
object Days {
    private const val PATTERN = "yyyy-MM-dd"

    fun key(millis: Long): String =
        SimpleDateFormat(PATTERN, Locale.US).format(Date(millis))

    fun startOf(dayKey: String): Long =
        SimpleDateFormat(PATTERN, Locale.US).parse(dayKey)?.time ?: 0L

    /** 最近 n 天，从旧到新，最后一个是今天。 */
    fun lastN(n: Int, now: Long = System.currentTimeMillis()): List<String> {
        val out = ArrayList<String>(n)
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOf(key(now))
        repeat(n) {
            out.add(key(cal.timeInMillis))
            cal.add(Calendar.DAY_OF_MONTH, -1)
        }
        out.reverse()
        return out
    }

    fun shift(dayKey: String, days: Int): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOf(dayKey)
        cal.add(Calendar.DAY_OF_MONTH, days)
        return key(cal.timeInMillis)
    }
}

/**
 * 本地日聚合存储：每行 = 某天 / 某个应用的前台毫秒数与收发字节。
 *
 * 只存聚合值，不存任何事件、页面或内容。默认保留 90 天，超期自动修剪，
 * 用户也可以在「关于」里一键清空。
 */
class HistoryStore(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE daily(
                day TEXT NOT NULL,
                pkg TEXT NOT NULL,
                fg_ms INTEGER NOT NULL DEFAULT 0,
                rx INTEGER NOT NULL DEFAULT 0,
                tx INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(day, pkg)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_daily_pkg ON daily(pkg, day)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS daily")
        onCreate(db)
    }

    /**
     * 写入一天的聚合值。用 MAX 合并，保证：
     * 系统历史被清掉时不会把已有数据覆盖成 0；当天数据持续增长时取最新。
     */
    fun merge(day: String, rows: Map<String, LongArray>) {
        if (rows.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for ((pkg, v) in rows) {
                val fg = v[0]
                val rx = v[1]
                val tx = v[2]
                db.execSQL(
                    "INSERT OR IGNORE INTO daily(day, pkg, fg_ms, rx, tx) VALUES(?,?,?,?,?)",
                    arrayOf<Any>(day, pkg, fg, rx, tx)
                )
                db.execSQL(
                    "UPDATE daily SET fg_ms = MAX(fg_ms, ?), rx = MAX(rx, ?), tx = MAX(tx, ?) " +
                        "WHERE day = ? AND pkg = ?",
                    arrayOf<Any>(fg, rx, tx, day, pkg)
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** 全机每天的合计，缺失的天补 0。 */
    fun totals(days: List<String>): List<DayPoint> {
        val found = HashMap<String, LongArray>()
        if (days.isEmpty()) return emptyList()
        val placeholders = days.joinToString(",") { "?" }
        readableDatabase.rawQuery(
            "SELECT day, SUM(fg_ms), SUM(rx + tx) FROM daily WHERE day IN ($placeholders) GROUP BY day",
            days.toTypedArray()
        ).use { c ->
            while (c.moveToNext()) {
                found[c.getString(0)] = longArrayOf(c.getLong(1), c.getLong(2))
            }
        }
        return days.map { d ->
            val v = found[d]
            DayPoint(d, v?.get(0) ?: 0L, v?.get(1) ?: 0L)
        }
    }

    /** 某个应用每天的数值，缺失的天补 0。 */
    fun series(pkg: String, days: List<String>): List<DayPoint> {
        val found = HashMap<String, LongArray>()
        if (days.isEmpty()) return emptyList()
        val placeholders = days.joinToString(",") { "?" }
        val args = arrayOf(pkg) + days.toTypedArray()
        readableDatabase.rawQuery(
            "SELECT day, fg_ms, rx + tx FROM daily WHERE pkg = ? AND day IN ($placeholders)",
            args
        ).use { c ->
            while (c.moveToNext()) {
                found[c.getString(0)] = longArrayOf(c.getLong(1), c.getLong(2))
            }
        }
        return days.map { d ->
            val v = found[d]
            DayPoint(d, v?.get(0) ?: 0L, v?.get(1) ?: 0L)
        }
    }

    fun prune(beforeDay: String) {
        writableDatabase.delete("daily", "day < ?", arrayOf(beforeDay))
    }

    fun clear() {
        writableDatabase.delete("daily", null, null)
    }

    fun clearDay(day: String) {
        writableDatabase.delete("daily", "day = ?", arrayOf(day))
    }

    companion object {
        const val DB_NAME = "mingcha_history.db"

        /** 保留天数：够看季度趋势，又不至于让库无限长大。 */
        const val RETENTION_DAYS = 90
    }
}
