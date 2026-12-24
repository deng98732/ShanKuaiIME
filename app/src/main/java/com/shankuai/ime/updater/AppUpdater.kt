package com.shankuai.ime.updater

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.shankuai.ime.core.UpdateCheckResult
import com.shankuai.ime.core.UpdateChecker
import com.shankuai.ime.core.UpdateInfo
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Isolated updater module used ONLY from [com.shankuai.ime.MainActivity].
 * The InputMethodService never touches the network.
 */
class AppUpdater(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())

    data class InstalledVersion(val versionCode: Int, val versionName: String)

    fun getInstalledVersion(): InstalledVersion {
        return try {
            @Suppress("DEPRECATION")
            val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pi.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pi.versionCode
            }
            InstalledVersion(code, pi.versionName ?: "1.0.0")
        } catch (_: Throwable) {
            InstalledVersion(1, "1.0.0")
        }
    }

    fun checkForUpdate(
        versionJsonUrl: String = UpdateConfig.VERSION_JSON_URL,
        onResult: (UpdateCheckResult) -> Unit
    ) {
        if (!UpdateConfig.isConfigured() && versionJsonUrl == UpdateConfig.VERSION_JSON_URL) {
            mainHandler.post {
                onResult(
                    UpdateCheckResult.Error(
                        "尚未填写 GitHub 仓库地址，请在 UpdateConfig.kt 中替换 YOUR_GITHUB_USER / YOUR_REPO"
                    )
                )
            }
            return
        }
        val localCode = getInstalledVersion().versionCode
        Thread({
            val result = try {
                val json = fetchText(versionJsonUrl)
                UpdateChecker.evaluate(localCode, json)
            } catch (t: Throwable) {
                UpdateCheckResult.Error("检查更新失败：${t.message ?: "网络异常"}")
            }
            mainHandler.post { onResult(result) }
        }, "shankuai-update-check").start()
    }

    fun downloadAndVerify(
        info: UpdateInfo,
        onProgress: (percent: Int) -> Unit,
        onComplete: (Result<File>) -> Unit
    ) {
        Thread({
            val result = try {
                if (!UpdateChecker.isSafeDownloadUrl(info.downloadUrl)) {
                    throw IllegalArgumentException("不安全的下载地址")
                }
                val dir = File(context.cacheDir, UpdateConfig.UPDATES_DIR_NAME).apply {
                    if (!exists()) mkdirs()
                }
                // Clean old cached APKs
                dir.listFiles()?.forEach { old ->
                    if (old.isFile && old.name.endsWith(".apk")) old.delete()
                }

                val outFile = File(dir, "shankuai-ime-v${info.versionCode}.apk")
                val conn = openHttpsWithRedirects(info.downloadUrl)
                try {
                    val total = conn.contentLengthLong
                    val digest = MessageDigest.getInstance("SHA-256")
                    var downloaded = 0L
                    var lastPercent = -1

                    conn.inputStream.use { input ->
                        FileOutputStream(outFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                digest.update(buf, 0, read)
                                downloaded += read
                                if (total > 0) {
                                    val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                    if (pct != lastPercent) {
                                        lastPercent = pct
                                        mainHandler.post { onProgress(pct) }
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!UpdateChecker.isValidSha256(info.sha256, actualSha)) {
                        outFile.delete()
                        throw SecurityException("安装包校验失败（SHA-256 不匹配），已取消安装")
                    }
                    Result.success(outFile)
                } finally {
                    conn.disconnect()
                }
            } catch (t: Throwable) {
                Result.failure(t)
            }
            mainHandler.post { onComplete(result) }
        }, "shankuai-update-download").start()
    }

    /**
     * Returns true if install intent was launched, false if user must first grant
     * "Install unknown apps" permission in system settings.
     */
    fun launchInstaller(activity: Activity, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activity.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}")
            )
            activity.startActivity(permIntent)
            return false
        }
        val contentUri = ApkFileProvider.uriFor(activity, apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activity.startActivity(installIntent)
        return true
    }

    private fun fetchText(url: String): String {
        val conn = openHttpsWithRedirects(url)
        return try {
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun openHttpsWithRedirects(startUrl: String, maxRedirects: Int = 5): HttpURLConnection {
        var currentUrl = startUrl
        repeat(maxRedirects + 1) {
            if (!UpdateChecker.isSafeDownloadUrl(currentUrl)) {
                throw SecurityException("仅允许 HTTPS 更新链接")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "ShanKuaiIME-Updater/${getInstalledVersion().versionName}")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val next = conn.getHeaderField("Location")
                conn.disconnect()
                if (next.isNullOrBlank()) throw IllegalStateException("重定向地址为空")
                currentUrl = URL(URL(currentUrl), next).toString()
            } else if (code in 200..299) {
                return conn
            } else {
                conn.disconnect()
                throw IllegalStateException("服务器返回 HTTP $code")
            }
        }
        throw IllegalStateException("重定向次数过多")
    }
}
