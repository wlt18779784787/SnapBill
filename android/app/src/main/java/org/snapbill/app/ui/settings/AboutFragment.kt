package org.snapbill.app.ui.settings

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import org.snapbill.app.BuildConfig
import org.snapbill.app.R
import org.snapbill.app.databinding.FragmentAboutBinding
import org.snapbill.app.util.installPressScale

class AboutFragment : Fragment(R.layout.fragment_about) {
    private var _binding: FragmentAboutBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAboutBinding.bind(view)
        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnBack.installPressScale(0.94f)
        binding.versionValue.text = BuildConfig.VERSION_NAME
        binding.versionFooter.text = "版本 ${BuildConfig.VERSION_NAME} · 为每天几秒钟的记录而设计"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
