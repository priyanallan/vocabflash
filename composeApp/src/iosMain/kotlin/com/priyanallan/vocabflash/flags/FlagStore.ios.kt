@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.priyanallan.vocabflash.flags

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.writeToFile

/**
 * iOS flag store: `Documents/VocabFlash/vocabflash_flagged_cards.json` inside the app container.
 * With `UIFileSharingEnabled` + `LSSupportsOpeningDocumentsInPlace` (Info.plist) the Documents
 * folder is visible in the Files app and can be shared directly.
 */
private class IosFlagStore : FlagStore {
    override suspend fun append(card: FlaggedCard): Boolean = withContext(Dispatchers.Default) {
        runCatching {
            val base = documentsDirectory() ?: return@runCatching false
            val dir = "$base/$FLAG_SUBDIR"
            val file = "$dir/$FLAG_FILE_NAME"
            NSFileManager.defaultManager.createDirectoryAtPath(
                dir, withIntermediateDirectories = true, attributes = null, error = null,
            )
            val existing = NSFileManager.defaultManager.contentsAtPath(file)?.let { data ->
                NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString()
            }
            NSString.create(string = mergeFlagReport(existing, card))
                .writeToFile(
                    path = file,
                    atomically = true,
                    encoding = NSUTF8StringEncoding,
                    error = null,
                )
            true
        }.getOrDefault(false)
    }

    private fun documentsDirectory(): String? {
        val paths = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
        return paths.firstOrNull() as? String
    }
}

@Composable
actual fun rememberFlagStore(): FlagStore = remember { IosFlagStore() }
