package com.purecompressor.app.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Saves processed photos to Pictures/PureCompressor and videos to Movies/PureCompressor
 * using Scoped Storage (zero permissions on API 29+), OR into a user-chosen SAF folder
 * (via persisted OpenDocumentTree URI, also requiring zero manifest permissions).
 * Never overwrites or deletes originals.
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
        customTreeUri: Uri? = null,
    ): SavedOutput {
        if (customTreeUri != null) {
            val safSaved = runCatching {
                saveToSafFolder(
                    context = context,
                    treeUri = customTreeUri,
                    displayName = displayName,
                    mimeType = mimeType,
                    writeBlock = { out -> out.write(bytes) },
                    byteCount = bytes.size.toLong(),
                )
            }.getOrNull()
            if (safSaved != null) return safSaved
        }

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
        customTreeUri: Uri? = null,
    ): SavedOutput {
        if (customTreeUri != null) {
            val safSaved = runCatching {
                saveToSafFolder(
                    context = context,
                    treeUri = customTreeUri,
                    displayName = displayName,
                    mimeType = mimeType,
                    writeBlock = { out ->
                        sourceFile.inputStream().use { input -> input.copyTo(out) }
                    },
                    byteCount = sourceFile.length(),
                )
            }.getOrNull()
            if (safSaved != null) return safSaved
        }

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

    private fun saveToSafFolder(
        context: Context,
        treeUri: Uri,
        displayName: String,
        mimeType: String,
        writeBlock: (java.io.OutputStream) -> Unit,
        byteCount: Long,
    ): SavedOutput? {
        val dir = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        if (!dir.exists() || !dir.isDirectory || !dir.canWrite()) return null

        val baseNoExt = displayName.substringBeforeLast('.')
        val ext = displayName.substringAfterLast('.', "")
        var candidateName = displayName
        var counter = 1
        while (dir.findFile(candidateName) != null && counter <= 999) {
            candidateName = if (ext.isNotEmpty()) "${baseNoExt}_$counter.$ext" else "${baseNoExt}_$counter"
            counter++
        }

        // DocumentFile.createFile appends extension automatically for known MIME types on some providers
        val createName = if (ext.isNotEmpty() && candidateName.endsWith(".$ext", ignoreCase = true)) {
            candidateName.dropLast(ext.length + 1)
        } else {
            candidateName
        }

        val docFile = dir.createFile(mimeType, createName)
            ?: throw IOException("Failed to create file in selected folder: $displayName")

        try {
            context.contentResolver.openOutputStream(docFile.uri)?.use(writeBlock)
                ?: throw IOException("Failed to open output stream in selected folder: $displayName")
            return SavedOutput(uri = docFile.uri, filePathForExif = null, byteCount = byteCount)
        } catch (t: Throwable) {
            runCatching { docFile.delete() }
            throw t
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
