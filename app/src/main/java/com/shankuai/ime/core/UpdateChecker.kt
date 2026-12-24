package com.shankuai.ime.core

/**
 * Metadata parsed from the hosted `version.json` file on Gitee Releases.
 */
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val downloadUrl: String,
    val changelog: String = "",
    val sha256: String = "",
    val forceUpdate: Boolean = false
)

sealed class UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult()
    data class UpToDate(val latestVersionName: String, val latestVersionCode: Int) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Pure Kotlin update checker and flat JSON parser.
 * Zero Android / third-party dependencies so it can be unit tested directly on the JVM.
 */
object UpdateChecker {

    private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")

    fun evaluate(localVersionCode: Int, rawJson: String): UpdateCheckResult {
        val info = parseVersionJson(rawJson)
            ?: return UpdateCheckResult.Error("更新信息格式无效，请检查 version.json")

        if (info.versionCode <= 0 || info.versionName.isBlank()) {
            return UpdateCheckResult.Error("更新信息缺少有效的版本号")
        }
        if (!isSafeDownloadUrl(info.downloadUrl)) {
            return UpdateCheckResult.Error("下载地址必须是有效的 HTTPS 链接")
        }
        if (info.sha256.isNotEmpty() && !SHA256_REGEX.matches(info.sha256)) {
            return UpdateCheckResult.Error("SHA-256 校验值格式无效")
        }

        return if (info.versionCode > localVersionCode) {
            UpdateCheckResult.Available(info)
        } else {
            UpdateCheckResult.UpToDate(info.versionName, info.versionCode)
        }
    }

    fun isSafeDownloadUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://") && trimmed.length > 10 && !trimmed.contains(" ")
    }

    fun isValidSha256(expected: String, actual: String): Boolean {
        if (expected.isBlank()) return true
        return expected.equals(actual.trim(), ignoreCase = true)
    }

    /**
     * Minimal safe parser for a flat JSON object (`version.json`).
     * Supports string (with escapes), integer, and boolean values.
     */
    fun parseVersionJson(raw: String): UpdateInfo? {
        val text = raw.trim().removePrefix("\uFEFF")
        if (!text.startsWith("{") || !text.endsWith("}")) return null

        val fields = HashMap<String, Any?>()
        var i = 1
        val n = text.length - 1 // exclude trailing '}'

        fun skipWs() {
            while (i < n && text[i].isWhitespace()) i++
        }

        fun readString(): String? {
            if (i >= n || text[i] != '"') return null
            i++ // skip opening quote
            val sb = StringBuilder()
            while (i < n) {
                val c = text[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= n) return null
                        when (val esc = text[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 > n) return null
                                val hex = text.substring(i, i + 4)
                                val code = hex.toIntOrNull(16) ?: return null
                                sb.append(code.toChar())
                                i += 4
                            }
                            else -> return null
                        }
                    }
                    else -> sb.append(c)
                }
            }
            return null
        }

        while (true) {
            skipWs()
            if (i >= n) break
            val key = readString() ?: return null
            skipWs()
            if (i >= n || text[i] != ':') return null
            i++ // skip ':'
            skipWs()
            if (i >= n) return null

            val value: Any? = when (text[i]) {
                '"' -> readString() ?: return null
                't' -> {
                    if (text.startsWith("true", i)) {
                        i += 4
                        true
                    } else return null
                }
                'f' -> {
                    if (text.startsWith("false", i)) {
                        i += 5
                        false
                    } else return null
                }
                'n' -> {
                    if (text.startsWith("null", i)) {
                        i += 4
                        null
                    } else return null
                }
                else -> {
                    val start = i
                    while (i < n && (text[i].isDigit() || text[i] == '-' || text[i] == '.')) i++
                    if (i == start) return null
                    val numStr = text.substring(start, i)
                    numStr.toIntOrNull() ?: return null
                }
            }
            fields[key] = value
            skipWs()
            if (i < n) {
                if (text[i] == ',') {
                    i++
                } else {
                    return null
                }
            }
        }

        val versionCode = (fields["versionCode"] as? Int) ?: return null
        val versionName = (fields["versionName"] as? String)?.trim() ?: return null
        val downloadUrl = (fields["downloadUrl"] as? String)?.trim() ?: return null
        val changelog = (fields["changelog"] as? String).orEmpty()
        val sha256 = (fields["sha256"] as? String)?.trim().orEmpty()
        val forceUpdate = (fields["forceUpdate"] as? Boolean) ?: false

        return UpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            downloadUrl = downloadUrl,
            changelog = changelog,
            sha256 = sha256,
            forceUpdate = forceUpdate
        )
    }
}
