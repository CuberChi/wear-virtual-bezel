package com.cuberchi.virtualbezel.bezel

import android.graphics.Region
import android.util.Log
import android.view.View
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy

/**
 * Bridge to `ViewTreeObserver.InternalInsetsInfo` / `addOnComputeInternalInsetsListener`.
 *
 * These are not part of the public SDK (they are `@hide`), but they are annotated
 * `@UnsupportedAppUsage` in AOSP, i.e. they remain reachable through reflection on Android 11+
 * for apps targeting modern SDKs. This is the only way to give a window a non-rectangular
 * (annular) touchable region without root.
 *
 * If anything goes wrong the bridge reports failure and the overlay is never made touchable, so a
 * device without the API can never end up with a window that swallows every touch.
 */
class TouchRegionBridge(
    private val view: View,
    private val regionProvider: () -> Region?,
    private val onApplied: () -> Unit,
) {
    private var listener: Any? = null
    private var listenerClass: Class<*>? = null
    private var applied = false

    fun attach(): Boolean {
        if (listener != null) return true
        return try {
            val cls = Class.forName(
                "android.view.ViewTreeObserver\$OnComputeInternalInsetsListener",
            )
            val proxy = Proxy.newProxyInstance(
                cls.classLoader,
                arrayOf(cls),
                InvocationHandler { _, method, args ->
                    if (method.name == "onComputeInternalInsets" && args != null && args.isNotEmpty()) {
                        apply(args[0])
                    }
                    null
                },
            )
            val observer = view.viewTreeObserver
            observer.javaClass
                .getMethod("addOnComputeInternalInsetsListener", cls)
                .invoke(observer, proxy)
            listener = proxy
            listenerClass = cls
            true
        } catch (t: Throwable) {
            Log.w(TAG, "internal insets API unavailable on this build", t)
            false
        }
    }

    fun detach() {
        val proxy = listener ?: return
        val cls = listenerClass ?: return
        runCatching {
            val observer = view.viewTreeObserver
            observer.javaClass
                .getMethod("removeOnComputeInternalInsetsListener", cls)
                .invoke(observer, proxy)
        }
        listener = null
        listenerClass = null
        applied = false
    }

    private fun apply(info: Any) {
        val region = regionProvider() ?: return
        try {
            val infoClass = info.javaClass
            val regionField = infoClass.getField("touchableRegion")
            (regionField.get(info) as Region).set(region)
            val mode = infoClass.getField("TOUCHABLE_INSETS_REGION").getInt(null)
            infoClass
                .getMethod("setTouchableInsets", Integer.TYPE)
                .invoke(info, mode)
            if (!applied) {
                applied = true
                onApplied()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "unable to apply touchable region", t)
        }
    }

    companion object {
        private const val TAG = "VirtualBezel"
    }
}
