package com.fasting.ketone.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.fasting.ketone.R
import com.fasting.ketone.databinding.FragmentFastingBinding
import com.fasting.ketone.viewmodel.FastingViewModel

class FastingFragment : Fragment() {
    private var _binding: FragmentFastingBinding? = null
    private val binding get() = _binding!!
    private val viewModel: FastingViewModel by activityViewModels()
    private val handler = Handler(Looper.getMainLooper())
    private var tickRunnable: Runnable? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentFastingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.activeFast.observe(viewLifecycleOwner) { fast ->
            if (fast != null) {
                binding.btnStartStop.text = getString(R.string.stop_fast)
                binding.btnStartStop.setIconResource(R.drawable.ic_stop)
                binding.tvStatus.text = getString(R.string.fasting_active)
                binding.tvStatus.setTextColor(requireContext().getColor(R.color.green_500))
                startTicker(fast.startTime)
            } else {
                binding.btnStartStop.text = getString(R.string.start_fast)
                binding.btnStartStop.setIconResource(R.drawable.ic_play)
                binding.tvStatus.text = getString(R.string.not_fasting)
                binding.tvStatus.setTextColor(requireContext().getColor(R.color.gray_500))
                stopTicker()
                binding.tvTimer.text = getString(R.string.timer_zero)
            }
        }

        viewModel.elapsedSeconds.observe(viewLifecycleOwner) { seconds ->
            binding.tvTimer.text = formatDuration(seconds)
        }

        binding.btnStartStop.setOnClickListener {
            val isActive = viewModel.activeFast.value != null
            if (isActive) viewModel.stopFast() else viewModel.startFast()
        }
    }

    private fun startTicker(startTime: Long) {
        stopTicker()
        tickRunnable = object : Runnable {
            override fun run() {
                viewModel.tick(startTime)
                handler.postDelayed(this, 1000)
            }
        }.also { handler.post(it) }
    }

    private fun stopTicker() {
        tickRunnable?.let { handler.removeCallbacks(it) }
        tickRunnable = null
    }

    private fun formatDuration(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return "%02d:%02d:%02d".format(h, m, s)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        stopTicker()
        _binding = null
    }
}
