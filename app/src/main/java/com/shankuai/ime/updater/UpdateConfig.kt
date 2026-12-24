package com.shankuai.ime.updater

/**
 * Single source of truth for GitHub update hosting.
 *
 * Replace `YOUR_GITHUB_USER` and `YOUR_REPO` with your real GitHub username and repo name,
 * then upload `version.json` to the repository root (`main` branch).
 *
 * Example:
 * https://raw.githubusercontent.com/zhangsan/ShanKuaiIME/main/version.json
 */
object UpdateConfig {
    const val VERSION_JSON_URL =
        "https://raw.githubusercontent.com/deng98732/ShanKuaiIME/main/version.json"

    const val FILE_PROVIDER_AUTHORITY_SUFFIX = ".apkprovider"
    const val UPDATES_DIR_NAME = "updates"

    fun isConfigured(): Boolean {
        return VERSION_JSON_URL.startsWith("https://") &&
            !VERSION_JSON_URL.contains("YOUR_GITHUB_USER") &&
            !VERSION_JSON_URL.contains("YOUR_REPO")
    }
}
