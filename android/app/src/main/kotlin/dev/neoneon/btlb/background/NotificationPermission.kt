package dev.neoneon.btlb.background

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Whether Android lets BTLB post notifications now: the app's notifications aren't switched off in
 * the system settings and, from Android 13 on, the `POST_NOTIFICATIONS` permission is granted.
 * Nothing is posted without it (ADR 0009).
 */
fun Context.canPostNotifications(): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
        return false
    }
    return NotificationManagerCompat.from(this).areNotificationsEnabled()
}
