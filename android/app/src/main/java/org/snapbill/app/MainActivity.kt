package org.snapbill.app

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import com.google.android.material.snackbar.Snackbar
import org.snapbill.app.data.Bill
import org.snapbill.app.databinding.ActivityMainBinding
import org.snapbill.app.ui.add.AddBillFragment
import org.snapbill.app.ui.add.QuickAddSheet
import org.snapbill.app.ui.bills.BillEditFragment
import org.snapbill.app.ui.bills.BillListFragment
import org.snapbill.app.ui.bills.PendingBillEditFragment
import org.snapbill.app.ui.bills.PendingBillsFragment
import org.snapbill.app.ui.insights.InsightsFragment
import org.snapbill.app.ui.settings.SettingsFragment
import org.snapbill.app.util.formatMoney

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var activeTab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyInsets()

        activeTab = savedInstanceState?.getInt(KEY_ACTIVE_TAB, 0) ?: 0
        binding.liquidDock.setSelectedTab(activeTab, animate = false)
        binding.liquidDock.onSelectTab = { selectTab(it) }
        binding.liquidDock.onAddClick = { openQuickAddSheet() }
        supportFragmentManager.addOnBackStackChangedListener {
            updateDockVisibility()
        }

        if (savedInstanceState == null) {
            showRootTab(activeTab)
        }
        updateDockVisibility()
        window.decorView.post { handleNotificationIntent(intent) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_ACTIVE_TAB, activeTab)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: android.content.Intent?) {
        if (intent == null) return
        val pendingId = intent.getLongExtra(EXTRA_OPEN_PENDING_ID, 0L)
        val openPending = intent.getBooleanExtra(EXTRA_OPEN_PENDING, false)
        when {
            pendingId > 0L -> {
                returnToBills()
                openDetail(PendingBillEditFragment.newInstance(pendingId))
            }
            openPending -> {
                returnToBills()
                openDetail(PendingBillsFragment())
            }
        }
    }

    private fun applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(
                bars.left,
                bars.top,
                bars.right,
                maxOf(bars.bottom, ime.bottom)
            )
            insets
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
    }

    private fun returnToBills() {
        activeTab = 0
        binding.liquidDock.setSelectedTab(0, animate = false)
        showRootTab(0)
        supportFragmentManager.popBackStack(
            null,
            androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE
        )
    }

    fun selectTab(index: Int) {
        val safe = index.coerceIn(0, 2)
        if (safe == activeTab && supportFragmentManager.backStackEntryCount == 0) {
            binding.liquidDock.setSelectedTab(safe)
            updateDockVisibility()
            return
        }
        activeTab = safe
        binding.liquidDock.setSelectedTab(safe)
        supportFragmentManager.popBackStack(
            null,
            androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE
        )
        showRootTab(safe)
        updateDockVisibility()
    }

    private fun showRootTab(index: Int) {
        val fragment = when (index) {
            1 -> InsightsFragment()
            2 -> SettingsFragment()
            else -> BillListFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    fun openDetail(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .addToBackStack(null)
            .commit()
        updateDockVisibility()
    }

    fun openAddBill() {
        openDetail(AddBillFragment.newInstance())
    }

    fun openImageAddBill() {
        openDetail(AddBillFragment.newInstance(autoPickImage = true))
    }

    private fun openQuickAddSheet() {
        if (supportFragmentManager.findFragmentByTag(TAG_QUICK_ADD) != null) return
        QuickAddSheet().show(supportFragmentManager, TAG_QUICK_ADD)
    }

    private fun updateDockVisibility() {
        val root = supportFragmentManager.backStackEntryCount == 0
        binding.liquidDock.visibility = if (root) View.VISIBLE else View.GONE
    }

    fun onBillSaved(bill: Bill) {
        onBillsSaved(listOf(bill))
    }

    fun onBillsSaved(bills: List<Bill>) {
        if (bills.isEmpty()) return
        supportFragmentManager.setFragmentResult(KEY_BILLS_CHANGED, bundleOf())
        val message = if (bills.size == 1) {
            val bill = bills.first()
            val categoryText = if (bill.subcategory.isBlank()) bill.category
            else "${bill.category} · ${bill.subcategory}"
            "已保存：$categoryText ${formatMoney(bill.amount)}"
        } else {
            "已保存 ${bills.size} 笔账单 · ${formatMoney(bills.sumOf { it.amount })}"
        }
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG)
            .setAction("查看") {
                if (bills.size == 1) {
                    openDetail(BillEditFragment.newInstance(bills.first().id))
                } else {
                    returnToBills()
                }
            }
            .show()
    }

    companion object {
        const val KEY_BILLS_CHANGED = "bills_changed"
        const val EXTRA_OPEN_PENDING_ID = "open_pending_id"
        const val EXTRA_OPEN_PENDING = "open_pending"
        private const val KEY_ACTIVE_TAB = "active_tab"
        private const val TAG_QUICK_ADD = "quick_add"
    }
}
