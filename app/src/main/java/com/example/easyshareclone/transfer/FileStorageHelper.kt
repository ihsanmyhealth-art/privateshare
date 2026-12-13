package com.example.easyshareclone.transfer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.easyshareclone.model.PickedFileItem
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

object FileStorageHelper {

    const val TRANSFER_PORT = 8988

    fun queryPickedFile(context: Context, uri: Uri): PickedFileItem {
        var name = "shared_file"
        var size = -1L

        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    name = cursor.getString(nameIndex)
                }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    size = cursor.getLong(sizeIndex)
                }
            }
        }

        if (size < 0L) {
            size = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }

        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        return PickedFileItem(
            uri = uri,
            displayName = sanitizeFileName(name),
            sizeBytes = size.coerceAtLeast(0L),
            mimeType = mime
        )
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[\\/:*?\"<>|]"), "_").trim()
        return cleaned.ifEmpty { "received_file_${System.currentTimeMillis()}" }
    }

    /**
     * Saves incoming stream to public Downloads/EasyShare (Android 10+ via MediaStore)
     * with fallback to app-specific external/internal files directory.
     */
    fun saveIncomingStream(
        context: Context,
        fileName: String,
        expectedSize: Long,
        inputStream: InputStream,
        onProgress: (Float) -> Unit
    ): String {
        val safeName = sanitizeFileName(fileName)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/EasyShare")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val itemUri = resolver.insert(collection, values)

            if (itemUri != null) {
                try {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        copyWithProgress(inputStream, out, expectedSize, onProgress)
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                    return "Downloads/EasyShare/$safeName"
                } catch (e: Exception) {
                    resolver.delete(itemUri, null, null)
                    throw e
                }
            }
        }

        val fallbackDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            "EasyShare"
        ).apply { mkdirs() }

        val targetFile = File(fallbackDir, safeName)
        FileOutputStream(targetFile).use { out ->
            copyWithProgress(inputStream, out, expectedSize, onProgress)
        }
        return targetFile.absolutePath
    }

    private fun copyWithProgress(
        input: InputStream,
        output: java.io.OutputStream,
        expectedSize: Long,
        onProgress: (Float) -> Unit
    ) {
        val buffer = ByteArray(64 * 1024)
        var totalRead = 0L
        var lastReported = -1f

        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            totalRead += read

            if (expectedSize > 0L) {
                val fraction = (totalRead.toFloat() / expectedSize.toFloat()).coerceIn(0f, 1f)
                if (kotlin.math.abs(fraction - lastReported) >= 0.01f || fraction >= 1f) {
                    lastReported = fraction
                    onProgress(fraction)
                }
            }
        }
        output.flush()
        onProgress(1f)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format("%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format("%.2f GB", gb)
    }
}
