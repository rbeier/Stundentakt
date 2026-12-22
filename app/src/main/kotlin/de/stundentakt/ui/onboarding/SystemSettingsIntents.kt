package de.stundentakt.ui.onboarding

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Direkte Intents in die passenden Systemeinstellungen (ONB-04, ONB-10, ONB-12).
 * Verwendet bewusst keine zusätzlichen Berechtigungen (insbesondere kein
 * `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, PERM-01).
 */
object SystemSettingsIntents {
    fun accessibilitySettings(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun overlayPermission(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )

    fun batteryOptimizationSettings(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    fun appDetails(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        )

    fun openAccessibilitySettings(context: Context) {
        startSafely(context, accessibilitySettings(), fallback = appDetails(context))
    }

    fun openOverlayPermission(context: Context) {
        startSafely(context, overlayPermission(context), fallback = appDetails(context))
    }

    fun openBatteryOptimizationSettings(context: Context) {
        startSafely(context, batteryOptimizationSettings(), fallback = appDetails(context))
    }

    private fun startSafely(context: Context, primary: Intent, fallback: Intent) {
        val intent = if (primary.resolveActivity(context.packageManager) != null) primary else fallback
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            if (intent !== fallback) {
                runCatching { context.startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
    }
}
