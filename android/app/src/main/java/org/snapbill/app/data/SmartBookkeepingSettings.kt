package org.snapbill.app.data

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat

object SmartBookkeepingSettings {
    const val WECHAT_PACKAGE = "com.tencent.mm"
    const val ALIPAY_PACKAGE = "com.eg.android.AlipayGphone"

    private const val PREFS = "smart_bookkeeping"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_WECHAT = "wechat_enabled"
    private const val KEY_ALIPAY = "alipay_enabled"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    private fun checkInit() {
        if (!::prefs.isInitialized) error("SmartBookkeepingSettings is not initialized")
    }

    fun isEnabled(): Boolean {
        checkInit()
        return prefs.getBoolean(KEY_ENABLED, false)
    }

    fun setEnabled(enabled: Boolean) {
        checkInit()
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun isAppEnabled(packageName: String): Boolean {
        checkInit()
        return when (packageName) {
            WECHAT_PACKAGE -> prefs.getBoolean(KEY_WECHAT, true)
            ALIPAY_PACKAGE -> prefs.getBoolean(KEY_ALIPAY, true)
            else -> false
        }
    }

    fun setAppEnabled(packageName: String, enabled: Boolean) {
        checkInit()
        val key = when (packageName) {
            WECHAT_PACKAGE -> KEY_WECHAT
            ALIPAY_PACKAGE -> KEY_ALIPAY
            else -> return
        }
        prefs.edit().putBoolean(key, enabled).apply()
    }

    fun shouldListen(packageName: String): Boolean = isEnabled() && isAppEnabled(packageName)

    fun appLabel(packageName: String): String = when (packageName) {
        WECHAT_PACKAGE -> "微信"
        ALIPAY_PACKAGE -> "支付宝"
        else -> packageName
    }

    fun hasNotificationListenerAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)

    fun hasPostNotificationsPermission(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun notificationListenerSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    fun appNotificationSettingsIntent(context: Context): Intent = Intent().apply {
        action = Settings.ACTION_APP_NOTIFICATION_SETTINGS
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }

    fun listenerComponent(context: Context): ComponentName =
        ComponentName(context, "org.snapbill.app.service.PaymentNotificationListenerService")

    fun requestNotificationListenerRebind(context: Context) {
        if (!hasNotificationListenerAccess(context)) return
        runCatching {
            NotificationListenerService.requestRebind(listenerComponent(context))
        }
    }
}
