package org.snapbill.app.ui.settings

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings as AndroidSettings
import android.view.View
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snapbill.app.BuildConfig
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.data.SmartBookkeepingSettings
import org.snapbill.app.databinding.FragmentSettingsBinding
import org.snapbill.app.service.MerchantRuleStore
import org.snapbill.app.service.PaymentNotificationNotifier
import org.snapbill.app.service.UpdateCheckResult
import org.snapbill.app.service.UpdateInfo
import org.snapbill.app.service.UpdateService
import org.snapbill.app.ui.export.ExportFragment
import org.snapbill.app.ui.bills.PendingBillsFragment
import org.snapbill.app.util.showSnackbar
import java.io.File
import java.util.Locale

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private var isBusy = false
    private var pendingInstallApk: String? = null
    private var syncingSmartSwitches = false
    private var notificationPermissionPrompted = false
    private var smartExpanded = false
    private var lastNotificationListenerAccess: Boolean? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSettingsBinding.bind(view)
        isBusy = false
        smartExpanded = savedInstanceState?.getBoolean(STATE_SMART_EXPANDED, false) ?: false

        binding.versionText.text = "版本 ${BuildConfig.VERSION_NAME}"
        binding.updateSubtitle.text = "当前版本 ${BuildConfig.VERSION_NAME} · 点击检查更新"
        binding.rowModelConfig.setOnClickListener {
            (activity as? MainActivity)?.openDetail(ModelSettingsFragment())
        }
        binding.rowExport.setOnClickListener {
            (activity as? MainActivity)?.openDetail(ExportFragment())
        }
        binding.rowCheckUpdate.setOnClickListener { checkForUpdates() }

        binding.rowSmartEnabled.setOnClickListener {
            setSmartExpanded(!smartExpanded)
        }
        setSmartExpanded(smartExpanded, animate = false)

        binding.switchSmartEnabled.setOnCheckedChangeListener { _, checked ->
            if (syncingSmartSwitches) return@setOnCheckedChangeListener
            if (checked) {
                SmartBookkeepingSettings.setEnabled(true)
                ensureSmartBookkeepingPermissions()
                if (SmartBookkeepingSettings.hasPostNotificationsPermission(requireContext())) {
                    PaymentNotificationNotifier.updateSummary(requireContext())
                }
                refreshSmartBookkeepingState()
            } else {
                requestDisableSmartBookkeeping()
            }
        }
        binding.switchWechat.setOnCheckedChangeListener { _, checked ->
            if (!syncingSmartSwitches) {
                SmartBookkeepingSettings.setAppEnabled(
                    SmartBookkeepingSettings.WECHAT_PACKAGE, checked
                )
            }
        }
        binding.switchAlipay.setOnCheckedChangeListener { _, checked ->
            if (!syncingSmartSwitches) {
                SmartBookkeepingSettings.setAppEnabled(
                    SmartBookkeepingSettings.ALIPAY_PACKAGE, checked
                )
            }
        }
        binding.rowNotificationAccess.setOnClickListener {
            runCatching { startActivity(SmartBookkeepingSettings.notificationListenerSettingsIntent()) }
                .onFailure { showSnackbar(binding.root, "无法打开通知使用权设置") }
        }
        binding.rowAppNotification.setOnClickListener {
            PaymentNotificationNotifier.ensureChannel(requireContext())
            val hasNotificationAccess =
                SmartBookkeepingSettings.hasPostNotificationsPermission(requireContext())
            val settingsIntent = if (
                hasNotificationAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ) {
                Intent(AndroidSettings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                    putExtra(AndroidSettings.EXTRA_APP_PACKAGE, requireContext().packageName)
                    putExtra(
                        AndroidSettings.EXTRA_CHANNEL_ID,
                        PaymentNotificationNotifier.CHANNEL_ID
                    )
                }
            } else {
                SmartBookkeepingSettings.appNotificationSettingsIntent(requireContext())
            }
            runCatching {
                startActivity(settingsIntent)
            }.onFailure {
                runCatching {
                    startActivity(
                        SmartBookkeepingSettings.appNotificationSettingsIntent(requireContext())
                    )
                }.onFailure { showSnackbar(binding.root, "无法打开通知权限设置") }
            }
        }
        binding.rowAccessibilityAccess.setOnClickListener {
            runCatching {
                startActivity(SmartBookkeepingSettings.accessibilitySettingsIntent())
            }.onFailure {
                showSnackbar(binding.root, "无法打开无障碍设置")
            }
        }
        binding.rowPageApps.setOnClickListener {
            (activity as? MainActivity)?.openDetail(PlatformAccessibilityFragment())
        }
        binding.rowPendingBills.setOnClickListener {
            (activity as? MainActivity)?.openDetail(PendingBillsFragment())
        }
        binding.rowMerchantRules.setOnClickListener {
            (activity as? MainActivity)?.openDetail(MerchantRulesFragment())
        }
    }

    override fun onResume() {
        super.onResume()
        binding.currentModelSummary.text =
            "当前模型：${ModelConfigStore.currentModelDisplayName()}"
        val listenerAccess =
            SmartBookkeepingSettings.hasNotificationListenerAccess(requireContext())
        if (listenerAccess && lastNotificationListenerAccess != true) {
            SmartBookkeepingSettings.requestNotificationListenerRebind(requireContext())
        }
        lastNotificationListenerAccess = listenerAccess
        refreshSmartBookkeepingState()
        if (SmartBookkeepingSettings.hasPostNotificationsPermission(requireContext())) {
            PaymentNotificationNotifier.updateSummary(requireContext())
        }
        if (
            Build.VERSION.SDK_INT >= 33 &&
            requireContext().checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED &&
            SmartBookkeepingSettings.isEnabled() &&
            SmartBookkeepingSettings.hasNotificationListenerAccess(requireContext()) &&
            !notificationPermissionPrompted
        ) {
            notificationPermissionPrompted = true
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        }
        resumePendingInstall()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_SMART_EXPANDED, smartExpanded)
    }

    private fun refreshSmartBookkeepingState() {
        if (_binding == null) return
        syncingSmartSwitches = true
        binding.switchSmartEnabled.isChecked = SmartBookkeepingSettings.isEnabled()
        binding.switchWechat.isChecked = SmartBookkeepingSettings.isAppEnabled(
            SmartBookkeepingSettings.WECHAT_PACKAGE
        )
        binding.switchAlipay.isChecked = SmartBookkeepingSettings.isAppEnabled(
            SmartBookkeepingSettings.ALIPAY_PACKAGE
        )
        syncingSmartSwitches = false

        binding.notificationAccessStatus.text = if (
            SmartBookkeepingSettings.hasNotificationListenerAccess(requireContext())
        ) "已授权" else "未授权，点击设置"
        binding.appNotificationStatus.text = paymentNotificationStatus()
        binding.accessibilityAccessStatus.text = if (
            SmartBookkeepingSettings.isAccessibilityServiceEnabled(requireContext())
        ) {
            "已开启，点击系统设置管理"
        } else {
            "未开启，点击授权"
        }
        val activePageApps = SmartBookkeepingSettings.enabledPageApps().count {
            SmartBookkeepingSettings.isPackageInstalled(requireContext(), it)
        }
        binding.pageAppsStatus.text = "$activePageApps 个平台已启用"
        val pendingCount = PendingBillService.count()
        binding.pendingBillsCount.text = pendingCount.toString()
        binding.rowPendingBills.visibility = if (pendingCount > 0) View.VISIBLE else View.GONE
        binding.merchantRulesCount.text =
            MerchantRuleStore.all(requireContext()).size.toString()
    }

    private fun paymentNotificationStatus(): String {
        val context = requireContext()
        if (!SmartBookkeepingSettings.hasPostNotificationsPermission(context)) {
            return "未授权，点击设置"
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return "已授权"
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = manager.getNotificationChannel(PaymentNotificationNotifier.CHANNEL_ID)
            ?: return "未开启，点击设置"
        return when {
            channel.importance == NotificationManager.IMPORTANCE_NONE ->
                "支付通知已关闭，点击设置"
            channel.importance < NotificationManager.IMPORTANCE_HIGH ->
                "横幅未开启，点击设置"
            else -> "已开启，可点击调整横幅"
        }
    }

    private fun setSmartExpanded(expanded: Boolean, animate: Boolean = true) {
        if (_binding == null) return
        smartExpanded = expanded
        binding.smartDetailsContainer.visibility = if (expanded) View.VISIBLE else View.GONE
        binding.smartExpandChevron.contentDescription =
            if (expanded) "收起智能记账设置" else "展开智能记账设置"
        binding.smartExpandChevron.animate().cancel()
        if (animate) {
            binding.smartExpandChevron.animate()
                .rotation(if (expanded) 180f else 0f)
                .setDuration(180)
                .start()
        } else {
            binding.smartExpandChevron.rotation = if (expanded) 180f else 0f
        }
    }

    private fun ensureSmartBookkeepingPermissions() {
        if (!SmartBookkeepingSettings.hasNotificationListenerAccess(requireContext())) {
            runCatching {
                startActivity(SmartBookkeepingSettings.notificationListenerSettingsIntent())
            }
            return
        }
        SmartBookkeepingSettings.requestNotificationListenerRebind(requireContext())
        if (Build.VERSION.SDK_INT >= 33 &&
            requireContext().checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionPrompted = true
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        }
    }

    private fun requestDisableSmartBookkeeping() {
        val count = PendingBillService.count()
        if (count == 0) {
            SmartBookkeepingSettings.setEnabled(false)
            refreshSmartBookkeepingState()
            return
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("关闭智能记账？")
            .setMessage(
                "还有 $count 笔待确认账单。保留后仍可继续确认，但关闭期间不会识别新的支付通知和页面。"
            )
            .setNeutralButton("取消", null)
            .setNegativeButton("删除待确认") { _, _ ->
                PendingBillService.deleteAll()
                SmartBookkeepingSettings.setEnabled(false)
                PaymentNotificationNotifier.cancelAll(requireContext())
                refreshSmartBookkeepingState()
            }
            .setPositiveButton("保留待确认") { _, _ ->
                SmartBookkeepingSettings.setEnabled(false)
                refreshSmartBookkeepingState()
            }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE)
                ?.setTextColor(requireContext().getColor(R.color.danger))
        }
        dialog.setOnDismissListener {
            refreshSmartBookkeepingState()
        }
        dialog.show()
    }

    private fun checkForUpdates() {
        if (isBusy) {
            showSnackbar(binding.root, "正在处理，请稍候")
            return
        }
        isBusy = true
        binding.updateSubtitle.text = "正在检查最新版本…"
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { UpdateService.checkLatest(BuildConfig.VERSION_NAME) }
            }
            if (_binding == null) return@launch
            isBusy = false
            result.onSuccess { check ->
                when (check) {
                    is UpdateCheckResult.UpToDate -> {
                        binding.updateSubtitle.text = "已是最新版本（v${check.latestVersion}）"
                        showSnackbar(binding.root, "已是最新版本")
                    }
                    is UpdateCheckResult.Available -> {
                        binding.updateSubtitle.text = "发现新版本 v${check.info.version}"
                        showUpdateDialog(check.info)
                    }
                }
            }.onFailure { e ->
                binding.updateSubtitle.text = "检查更新失败，点击重试"
                showSnackbar(binding.root, e.message ?: "检查更新失败")
            }
        }
    }

    private fun showUpdateDialog(info: UpdateInfo) {
        val notes = info.releaseNotes.ifBlank { "修复问题并优化体验。" }.take(600)
        val sizeLine = if (info.size > 0L) {
            String.format(Locale.US, "\n\n安装包大小：%.1f MB", info.size / 1024.0 / 1024.0)
        } else {
            ""
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("发现新版本 v${info.version}")
            .setMessage(notes + sizeLine)
            .setNegativeButton("稍后", null)
            .setPositiveButton("立即更新") { _, _ -> downloadAndInstall(info) }
            .show()
    }

    private fun downloadAndInstall(info: UpdateInfo) {
        if (isBusy) return
        isBusy = true
        binding.updateSubtitle.text = "正在下载更新 v${info.version}…"
        val appContext = requireContext().applicationContext
        val mainHandler = Handler(Looper.getMainLooper())
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val apk = withContext(Dispatchers.IO) {
                    UpdateService.downloadApk(appContext, info) { percent ->
                        mainHandler.post {
                            if (_binding != null) {
                                binding.updateSubtitle.text = "正在下载更新 $percent%"
                            }
                        }
                    }
                }
                if (_binding == null) return@launch
                isBusy = false
                binding.updateSubtitle.text = "下载完成，准备安装…"
                startInstall(apk.absolutePath)
            } catch (e: Exception) {
                if (_binding == null) return@launch
                isBusy = false
                binding.updateSubtitle.text = "下载失败，点击重试"
                showSnackbar(binding.root, e.message ?: "下载失败")
            }
        }
    }

    private fun resumePendingInstall() {
        val apkPath = pendingInstallApk ?: return
        val canInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            requireContext().packageManager.canRequestPackageInstalls()
        if (canInstall) {
            startInstall(apkPath)
        } else {
            binding.updateSubtitle.text = "请在系统设置中允许安装未知应用后返回"
        }
    }

    private fun startInstall(apkPath: String) {
        val context = requireContext()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            pendingInstallApk = apkPath
            binding.updateSubtitle.text = "请先允许「秒记」安装未知应用"
            try {
                startActivity(
                    Intent(
                        AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            } catch (e: Exception) {
                showSnackbar(binding.root, "无法打开系统设置，请手动允许安装未知应用")
            }
            return
        }

        pendingInstallApk = null
        val apkFile = File(apkPath)
        if (!apkFile.exists()) {
            binding.updateSubtitle.text = "安装包不存在，请重新检查更新"
            return
        }
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
            binding.updateSubtitle.text = "已打开安装程序"
        } catch (e: Exception) {
            binding.updateSubtitle.text = "无法打开安装程序"
            showSnackbar(binding.root, "无法打开安装程序：${e.message ?: "未知错误"}")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        isBusy = false
        _binding = null
    }

    companion object {
        private const val REQUEST_NOTIFICATIONS = 4001
        private const val STATE_SMART_EXPANDED = "smart_expanded"
    }
}
