package com.priyanallan.vocabflash

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.writeToFile

@OptIn(ExperimentalForeignApi::class)
actual fun debugLog(message: String) {
    try {
        buffer.append(message).append('\n')
        (buffer.toString() as NSString).writeToFile(
            "/tmp/vf_debug.txt",
            atomically = true,
            encoding = NSUTF8StringEncoding,
            error = null,
        )
    } catch (_: Exception) {
    }
}

private val buffer = StringBuilder()
