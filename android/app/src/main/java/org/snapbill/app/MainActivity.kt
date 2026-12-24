package org.snapbill.app

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatDelegate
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
import org.snapbill.app.ui.update.UpdateCoordinator
import org.snapbill.app.util.formatMoney
import org.snapbill.app.util.StaggeredEntrance

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var activeTab = 0
    private lateinit var updateCoordinator: UpdateCoordinator

    override fun onCreate(savedInstanceState: Bundle?) {
        applyStoredTheme()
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
        updateCoordinator = UpdateCoordinator(this, binding.root)

        showRootTab(activeTab, immediate = true)
        updateDockVisibility()
        window.decorView.post { handleNotificationIntent(intent) }
        if (savedInstanceState == null) {
            window.decorView.postDelayed({ updateCoordinator.checkSilently() }, 900L)
        }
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

    override fun onResume() {
        super.onResume()
        updateCoordinator.resumePendingInstall()
    }

    override fun onDestroy() {
        updateCoordinator.dispose()
        super.onDestroy()
    }

    fun showUpdatePrompt(info: org.snapbill.app.service.UpdateInfo, force: Boolean = true) {
        updateCoordinator.showPrompt(info, force)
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
        val dark = isDarkMode()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    private fun isDarkMode(): Boolean = (resources.configuration.uiMode
        and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES

    private fun applyStoredTheme() {
        val prefs = getSharedPreferences("appearance", MODE_PRIVATE)
        val mode = prefs.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    fun toggleTheme() {
        val prefs = getSharedPreferences("appearance", MODE_PRIVATE)
        val current = prefs.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        val next = if (current == AppCompatDelegate.MODE_NIGHT_YES) {
            AppCompatDelegate.MODE_NIGHT_NO
        } else {
            AppCompatDelegate.MODE_NIGHT_YES
        }
        prefs.edit().putInt("theme_mode", next).apply()
        AppCompatDelegate.setDefaultNightMode(next)
    }

    private fun returnToBills() {
        activeTab = 0
        binding.liquidDock.setSelectedTab(0, animate = false)
        if (supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStackImmediate(
                null,
                androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE
            )
        }
        showRootTab(0, immediate = true)
    }

    fun selectTab(index: Int) {
        val safe = index.coerceIn(0, 2)
        if (safe == activeTab && supportFragmentManager.backStackEntryCount == 0) {
            binding.liquidDock.setSelectedTab(safe)
            updateDockVisibility()
            supportFragmentManager.findFragmentByTag(ROOT_TAGS[safe])
                ?.view
                ?.let(StaggeredEntrance::replay)
            return
        }
        activeTab = safe
        binding.liquidDock.setSelectedTab(safe)
        val existingTarget = supportFragmentManager.findFragmentByTag(ROOT_TAGS[safe])?.view
        if (supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStackImmediate(
                null,
                androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE
            )
        }
        StaggeredEntrance.reset(existingTarget)
        showRootTab(safe, immediate = true)
    }

    private fun showRootTab(index: Int, immediate: Boolean = true) {
        val safe = index.coerceIn(0, ROOT_TAGS.lastIndex)
        val manager = supportFragmentManager
        val tag = ROOT_TAGS[safe]
        val target = manager.findFragmentByTag(tag) ?: when (safe) {
            1 -> InsightsFragment()
            2 -> SettingsFragment()
            else -> BillListFragment()
        }
        val transaction = manager.beginTransaction().setReorderingAllowed(true)
        if (target.isAdded) {
            transaction.show(target).setMaxLifecycle(
                target,
                androidx.lifecycle.Lifecycle.State.RESUMED
            )
        } else {
            transaction.add(R.id.fragmentContainer, target, tag).setMaxLifecycle(
                target,
                androidx.lifecycle.Lifecycle.State.RESUMED
            )
        }
        ROOT_TAGS.forEach { rootTag ->
            val root = manager.findFragmentByTag(rootTag)
            if (root != null && root !== target && root.isAdded && !root.isHidden) {
                transaction.hide(root).setMaxLifecycle(
                    root,
                    androidx.lifecycle.Lifecycle.State.STARTED
                )
            }
        }
        // Hidden roots stay attached; transactions are tiny enough to keep the dock in the same frame.
        if (immediate) transaction.commitNow() else transaction.commit()
        target.view?.let { StaggeredEntrance.playOnce(it, delayMs = 28L) }
        updateDockVisibility()
    }

    fun openDetail(fragment: Fragment) {
        replaceContent(fragment, entranceDelayMs = 36L)
    }

    private fun replaceContent(
        fragment: Fragment,
        tag: String? = null,
        entranceDelayMs: Long = 36L
    ) {
        val transaction = supportFragmentManager.beginTransaction()
        ROOT_TAGS.forEach { rootTag ->
            supportFragmentManager.findFragmentByTag(rootTag)
                ?.takeIf { it.isAdded && !it.isHidden }
                ?.let { root ->
                    transaction.hide(root).setMaxLifecycle(
                        root,
                        androidx.lifecycle.Lifecycle.State.STARTED
                    )
                }
        }
        transaction
            .add(R.id.fragmentContainer, fragment, tag)
            .addToBackStack(null)
            .setReorderingAllowed(true)
            .commit()
        supportFragmentManager.executePendingTransactions()
        fragment.view?.let { StaggeredEntrance.playOnce(it, entranceDelayMs) }
        binding.liquidDock.visibility = View.GONE
    }

    fun openAddBill() {
        openDetail(AddBillFragment.newInstance())
    }

    fun openImageAddBill() {
        if (supportFragmentManager.findFragmentByTag(TAG_IMAGE_ADD) == null) {
            replaceContent(AddBillFragment.newInstance(autoPickImage = true), TAG_IMAGE_ADD)
        }
    }

    private fun openQuickAddSheet() {
        if (supportFragmentManager.findFragmentByTag(TAG_QUICK_ADD) != null) return
        QuickAddSheet().show(supportFragmentManager, TAG_QUICK_ADD)
    }

    private fun updateDockVisibility() {
        val isTabRoot = supportFragmentManager.backStackEntryCount == 0 &&
            ROOT_TAGS.any {
                supportFragmentManager.findFragmentByTag(it)?.let { root ->
                    root.isAdded && !root.isHidden
                } == true
            }
        binding.liquidDock.visibility = if (isTabRoot) View.VISIBLE else View.GONE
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
        private const val TAG_IMAGE_ADD = "image_add"
        private val ROOT_TAGS = arrayOf("root_bills", "root_insights", "root_settings")
    }
}
