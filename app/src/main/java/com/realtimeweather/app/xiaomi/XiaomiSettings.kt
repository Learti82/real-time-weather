package com.realtimeweather.app.xiaomi

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * HyperOS / MIUI kill background apps aggressively. These helpers open the vendor screens where
 * the user can allow Autostart and set Battery saver to "No restrictions". Every attempt is
 * guarded, and the last resort is the standard Android "App info" screen, so this is safe on
 * non-Xiaomi phones too.
 */
object XiaomiSettings {

    val isXiaomiFamily: Boolean
        get() = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco") ||
            Build.BRAND.lowercase() in setOf("xiaomi", "redmi", "poco")

    /** Opens the Autostart manager. Returns true if a Xiaomi screen (not the fallback) opened. */
    fun openAutostart(context: Context): Boolean {
        val pkg = context.packageName
        val candidates = listOf(
            Intent().setComponent(
                ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            ),
            Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT),
            Intent().setComponent(
                ComponentName("com.miui.securitycenter", "com.miui.appmanager.ApplicationsDetailsActivity"),
            ).putExtra("package_name", pkg).putExtra("package_label", appLabel(context)),
        )
        if (tryStart(context, candidates)) return true
        openAppDetails(context)
        return false
    }

    /** Opens the per-app battery saver screen ("No restrictions"). */
    @SuppressLint("BatteryLife")
    fun openBatterySaver(context: Context): Boolean {
        val pkg = context.packageName
        val candidates = listOf(
            Intent().setComponent(
                ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"),
            ).putExtra("package_name", pkg).putExtra("package_label", appLabel(context)),
            Intent("miui.intent.action.HIDDEN_APPS_CONFIG_ACTIVITY")
                .putExtra("package_name", pkg).putExtra("package_label", appLabel(context)),
        )
        if (tryStart(context, candidates)) return true
        // Standard Android: ask to be exempt from battery optimisation.
        val power = context.getSystemService(PowerManager::class.java)
        if (power != null && !power.isIgnoringBatteryOptimizations(pkg)) {
            val request = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$pkg"))
            if (tryStart(context, listOf(request))) return false
        }
        if (tryStart(context, listOf(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)))) return false
        openAppDetails(context)
        return false
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

    fun openAppDetails(context: Context): Boolean = tryStart(
        context,
        listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))),
    )

    /** Android 13+: system per-app language picker (English / Shqip). */
    fun openAppLanguageSettings(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && tryStart(
            context,
            listOf(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.parse("package:${context.packageName}"))),
        )

    private fun tryStart(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            } catch (_: IllegalArgumentException) {
            }
        }
        return false
    }

    private fun appLabel(context: Context): String =
        context.applicationInfo.loadLabel(context.packageManager).toString()
}
