package com.purecompressor.app.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Saves processed photos to Pictures/PureCompressor and videos to Movies/PureCompressor
 * using Scoped Storage (zero permissions on API 29+). Never overwrites or deletes originals.
 */
object MediaStoreSaver {

    const val SUBFOLDER_NAME = "PureCompressor"

    data class SavedOutput(
        val uri: Uri?,
        val filePathForExif: String?,
        val byteCount: Long,
    )

    fun savePhotoBytes(
        context: Context,
        bytes: ByteArray,
        displayName: String,
        mimeType: String,
    ): SavedOutput {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(
                context = context,
                collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                relativePath = "${Environment.DIRECTORY_PICTURES}/$SUBFOLDER_NAME",
                displayName = displayName,
                mimeType = mimeType,
                writeBlock = { out -> out.write(bytes) },
            ).copy(byteCount = bytes.size.toLong())
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                SUBFOLDER_NAME,
            )
            val target = uniqueFile(dir, displayName)
            FileOutputStream(target).use { it.write(bytes) }
            MediaScannerConnection.scanFile(
                context,
                arrayOf(target.absolutePath),
                arrayOf(mimeType),
                null,
            )
            SavedOutput(
                uri = Uri.fromFile(target),
                filePathForExif = target.absolutePath,
                byteCount = target.length(),
            )
        }
    }

    fun saveVideoFile(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String = "video/mp4",
    ): SavedOutput {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(
                context = context,
                collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                relativePath = "${Environment.DIRECTORY_MOVIES}/$SUBFOLDER_NAME",
                displayName = displayName,
                mimeType = mimeType,
                writeBlock = { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                },
            ).copy(byteCount = sourceFile.length())
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                SUBFOLDER_NAME,
            )
            val target = uniqueFile(dir, displayName)
            sourceFile.inputStream().use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
            MediaScannerConnection.scanFile(
                context,
                arrayOf(target.absolutePath),
                arrayOf(mimeType),
                null,
            )
            SavedOutput(
                uri = Uri.fromFile(target),
                filePathForExif = null,
                byteCount = target.length(),
            )
        }
    }

    private fun saveViaMediaStore(
        context: Context,
        collection: Uri,
        relativePath: String,
        displayName: String,
        mimeType: String,
        writeBlock: (java.io.OutputStream) -> Unit,
    ): SavedOutput {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val itemUri = resolver.insert(collection, values)
            ?: throw IOException("Failed to create MediaStore entry for $displayName")

        try {
            resolver.openOutputStream(itemUri)?.use(writeBlock)
                ?: throw IOException("Failed to open output stream for $displayName")

            val done = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(itemUri, done, null, null)
            return SavedOutput(uri = itemUri, filePathForExif = null, byteCount = 0L)
        } catch (t: Throwable) {
            runCatching { resolver.delete(itemUri, null, null) }
            throw t
        }
    }

    private fun uniqueFile(dir: File, name: String): File {
        if (!dir.exists() && !dir.mkdirs()) {
            throw IOException("Cannot create output directory: ${dir.absolutePath}")
        }
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        var candidate = File(dir, name)
        var counter = 1
        while (candidate.exists()) {
            val nextName = if (ext.isNotEmpty()) "${base}_$counter.$ext" else "${base}_$counter"
            candidate = File(dir, nextName)
            counter++
        }
        return candidate
    }
}
