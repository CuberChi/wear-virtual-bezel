package com.cuberchi.virtualbezel.bezel

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.accessibilityservice.AccessibilityServiceInfo

/**
 * True when the user has enabled [BezelAccessibilityService] in system accessibility settings.
 */
fun Context.isBezelServiceEnabled(): Boolean {
    val component = ComponentName(this, BezelAccessibilityService::class.java)

    val manager = getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    val enabled = manager?.getEnabledAccessibilityServiceList(
        AccessibilityServiceInfo.FEEDBACK_ALL_MASK,
    )
    if (enabled != null) {
        for (info in enabled) {
            val serviceInfo = info.resolveInfo?.serviceInfo ?: continue
            if (serviceInfo.packageName == component.packageName &&
                serviceInfo.name == component.className
            ) {
                return true
            }
        }
    }

    val flat = Settings.Secure.getString(
        contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    return flat.split(':').any { it.equals(component.flattenToString(), ignoreCase = true) }
}
