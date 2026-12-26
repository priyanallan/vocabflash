package com.priyanallan.vocabflash.flags

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android flag store: `Documents/VocabFlash/vocabflash_flagged_cards.json` via MediaStore so the file
 * appears in the system Files app (API 29+). Older devices fall back to the app's external
 * files directory, which is still reachable over USB.
 */
private class AndroidFlagStore(private val context: Context) : FlagStore {
    override suspend fun append(card: FlaggedCard): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appendViaMediaStore(card)
            } else {
                appendToAppExternalFiles(card)
            }
        }.getOrDefault(false)
    }

    private fun appendViaMediaStore(card: FlaggedCard): Boolean {
        val resolver = context.contentResolver
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val relativePath = "Documents/$FLAG_SUBDIR/"
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?"
        val args = arrayOf(FLAG_FILE_NAME, relativePath)

        // Find the existing file, if any, and read its current contents.
        var existing: Uri? = null
        resolver.query(collection, arrayOf(MediaStore.MediaColumns._ID), selection, args, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                existing = ContentUris.withAppendedId(collection, cursor.getLong(0))
            }
        }
        val currentText = existing?.let { uri ->
            resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }
        val merged = mergeFlagReport(currentText, card)

        val target = existing ?: resolver.insert(
            collection,
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, FLAG_FILE_NAME)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
            },
        ) ?: throw IOException("MediaStore insert returned null")

        resolver.openOutputStream(target, "wt")?.use { out ->
            out.write(merged.toByteArray(Charsets.UTF_8))
        } ?: throw IOException("openOutputStream returned null")
        return true
    }

    private fun appendToAppExternalFiles(card: FlaggedCard): Boolean {
        val dir = File(context.getExternalFilesDir(null), FLAG_SUBDIR).apply { mkdirs() }
        val file = File(dir, FLAG_FILE_NAME)
        val current = file.takeIf { it.isFile }?.readText()
        file.writeText(mergeFlagReport(current, card))
        return true
    }
}

@Composable
actual fun rememberFlagStore(): FlagStore {
    val context = LocalContext.current.applicationContext
    return remember { AndroidFlagStore(context) }
}
