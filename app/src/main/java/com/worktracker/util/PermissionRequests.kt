package com.worktracker.util

/**
 * Notification-permission request that can never crash the app.
 *
 * Root cause of the 1.5 launch crash: `ActivityResultLauncher.launch` on a FragmentActivity could
 * throw `IllegalArgumentException: Can only use lower 16 bits for requestCode` (the activity-result
 * registry hands out codes above 0xFFFF). We check the grant first, try the launcher, and on any
 * failure fall back to a classic request with a fixed in-range code.
 */
object PermissionRequests {
    /** Valid `requestPermissions` codes are 0..65535. */
    const val NOTIFICATION_REQUEST_CODE = 4101

    fun isValidRequestCode(code: Int) = code in 0..0xFFFF

    /** @return true if a request was issued (by either path), false if nothing was needed or all paths failed. */
    fun requestIfNeeded(
        sdkInt: Int,
        isGranted: () -> Boolean,
        launch: () -> Unit,
        fallback: () -> Unit,
        onError: (Throwable) -> Unit = {}
    ): Boolean {
        if (sdkInt < 33) return false
        val granted = try { isGranted() } catch (t: Throwable) { onError(t); return false }
        if (granted) return false
        try {
            launch()
            return true
        } catch (t: Throwable) {
            onError(t)
        }
        return try { fallback(); true } catch (t: Throwable) { onError(t); false }
    }
}
