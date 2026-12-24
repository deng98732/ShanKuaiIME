package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    private val validSha = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

    @Test
    fun parseVersionJson_handlesEscapesAndOptionalFields() {
        val raw = """
            {
              "versionCode": 3,
              "versionName": "1.2.0",
              "downloadUrl": "https://gitee.com/demo/ShanKuaiIME/releases/download/v1.2.0/app.apk",
              "changelog": "1. 修复问题\n2. 新增\"更新\"功能",
              "sha256": "$validSha",
              "forceUpdate": true
            }
        """.trimIndent()

        val info = UpdateChecker.parseVersionJson(raw)
        assertNotNull(info)
        assertEquals(3, info!!.versionCode)
        assertEquals("1.2.0", info.versionName)
        assertEquals("1. 修复问题\n2. 新增\"更新\"功能", info.changelog)
        assertEquals(validSha, info.sha256)
        assertTrue(info.forceUpdate)
    }

    @Test
    fun parseVersionJson_rejectsMalformedInput() {
        assertNull(UpdateChecker.parseVersionJson(""))
        assertNull(UpdateChecker.parseVersionJson("[]"))
        assertNull(UpdateChecker.parseVersionJson("""{"versionName":"1.0.0"}"""))
        assertNull(UpdateChecker.parseVersionJson("""{"versionCode":"abc","versionName":"1.0","downloadUrl":"https://a.com/x.apk"}"""))
    }

    @Test
    fun evaluate_detectsNewVersionAvailable() {
        val json = """
            {
              "versionCode": 5,
              "versionName": "1.5.0",
              "downloadUrl": "https://gitee.com/demo/ShanKuaiIME/releases/download/v1.5.0/app.apk",
              "sha256": "$validSha"
            }
        """.trimIndent()

        val res = UpdateChecker.evaluate(localVersionCode = 2, rawJson = json)
        assertTrue(res is UpdateCheckResult.Available)
        assertEquals(5, (res as UpdateCheckResult.Available).info.versionCode)
    }

    @Test
    fun evaluate_detectsUpToDate() {
        val json = """
            {
              "versionCode": 2,
              "versionName": "1.1.0",
              "downloadUrl": "https://gitee.com/demo/ShanKuaiIME/releases/download/v1.1.0/app.apk"
            }
        """.trimIndent()

        val res = UpdateChecker.evaluate(localVersionCode = 2, rawJson = json)
        assertTrue(res is UpdateCheckResult.UpToDate)
    }

    @Test
    fun evaluate_rejectsInsecureHttpDownloadUrl() {
        val json = """
            {
              "versionCode": 5,
              "versionName": "1.5.0",
              "downloadUrl": "http://gitee.com/demo/ShanKuaiIME/releases/download/v1.5.0/app.apk"
            }
        """.trimIndent()

        val res = UpdateChecker.evaluate(localVersionCode = 2, rawJson = json)
        assertTrue(res is UpdateCheckResult.Error)
    }

    @Test
    fun evaluate_rejectsInvalidSha256() {
        val json = """
            {
              "versionCode": 5,
              "versionName": "1.5.0",
              "downloadUrl": "https://gitee.com/demo/ShanKuaiIME/releases/download/v1.5.0/app.apk",
              "sha256": "not-a-valid-sha"
            }
        """.trimIndent()

        val res = UpdateChecker.evaluate(localVersionCode = 2, rawJson = json)
        assertTrue(res is UpdateCheckResult.Error)
    }

    @Test
    fun sha256Comparison_isCaseInsensitiveAndOptional() {
        assertTrue(UpdateChecker.isValidSha256("", "anything"))
        assertTrue(UpdateChecker.isValidSha256(validSha.uppercase(), validSha.lowercase()))
        assertFalse(UpdateChecker.isValidSha256(validSha, "deadbeef"))
    }
}
