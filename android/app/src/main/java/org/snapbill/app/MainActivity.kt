package org.snapbill.app

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.google.android.material.snackbar.Snackbar
import org.snapbill.app.data.Bill
import org.snapbill.app.databinding.ActivityMainBinding
import org.snapbill.app.ui.add.AddBillFragment
import org.snapbill.app.ui.bills.BillEditFragment
import org.snapbill.app.ui.bills.BillListFragment
import org.snapbill.app.ui.bills.PendingBillEditFragment
import org.snapbill.app.ui.bills.PendingBillsFragment
import org.snapbill.app.ui.settings.SettingsFragment
import org.snapbill.app.util.formatMoney

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var currentTabId: Int = R.id.nav_bills
    private var imeVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyInsets()

        binding.liquidNav.onSelectTab = { slot ->
            selectTab(if (slot == 0) R.id.nav_bills else R.id.nav_settings)
        }
        binding.liquidNav.onAddClick = { openAddBill() }

        supportFragmentManager.addOnBackStackChangedListener {
            updateNavVisibility()
        }

        if (savedInstanceState == null) {
            currentTabId = R.id.nav_bills
            replaceTab(currentTabId)
        } else {
            val savedTab = savedInstanceState.getInt(KEY_CURRENT_TAB, R.id.nav_bills)
            currentTabId = when (savedTab) {
                R.id.nav_settings, R.id.nav_bills -> savedTab
                else -> R.id.nav_bills
            }
        }
        binding.liquidNav.setSelectedTab(if (currentTabId == R.id.nav_settings) 2 else 0)
        updateNavVisibility()
        window.decorView.post { handleNotificationIntent(intent) }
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
                selectTab(R.id.nav_bills)
                openDetail(PendingBillEditFragment.newInstance(pendingId))
            }
            openPending -> {
                selectTab(R.id.nav_bills)
                openDetail(PendingBillsFragment())
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_CURRENT_TAB, currentTabId)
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
            val newImeVisible = ime.bottom > 0
            if (newImeVisible != imeVisible) {
                imeVisible = newImeVisible
                updateNavVisibility()
            }
            insets
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
    }

    /** Switch to a bottom tab (also closes any opened detail pages). */
    fun selectTab(tabId: Int) {
        val target = when (tabId) {
            R.id.nav_settings -> R.id.nav_settings
            else -> R.id.nav_bills
        }
        supportFragmentManager.popBackStack(
            null,
            androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE
        )
        currentTabId = target
        replaceTab(target)
        binding.liquidNav.setSelectedTab(if (target == R.id.nav_settings) 2 else 0)
        updateNavVisibility()
    }

    /** Open a full-screen detail page; bottom navigation is hidden and back returns. */
    fun openDetail(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .addToBackStack(null)
            .commit()
        updateNavVisibility()
    }

    fun openAddBill() {
        openDetail(AddBillFragment.newInstance())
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
            .setAnchorView(binding.liquidNav)
            .setAction("查看") {
                if (bills.size == 1) {
                    openDetail(BillEditFragment.newInstance(bills.first().id))
                } else {
                    selectTab(R.id.nav_bills)
                }
            }
            .show()
    }

    private fun updateNavVisibility() {
        val show = supportFragmentManager.backStackEntryCount == 0 && !imeVisible
        binding.liquidNav.setNavVisible(show)
    }

    private fun replaceTab(tabId: Int) {
        val fragment: Fragment = when (tabId) {
            R.id.nav_settings -> SettingsFragment()
            else -> BillListFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    companion object {
        private const val KEY_CURRENT_TAB = "current_tab"
        const val KEY_BILLS_CHANGED = "bills_changed"
        const val EXTRA_OPEN_PENDING_ID = "open_pending_id"
        const val EXTRA_OPEN_PENDING = "open_pending"
    }
}
