package com.yazzy.speedtest

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.yazzy.speedtest.databinding.ItemHistoryBinding
import java.text.SimpleDateFormat
import java.util.*

class HistoryAdapter(private val onDeleteClick: (SpeedTestResult) -> Unit) :
    ListAdapter<SpeedTestResult, HistoryAdapter.HistoryViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        return HistoryViewHolder(
            ItemHistoryBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
        )
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class HistoryViewHolder(private val binding: ItemHistoryBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(result: SpeedTestResult) {
            binding.tvDownload.text = String.format("%.1f", result.downloadSpeed)
            binding.tvUpload.text = String.format("%.1f", result.uploadSpeed)
            
            val sdf1 = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            val sdf2 = SimpleDateFormat("HH:mm", Locale.getDefault())
            binding.tvDate.text = "${sdf1.format(Date(result.date))}\n${sdf2.format(Date(result.date))}"
            
            binding.root.setOnLongClickListener {
                onDeleteClick(result)
                true
            }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<SpeedTestResult>() {
        override fun areItemsTheSame(oldItem: SpeedTestResult, newItem: SpeedTestResult): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: SpeedTestResult, newItem: SpeedTestResult): Boolean {
            return oldItem == newItem
        }
    }
}
