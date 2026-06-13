package com.fasting.ketone.ui

import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.fasting.ketone.databinding.FragmentHistoryBinding
import com.fasting.ketone.viewmodel.FastingViewModel
import com.fasting.ketone.viewmodel.KetoneViewModel

class HistoryFragment : Fragment() {
    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!
    private val fastingViewModel: FastingViewModel by activityViewModels()
    private val ketoneViewModel: KetoneViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val fastAdapter = FastHistoryAdapter { fast -> fastingViewModel.deleteFast(fast) }
        val ketoneAdapter = KetoneHistoryAdapter { entry -> ketoneViewModel.deleteReading(entry) }

        binding.rvFasts.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = fastAdapter
        }
        binding.rvKetones.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = ketoneAdapter
        }

        fastingViewModel.allFasts.observe(viewLifecycleOwner) { fasts ->
            fastAdapter.submitList(fasts)
            binding.tvNoFasts.visibility = if (fasts.isEmpty()) View.VISIBLE else View.GONE
        }

        ketoneViewModel.allReadings.observe(viewLifecycleOwner) { readings ->
            ketoneAdapter.submitList(readings)
            binding.tvNoKetones.visibility = if (readings.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
