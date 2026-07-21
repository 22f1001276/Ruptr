package com.ruptr.app.services

import android.content.ComponentName
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Reports the actual system-enabled state of RUPTR's accessibility service. */
object AccessibilityServiceStatus {
    fun observe(context: Context): Flow<Boolean> = callbackFlow {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(isEnabled(appContext))
            }
        }

        trySend(isEnabled(appContext))
        resolver.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
            false,
            observer,
        )
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.distinctUntilChanged()

    fun isEnabled(context: Context): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()
        val expectedComponent = ComponentName(context, RuptrAccessibilityService::class.java)

        // Android settings may store a fully qualified component or a shortened ".Service"
        // component. Comparing parsed ComponentNames prevents a real enabled service from being
        // shown as inactive simply because the OEM chose the shortened representation.
        return enabledServices.split(':').any { component ->
            ComponentName.unflattenFromString(component)?.let { enabled ->
                enabled.packageName == expectedComponent.packageName &&
                    enabled.className == expectedComponent.className
            } == true
        }
    }
}
