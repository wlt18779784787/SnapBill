package org.snapbill.app.ui.settings

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.data.SmartBookkeepingSettings
import org.snapbill.app.databinding.FragmentSmartBookkeepingBinding
import org.snapbill.app.service.PaymentNotificationNotifier
import org.snapbill.app.util.showSnackbar

class SmartBookkeepingFragment : Fragment(R.layout.fragment_smart_bookkeeping) {

    private var _binding: FragmentSmartBookkeepingBinding? = null
    private val binding get() = _binding!!

    private var syncingSmartSwitches = false
    private var notificationPermissionPrompted = false
    private var lastNotificationListenerAccess: Boolean? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSmartBookkeepingBinding.bind(view)

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.rowSmartEnabled.setOnClickListener { binding.switchSmartEnabled.toggle() }
        binding.rowWechat.setOnClickListener { binding.switchWechat.toggle() }
        binding.rowAlipay.setOnClickListener { binding.switchAlipay.toggle() }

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
    }

    override fun onResume() {
        super.onResume()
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
    }

    private fun refreshSmartBookkeepingState() {
        if (_binding == null) return
        val enabled = SmartBookkeepingSettings.isEnabled()
        syncingSmartSwitches = true
        binding.switchSmartEnabled.isChecked = enabled
        binding.switchWechat.isChecked = SmartBookkeepingSettings.isAppEnabled(
            SmartBookkeepingSettings.WECHAT_PACKAGE
        )
        binding.switchAlipay.isChecked = SmartBookkeepingSettings.isAppEnabled(
            SmartBookkeepingSettings.ALIPAY_PACKAGE
        )
        syncingSmartSwitches = false

        binding.smartDetailsContainer.visibility = if (enabled) View.VISIBLE else View.GONE
        binding.smartEnabledNote.text = if (enabled) {
            "识别支付信息，等你确认后再入账。"
        } else {
            "已暂停自动识别，手动记账不受影响。再次开启时保留原有选择。"
        }

        val muted = ContextCompat.getColor(requireContext(), R.color.prefs_muted)
        val blue = ContextCompat.getColor(requireContext(), R.color.theme_blue)

        val listenerGranted =
            SmartBookkeepingSettings.hasNotificationListenerAccess(requireContext())
        binding.notificationAccessStatus.text = if (listenerGranted) "已授权" else "去授权"
        binding.notificationAccessStatus.setTextColor(if (listenerGranted) muted else blue)

        val notifStatus = paymentNotificationStatus()
        binding.appNotificationStatus.text = notifStatus
        binding.appNotificationStatus.setTextColor(
            if (notifStatus == "已允许") muted else blue
        )

        val accessibilityEnabled =
            SmartBookkeepingSettings.isAccessibilityServiceEnabled(requireContext())
        binding.accessibilityAccessStatus.text = if (accessibilityEnabled) "已开启" else "去授权"
        binding.accessibilityAccessStatus.setTextColor(if (accessibilityEnabled) muted else blue)

        val activePageApps = SmartBookkeepingSettings.enabledPageApps().count {
            SmartBookkeepingSettings.isPackageInstalled(requireContext(), it)
        }
        binding.pageAppsStatus.text = "$activePageApps 个"
    }

    private fun paymentNotificationStatus(): String {
        val context = requireContext()
        if (!SmartBookkeepingSettings.hasPostNotificationsPermission(context)) return "未授权"
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return "已允许"
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = manager.getNotificationChannel(PaymentNotificationNotifier.CHANNEL_ID)
            ?: return "未开启"
        return when {
            channel.importance == NotificationManager.IMPORTANCE_NONE -> "已关闭"
            channel.importance < NotificationManager.IMPORTANCE_HIGH -> "仅通知"
            else -> "已允许"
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
                ?.setTextColor(ContextCompat.getColor(requireContext(), R.color.danger))
        }
        dialog.setOnDismissListener { refreshSmartBookkeepingState() }
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val REQUEST_NOTIFICATIONS = 4001
    }
}
