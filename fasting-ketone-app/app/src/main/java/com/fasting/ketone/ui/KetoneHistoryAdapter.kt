package com.fasting.ketone.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.fasting.ketone.R
import com.fasting.ketone.data.KetoneEntry
import com.fasting.ketone.databinding.ItemKetoneBinding
import java.text.SimpleDateFormat
import java.util.*

class KetoneHistoryAdapter(private val onDelete: (KetoneEntry) -> Unit) :
    ListAdapter<KetoneEntry, KetoneHistoryAdapter.ViewHolder>(DIFF) {

    private val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())

    inner class ViewHolder(private val binding: ItemKetoneBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(entry: KetoneEntry) {
            binding.tvDate.text = fmt.format(Date(entry.timestamp))
            binding.tvLevel.text = binding.root.context.getString(R.string.mmol_value, entry.levelMmol)
            binding.tvZone.text = entry.zone.label
            binding.tvZone.setTextColor(binding.root.context.getColor(entry.zone.colorRes))
            if (entry.note.isNotEmpty()) {
                binding.tvNote.text = entry.note
                binding.tvNote.visibility = ViewGroup.VISIBLE
            } else {
                binding.tvNote.visibility = ViewGroup.GONE
            }
            binding.btnDelete.setOnClickListener { onDelete(entry) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemKetoneBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) =
        holder.bind(getItem(position))

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<KetoneEntry>() {
            override fun areItemsTheSame(a: KetoneEntry, b: KetoneEntry) = a.id == b.id
            override fun areContentsTheSame(a: KetoneEntry, b: KetoneEntry) = a == b
        }
    }
}
