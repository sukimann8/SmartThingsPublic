package com.fasting.ketone.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.fasting.ketone.R
import com.fasting.ketone.data.FastEntry
import com.fasting.ketone.databinding.ItemFastBinding
import java.text.SimpleDateFormat
import java.util.*

class FastHistoryAdapter(private val onDelete: (FastEntry) -> Unit) :
    ListAdapter<FastEntry, FastHistoryAdapter.ViewHolder>(DIFF) {

    private val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())

    inner class ViewHolder(private val binding: ItemFastBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(fast: FastEntry) {
            binding.tvDate.text = fmt.format(Date(fast.startTime))
            val duration = fast.durationMillis
            if (duration != null) {
                val h = duration / 3600000
                val m = (duration % 3600000) / 60000
                binding.tvDuration.text = binding.root.context.getString(R.string.fast_duration, h, m)
                binding.tvStatus.text = binding.root.context.getString(R.string.completed)
                binding.tvStatus.setTextColor(binding.root.context.getColor(R.color.green_500))
            } else {
                binding.tvDuration.text = binding.root.context.getString(R.string.in_progress)
                binding.tvStatus.text = binding.root.context.getString(R.string.active)
                binding.tvStatus.setTextColor(binding.root.context.getColor(R.color.orange_500))
            }
            binding.btnDelete.setOnClickListener { onDelete(fast) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemFastBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) =
        holder.bind(getItem(position))

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<FastEntry>() {
            override fun areItemsTheSame(a: FastEntry, b: FastEntry) = a.id == b.id
            override fun areContentsTheSame(a: FastEntry, b: FastEntry) = a == b
        }
    }
}
