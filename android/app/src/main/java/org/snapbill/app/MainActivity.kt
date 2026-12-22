package org.snapbill.app

import android.os.Bundle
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
    private var imeVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyInsets()

        binding.liquidNav.onSelectTab = { slot ->
            val bills = supportFragmentManager.findFragmentById(R.id.fragmentContainer) as? BillListFragment
            bills?.selectBillView(category = slot == 2)
        }
        binding.liquidNav.onAddClick = { openAddBill() }

        supportFragmentManager.addOnBackStackChangedListener {
            updateNavVisibility()
        }

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, BillListFragment())
                .commit()
        }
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

    fun syncBillView(category: Boolean) {
        binding.liquidNav.setSelectedTab(if (category) 2 else 0)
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

    /** Keep bills as the root so Back from settings restores the previous bill view. */
    fun selectTab(tabId: Int) {
        supportFragmentManager.popBackStack(
            null,
            androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE
        )
        if (tabId == R.id.nav_settings) openDetail(SettingsFragment())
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

    companion object {
        const val KEY_BILLS_CHANGED = "bills_changed"
        const val EXTRA_OPEN_PENDING_ID = "open_pending_id"
        const val EXTRA_OPEN_PENDING = "open_pending"
    }
}
