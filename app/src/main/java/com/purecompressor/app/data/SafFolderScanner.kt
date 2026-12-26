package com.purecompressor.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Zero-permission media metadata resolver for Android Photo Picker URIs
 * and recursive SAF folder scanner for OpenDocumentTree URIs.
 */
object SafFolderScanner {

    suspend fun resolvePickedUris(
        context: Context,
        uris: List<Uri>,
        kind: MediaKind,
    ): List<SelectedMediaItem> = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri -> querySingleUri(context, uri, kind) }
    }

    suspend fun scanFolder(
        context: Context,
        treeUri: Uri,
        kind: MediaKind,
        maxFiles: Int = 500,
    ): List<SelectedMediaItem> = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val results = mutableListOf<SelectedMediaItem>()
        val prefix = if (kind == MediaKind.IMAGE) "image/" else "video/"

        fun walk(dir: DocumentFile) {
            if (results.size >= maxFiles) return
            val children = try {
                dir.listFiles()
            } catch (_: SecurityException) {
                return
            }
            for (child in children) {
                if (results.size >= maxFiles) return
                if (child.isDirectory) {
                    walk(child)
                } else if (child.isFile) {
                    val mime = child.type.orEmpty().lowercase()
                    val name = child.name.orEmpty()
                    val matches = mime.startsWith(prefix) || matchesExtension(name, kind)
                    if (matches) {
                        results.add(
                            SelectedMediaItem(
                                uri = child.uri,
                                displayName = name.ifBlank { defaultName(kind, results.size + 1) },
                                sizeBytes = child.length().coerceAtLeast(0L),
                                mimeType = mime.ifBlank { defaultMime(kind) },
                                kind = kind,
                            )
                        )
                    }
                }
            }
        }

        walk(root)
        results
    }

    private fun querySingleUri(
        context: Context,
        uri: Uri,
        kind: MediaKind,
    ): SelectedMediaItem? {
        val resolver = context.contentResolver
        var displayName: String? = null
        var sizeBytes = 0L

        try {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
            }
        } catch (_: Exception) {
            // Fall back to URI last segment
        }

        val mime = resolver.getType(uri).orEmpty().ifBlank { defaultMime(kind) }
        val finalName = displayName?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: defaultName(kind, 1)

        return SelectedMediaItem(
            uri = uri,
            displayName = finalName,
            sizeBytes = sizeBytes,
            mimeType = mime,
            kind = kind,
        )
    }

    private fun matchesExtension(name: String, kind: MediaKind): Boolean {
        val lower = name.lowercase()
        return if (kind == MediaKind.IMAGE) {
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".png") || lower.endsWith(".webp") ||
                lower.endsWith(".heic") || lower.endsWith(".heif")
        } else {
            lower.endsWith(".mp4") || lower.endsWith(".mov") ||
                lower.endsWith(".mkv") || lower.endsWith(".webm") ||
                lower.endsWith(".3gp") || lower.endsWith(".m4v")
        }
    }

    private fun defaultMime(kind: MediaKind): String =
        if (kind == MediaKind.IMAGE) "image/jpeg" else "video/mp4"

    private fun defaultName(kind: MediaKind, index: Int): String =
        if (kind == MediaKind.IMAGE) "image_$index.jpg" else "video_$index.mp4"
}
