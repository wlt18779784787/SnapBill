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
import java.util.Locale

object SmartBookkeepingSettings {
    const val WECHAT_PACKAGE = PaymentApps.WECHAT
    const val ALIPAY_PACKAGE = PaymentApps.ALIPAY

    private const val PREFS = "smart_bookkeeping"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_WECHAT = "wechat_enabled"
    private const val KEY_ALIPAY = "alipay_enabled"
    private const val KEY_PAGE_APPS_ALL = "page_apps_all"
    private const val KEY_PAGE_APPS_ENABLED = "page_apps_enabled"
    private const val KEY_PAGE_APPS_MIGRATION = "page_apps_migration"
    private const val PAGE_APPS_MIGRATION = 1

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val defaults = PaymentApps.PAGE_DEFAULTS.map { it.packageName }.toSet()
        if (!prefs.contains(KEY_PAGE_APPS_ALL)) {
            prefs.edit()
                .putStringSet(KEY_PAGE_APPS_ALL, defaults)
                .putStringSet(KEY_PAGE_APPS_ENABLED, defaults)
                .putInt(KEY_PAGE_APPS_MIGRATION, PAGE_APPS_MIGRATION)
                .apply()
            return
        }
        if (prefs.getInt(KEY_PAGE_APPS_MIGRATION, 0) >= PAGE_APPS_MIGRATION) return
        val previousApps = pageApps()
        val all = pageApps().toMutableSet().apply {
            removeAll(PaymentApps.LEGACY_DEFAULTS)
            addAll(defaults)
        }
        val enabledApps = enabledPageApps().toMutableSet().apply {
            removeAll(PaymentApps.LEGACY_DEFAULTS)
            addAll(defaults - previousApps)
        }
        prefs.edit()
            .putStringSet(KEY_PAGE_APPS_ALL, all)
            .putStringSet(KEY_PAGE_APPS_ENABLED, enabledApps)
            .putInt(KEY_PAGE_APPS_MIGRATION, PAGE_APPS_MIGRATION)
            .apply()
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
        else -> PaymentApps.label(packageName)
    }

    fun pageApps(): Set<String> {
        checkInit()
        return prefs.getStringSet(KEY_PAGE_APPS_ALL, emptySet()).orEmpty().toSet()
    }

    fun enabledPageApps(): Set<String> {
        checkInit()
        return prefs.getStringSet(KEY_PAGE_APPS_ENABLED, emptySet()).orEmpty().toSet()
    }

    fun isPageAppEnabled(packageName: String): Boolean =
        enabledPageApps().contains(packageName)

    fun addPageApp(packageName: String, enabled: Boolean = true) {
        checkInit()
        val all = pageApps().toMutableSet().apply { add(packageName) }
        val enabledApps = enabledPageApps().toMutableSet().apply {
            if (enabled) add(packageName) else remove(packageName)
        }
        prefs.edit()
            .putStringSet(KEY_PAGE_APPS_ALL, all)
            .putStringSet(KEY_PAGE_APPS_ENABLED, enabledApps)
            .apply()
    }

    fun setPageAppEnabled(packageName: String, enabled: Boolean) {
        checkInit()
        val all = pageApps().toMutableSet().apply { add(packageName) }
        val enabledApps = enabledPageApps().toMutableSet().apply {
            if (enabled) add(packageName) else remove(packageName)
        }
        prefs.edit()
            .putStringSet(KEY_PAGE_APPS_ALL, all)
            .putStringSet(KEY_PAGE_APPS_ENABLED, enabledApps)
            .apply()
    }

    fun shouldObserveAccessibility(packageName: String): Boolean =
        isEnabled() && isPageAppEnabled(packageName)

    fun displayLabel(context: Context, packageName: String): String {
        val known = PaymentApps.find(packageName)?.label
        if (!known.isNullOrBlank()) return known
        return runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean =
        runCatching { context.packageManager.getApplicationInfo(packageName, 0) }.isSuccess

    fun hasNotificationListenerAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expectedPackage = context.packageName
        val expectedClass = "org.snapbill.app.service.PaymentAccessibilityService"
        val raw = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return raw.split(':').any { entry ->
            val clean = entry.trim()
            if (clean.isEmpty()) {
                false
            } else {
                val slash = clean.indexOf('/')
                if (slash <= 0) return@any false
                val pkg = clean.substring(0, slash)
                val cls = clean.substring(slash + 1).removePrefix(".")
                pkg.equals(expectedPackage, ignoreCase = true) &&
                    (cls == expectedClass || "$pkg.$cls" == expectedClass)
            }
        }
    }

    fun hasPostNotificationsPermission(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun notificationListenerSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    fun accessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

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

    fun accessibilityServiceComponentName(context: Context): String =
        "${context.packageName}/org.snapbill.app.service.PaymentAccessibilityService"

    fun customLaunchableApps(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }
        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = runCatching {
                    info.loadLabel(pm).toString().trim()
                }.getOrNull().orEmpty()
                if (pkg.isBlank() || label.isBlank()) null else pkg to label
            }
            .distinctBy { it.first }
            .sortedWith(compareBy(
                { it.second.lowercase(Locale.getDefault()) },
                { it.first }
            ))
    }
}
