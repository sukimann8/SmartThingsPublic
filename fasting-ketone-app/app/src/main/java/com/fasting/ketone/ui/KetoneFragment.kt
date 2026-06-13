package com.fasting.ketone.ui

import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.fasting.ketone.R
import com.fasting.ketone.databinding.FragmentKetoneBinding
import com.fasting.ketone.viewmodel.KetoneViewModel

class KetoneFragment : Fragment() {
    private var _binding: FragmentKetoneBinding? = null
    private val binding get() = _binding!!
    private val viewModel: KetoneViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentKetoneBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.latestReading.observe(viewLifecycleOwner) { entry ->
            if (entry != null) {
                binding.tvLatestLevel.text = getString(R.string.mmol_value, entry.levelMmol)
                binding.tvLatestZone.text = entry.zone.label
                binding.tvLatestZone.setTextColor(requireContext().getColor(entry.zone.colorRes))
                binding.cardLatest.visibility = View.VISIBLE
            } else {
                binding.cardLatest.visibility = View.GONE
            }
        }

        binding.btnLogKetone.setOnClickListener {
            val input = binding.etKetoneLevel.text.toString()
            val level = input.toFloatOrNull()
            if (level == null || level < 0f || level > 20f) {
                binding.etKetoneLevel.error = getString(R.string.invalid_ketone)
                return@setOnClickListener
            }
            val note = binding.etNote.text.toString().trim()
            viewModel.addReading(level, note)
            binding.etKetoneLevel.text?.clear()
            binding.etNote.text?.clear()
            Toast.makeText(requireContext(), getString(R.string.reading_saved), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
