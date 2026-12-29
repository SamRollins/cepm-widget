package com.cepm.balance

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

class ApkFileProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.cepm.balance.fileprovider"
        const val UPDATES_DIR = "updates"
        private const val APK_MIME = "application/vnd.android.package-archive"

        fun getUpdatesDir(context: Context): File {
            val dir = File(context.cacheDir, UPDATES_DIR)
            if (!dir.exists()) {
                dir.mkdirs()
            }
            return dir
        }

        fun getUriForFile(file: File): Uri {
            return Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath(UPDATES_DIR)
                .appendPath(file.name)
                .build()
        }
    }

    @Throws(FileNotFoundException::class)
    private fun resolveSafeFile(uri: Uri?): File {
        val context = context ?: throw FileNotFoundException("Context unavailable")
        if (uri == null || uri.pathSegments.size != 2 || UPDATES_DIR != uri.pathSegments[0]) {
            throw FileNotFoundException("Invalid URI: $uri")
        }
        val name = uri.pathSegments[1]
        val baseDir = getUpdatesDir(context)
        val target = File(baseDir, name)
        try {
            val baseCanonical = baseDir.canonicalPath + File.separator
            val targetCanonical = target.canonicalPath
            if (!targetCanonical.startsWith(baseCanonical)) {
                throw FileNotFoundException("Path outside updates dir")
            }
        } catch (e: IOException) {
            throw FileNotFoundException("Cannot resolve file path")
        }
        if (!target.exists() || !target.isFile) {
            throw FileNotFoundException("File not found: " + target.name)
        }
        return target
    }

    override fun onCreate(): Boolean {
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val file = try {
            resolveSafeFile(uri)
        } catch (e: FileNotFoundException) {
            return null
        }
        val cols = projection
            ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(cols, 1)
        val row = arrayOfNulls<Any>(cols.size)
        for (i in cols.indices) {
            if (OpenableColumns.DISPLAY_NAME == cols[i]) {
                row[i] = file.name
            } else if (OpenableColumns.SIZE == cols[i]) {
                row[i] = file.length()
            }
        }
        cursor.addRow(row)
        return cursor
    }

    override fun getType(uri: Uri): String {
        return APK_MIME
    }

    @Throws(FileNotFoundException::class)
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if ("r" != mode) {
            throw SecurityException("Read-only provider")
        }
        val file = resolveSafeFile(uri)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        throw UnsupportedOperationException("Read-only provider")
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        throw UnsupportedOperationException("Read-only provider")
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int {
        throw UnsupportedOperationException("Read-only provider")
    }
}
