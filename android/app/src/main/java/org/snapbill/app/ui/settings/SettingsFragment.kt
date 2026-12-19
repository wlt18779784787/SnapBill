package org.snapbill.app.ui.settings

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import org.snapbill.app.BuildConfig
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.databinding.FragmentSettingsBinding

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSettingsBinding.bind(view)
        binding.versionText.text = "版本 ${BuildConfig.VERSION_NAME}"
        binding.rowModelConfig.setOnClickListener {
            (activity as? MainActivity)?.openDetail(ModelSettingsFragment())
        }
    }

    override fun onResume() {
        super.onResume()
        binding.currentModelSummary.text =
            "当前模型：${ModelConfigStore.currentModelDisplayName()}"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
