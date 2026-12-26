package com.priyanallan.vocabflash.platform

import androidx.compose.runtime.Composable

/**
 * Keeps the display awake while [enabled] is true (D80). Used during handsfree playback so the
 * screen does not turn off mid-session. Restores the previous state when disabled or disposed.
 */
@Composable
expect fun KeepScreenOn(enabled: Boolean)
