package dev.neoneon.btlb.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * BTLB's Material 3 theme (ADR 0002): light or dark as the system is, with the wallpaper's colours
 * on Android 12 and later and BTLB's own black and white scheme before.
 *
 * @param darkTheme whether to use the dark colours
 * @param dynamicColor whether to use the wallpaper's colours where Android has them; tests turn it
 * off to get the same colours on every device
 */
@Composable
fun BtlbTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> BtlbDarkColorScheme
        else -> BtlbLightColorScheme
    }

    MaterialTheme(colorScheme = colorScheme, content = content)
}
