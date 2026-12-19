package org.snapbill.app

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import org.snapbill.app.databinding.ActivityMainBinding
import org.snapbill.app.ui.bills.BillListFragment
import org.snapbill.app.ui.home.HomeFragment
import org.snapbill.app.ui.settings.SettingsFragment
import org.snapbill.app.ui.stats.StatsFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var currentTabId: Int = R.id.nav_home

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyInsets()

        binding.bottomNav.setOnItemSelectedListener { item ->
            if (item.itemId != currentTabId) {
                currentTabId = item.itemId
                supportFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
                replaceTab(item.itemId)
            }
            true
        }

        supportFragmentManager.addOnBackStackChangedListener {
            val showNav = supportFragmentManager.backStackEntryCount == 0
            binding.bottomNavContainer.visibility = if (showNav) View.VISIBLE else View.GONE
        }

        if (savedInstanceState == null) {
            replaceTab(R.id.nav_home)
        } else {
            currentTabId = savedInstanceState.getInt(KEY_CURRENT_TAB, R.id.nav_home)
            binding.bottomNav.selectedItemId = currentTabId
            binding.bottomNavContainer.visibility =
                if (supportFragmentManager.backStackEntryCount == 0) View.VISIBLE else View.GONE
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
            insets
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
    }

    /** Switch to a bottom tab (also closes any opened detail pages). */
    fun selectTab(tabId: Int) {
        supportFragmentManager.popBackStack(
            null,
            androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE
        )
        binding.bottomNavContainer.visibility = View.VISIBLE
        if (binding.bottomNav.selectedItemId == tabId) {
            currentTabId = tabId
            replaceTab(tabId)
        } else {
            binding.bottomNav.selectedItemId = tabId
        }
    }

    /** Open a full-screen detail page; bottom navigation is hidden and back returns. */
    fun openDetail(fragment: Fragment) {
        binding.bottomNavContainer.visibility = View.GONE
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .addToBackStack(null)
            .commit()
    }

    private fun replaceTab(tabId: Int) {
        val fragment: Fragment = when (tabId) {
            R.id.nav_bills -> BillListFragment()
            R.id.nav_stats -> StatsFragment()
            R.id.nav_settings -> SettingsFragment()
            else -> HomeFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    companion object {
        private const val KEY_CURRENT_TAB = "current_tab"
    }
}
