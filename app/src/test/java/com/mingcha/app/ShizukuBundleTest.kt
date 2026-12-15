package com.mingcha.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** 内置 Shizuku 安装包的版本、体积和校验和守门。 */
class ShizukuBundleTest {

    private val apk = File("src/main/assets/${ShizukuBundle.ASSET}")

    @Test
    fun `内置 Shizuku APK 就是指定的 v13_6_0`() {
        assertTrue("缺少内置 Shizuku APK：${apk.path}", apk.isFile)
        assertEquals(ShizukuBundle.SIZE, apk.length())
        val digest = MessageDigest.getInstance("SHA-256").digest(apk.readBytes())
        assertEquals(
            ShizukuBundle.SHA256,
            digest.joinToString("") { "%02x".format(it) },
        )
        assertEquals("13.6.0", ShizukuBundle.VERSION)
    }
}
