package org.snapbill.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.data.SmartBookkeepingSettings
import org.snapbill.app.databinding.FragmentSmartBookkeepingBinding
import org.snapbill.app.service.PaymentNotificationNotifier
import org.snapbill.app.ui.confirmAction
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.showSnackbar
import android.view.ViewGroup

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
        binding.rowWechat.setOnClickListener {
            if (SmartBookkeepingSettings.isEnabled()) binding.switchWechat.toggle()
        }
        binding.rowAlipay.setOnClickListener {
            if (SmartBookkeepingSettings.isEnabled()) binding.switchAlipay.toggle()
        }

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
            if (!SmartBookkeepingSettings.isEnabled()) return@setOnClickListener
            runCatching { startActivity(SmartBookkeepingSettings.notificationListenerSettingsIntent()) }
                .onFailure { showSnackbar(binding.root, "无法打开通知使用权设置") }
        }
        binding.rowAccessibilityAccess.setOnClickListener {
            if (!SmartBookkeepingSettings.isEnabled()) return@setOnClickListener
            runCatching {
                startActivity(SmartBookkeepingSettings.accessibilitySettingsIntent())
            }.onFailure {
                showSnackbar(binding.root, "无法打开无障碍设置")
            }
        }
        binding.rowPageApps.setOnClickListener {
            if (!SmartBookkeepingSettings.isEnabled()) return@setOnClickListener
            (activity as? MainActivity)?.openDetail(PlatformAccessibilityFragment())
        }
        listOf(
            binding.btnBack, binding.rowSmartEnabled, binding.rowWechat, binding.rowAlipay,
            binding.rowNotificationAccess,
            binding.rowAccessibilityAccess, binding.rowPageApps
        ).forEach { it.installPressScale(0.98f) }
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

        binding.smartDetailsContainer.visibility = View.VISIBLE
        binding.smartDetailsContainer.alpha = if (enabled) 1f else 0.48f
        binding.smartDetailsContainer.isEnabled = enabled
        val configurableRows = listOf(
            binding.rowWechat,
            binding.rowAlipay,
            binding.rowNotificationAccess,
            binding.rowAccessibilityAccess,
            binding.rowPageApps
        )
        configurableRows.forEach { row ->
            row.isEnabled = enabled
            row.isClickable = enabled
            row.isFocusable = enabled
        }
        binding.switchWechat.isEnabled = enabled
        binding.switchAlipay.isEnabled = enabled
        val details = binding.smartDetailsContainer
        details.descendantFocusability = if (enabled) {
            ViewGroup.FOCUS_AFTER_DESCENDANTS
        } else {
            ViewGroup.FOCUS_BLOCK_DESCENDANTS
        }
        binding.smartEnabledNote.text = if (enabled) {
            "正在等待支付结果，识别后先进入待确认。"
        } else {
            "已暂停自动识别，手动记账不受影响。"
        }

        val mint = ContextCompat.getColor(requireContext(), R.color.mint)
        val blue = ContextCompat.getColor(requireContext(), R.color.theme_blue)
        val gold = ContextCompat.getColor(requireContext(), R.color.gold)

        val listenerGranted =
            SmartBookkeepingSettings.hasNotificationListenerAccess(requireContext())
        binding.notificationAccessStatus.text = if (listenerGranted) "已授权" else "去授权"
        binding.notificationAccessStatus.setTextColor(if (listenerGranted) mint else blue)
        binding.notificationAccessStatus.setBackgroundResource(
            if (listenerGranted) R.drawable.bg_status_mint else R.drawable.bg_status_blue
        )


        val accessibilityEnabled =
            SmartBookkeepingSettings.isAccessibilityServiceEnabled(requireContext())
        binding.accessibilityAccessStatus.text = if (accessibilityEnabled) "已开启" else "需授权"
        binding.accessibilityAccessStatus.setTextColor(if (accessibilityEnabled) mint else gold)
        binding.accessibilityAccessStatus.setBackgroundResource(
            if (accessibilityEnabled) R.drawable.bg_status_mint else R.drawable.bg_status_gold
        )

        val activePageApps = SmartBookkeepingSettings.enabledPageApps().count {
            SmartBookkeepingSettings.isPackageInstalled(requireContext(), it)
        }
        binding.pageAppsStatus.text = "$activePageApps 个"
        binding.pageAppsStatus.setTextColor(if (activePageApps > 0) mint else blue)
        binding.pageAppsStatus.setBackgroundResource(
            if (activePageApps > 0) R.drawable.bg_status_mint else R.drawable.bg_status_blue
        )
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
        confirmAction(
            title = "关闭智能记账？",
            message = "还有 $count 笔待确认账单。关闭后不会识别新的支付通知和页面，待确认记录会继续保留，稍后仍可确认。",
            action = "保留并关闭"
        ) {
            SmartBookkeepingSettings.setEnabled(false)
            refreshSmartBookkeepingState()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val REQUEST_NOTIFICATIONS = 4001
    }
}
