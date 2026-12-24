package com.shankuai.ime.updater

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Minimal, hardened read-only ContentProvider for sharing downloaded update APKs
 * with Android's system package installer without pulling in AndroidX dependencies.
 *
 * Security:
 * - Only serves `.apk` files strictly inside `context.cacheDir/updates/`.
 * - Verifies canonical paths to prevent path traversal.
 * - Read-only (`openFile` rejects write modes).
 */
class ApkFileProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") {
            throw SecurityException("ApkFileProvider is read-only")
        }
        val ctx = context ?: throw FileNotFoundException("Context unavailable")
        val fileName = uri.lastPathSegment
            ?: throw FileNotFoundException("Missing file name")
        if (!fileName.endsWith(".apk") || fileName.contains("..") || fileName.contains("/")) {
            throw SecurityException("Invalid APK filename: $fileName")
        }
        val updatesDir = File(ctx.cacheDir, UpdateConfig.UPDATES_DIR_NAME).canonicalFile
        val targetFile = File(updatesDir, fileName).canonicalFile
        if (!targetFile.path.startsWith(updatesDir.path + File.separator) || !targetFile.exists()) {
            throw FileNotFoundException("APK not found: $fileName")
        }
        return ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "application/vnd.android.package-archive"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    companion object {
        fun uriFor(context: Context, apkFile: File): Uri {
            val authority = context.packageName + UpdateConfig.FILE_PROVIDER_AUTHORITY_SUFFIX
            return Uri.Builder()
                .scheme("content")
                .authority(authority)
                .appendPath(apkFile.name)
                .build()
        }
    }
}
