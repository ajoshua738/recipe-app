package com.ajoshua.recipeexplorer

import android.os.SystemClock

/**
 * Retries an Espresso check until it passes. Espresso waits for the main thread, not for
 * coroutine delays such as the 300 ms search debounce.
 */
fun eventually(timeoutMs: Long = 4_000, check: () -> Unit) {
    val end = SystemClock.uptimeMillis() + timeoutMs
    while (true) {
        try {
            check()
            return
        } catch (e: Throwable) {
            if (SystemClock.uptimeMillis() > end) throw e
            SystemClock.sleep(50)
        }
    }
}
