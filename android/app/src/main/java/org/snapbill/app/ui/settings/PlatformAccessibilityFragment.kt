package org.snapbill.app.ui.settings

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import org.snapbill.app.R
import org.snapbill.app.data.SmartBookkeepingSettings
import org.snapbill.app.databinding.FragmentPlatformAccessibilityBinding
import org.snapbill.app.databinding.ItemPlatformAppBinding
import org.snapbill.app.data.PaymentApps
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.showSnackbar

class PlatformAccessibilityFragment : Fragment(R.layout.fragment_platform_accessibility) {

    private var _binding: FragmentPlatformAccessibilityBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPlatformAccessibilityBinding.bind(view)
        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnBack.installPressScale(0.94f)
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) refresh()
    }

    private fun refresh() {
        val context = requireContext()
        binding.platformContainer.removeAllViews()
        val packages = PaymentApps.PAGE_DEFAULTS
        val enabledCount = packages.count { app ->
            SmartBookkeepingSettings.isPackageInstalled(context, app.packageName) &&
                SmartBookkeepingSettings.isPageAppEnabled(app.packageName)
        }
        binding.platformNotice.text =
            "$enabledCount 个平台已允许\n每次识别结果只用于生成本地待确认账单，页面内容提取后立即丢弃。"

        val columnCount = 2
        var currentRow: LinearLayout? = null
        packages.forEachIndexed { index, app ->
            val packageName = app.packageName
            if (index % columnCount == 0) {
                currentRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                binding.platformContainer.addView(currentRow)
            }
            val item = ItemPlatformAppBinding.inflate(layoutInflater, currentRow, false)
            val params = item.root.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT)
            params.width = 0
            params.weight = 1f
            params.setMargins(
                if (index % 2 == 0) 0 else dp(4),
                dp(4), if (index % 2 == 0) dp(4) else 0, dp(4)
            )
            item.root.layoutParams = params

            val installed = SmartBookkeepingSettings.isPackageInstalled(context, packageName)
            val enabled = installed && SmartBookkeepingSettings.isPageAppEnabled(packageName)
            item.platformRow.isSelected = enabled
            item.platformCheck.isSelected = enabled
            item.platformCheck.text = if (enabled) "✓" else ""
            item.platformRow.alpha = if (installed) 1f else 0.5f
            val label = SmartBookkeepingSettings.displayLabel(context, packageName)
            item.platformName.text = label
            val brand = platformBrand(packageName, label)
            item.platformIcon.text = brand.first
            item.platformIcon.setBackgroundResource(brand.second)
            item.root.setOnClickListener {
                if (!installed) {
                    showSnackbar(binding.root, "该应用尚未安装")
                    return@setOnClickListener
                }
                val currentlyInstalled = SmartBookkeepingSettings.isPackageInstalled(context, packageName)
                val currentlyEnabled = currentlyInstalled &&
                    SmartBookkeepingSettings.isPageAppEnabled(packageName)
                SmartBookkeepingSettings.setPageAppEnabled(packageName, !currentlyEnabled)
                refresh()
            }
            item.root.installPressScale(0.97f)
            currentRow?.addView(item.root)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun platformBrand(
        packageName: String,
        label: String
    ): Pair<String, Int> {
        val mark = when (packageName) {
            PaymentApps.WECHAT -> "微"
            PaymentApps.ALIPAY -> "支"
            PaymentApps.UNIONPAY -> "云"
            PaymentApps.MEITUAN -> "美"
            PaymentApps.JD -> "京"
            PaymentApps.DOUYIN -> "抖"
            PaymentApps.PINDUODUO -> "拼"
            PaymentApps.TAOBAO -> "淘"
            else -> label.take(1).ifBlank { "识" }
        }
        val background = when (packageName) {
            PaymentApps.WECHAT -> R.drawable.bg_platform_wechat
            PaymentApps.ALIPAY -> R.drawable.bg_platform_alipay
            PaymentApps.UNIONPAY -> R.drawable.bg_platform_unionpay
            PaymentApps.MEITUAN -> R.drawable.bg_platform_meituan
            PaymentApps.JD -> R.drawable.bg_platform_jd
            PaymentApps.DOUYIN -> R.drawable.bg_platform_douyin
            PaymentApps.PINDUODUO -> R.drawable.bg_platform_pdd
            PaymentApps.TAOBAO -> R.drawable.bg_platform_taobao
            else -> R.drawable.bg_platform_default
        }
        return mark to background
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
