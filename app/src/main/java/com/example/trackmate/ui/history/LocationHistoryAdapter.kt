package com.example.trackmate.ui.history

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.trackmate.R
import com.example.trackmate.data.model.LocationPoint
import com.example.trackmate.databinding.ItemLocationHistoryBinding
import com.example.trackmate.location.LocationTrackingWorker
import com.example.trackmate.util.DateTimeUtils
import java.util.Locale

class LocationHistoryAdapter(
    private val onItemClick: (LocationPoint) -> Unit,
    private val onDeleteClick: (LocationPoint) -> Unit
) : ListAdapter<LocationPoint, LocationHistoryAdapter.LocationViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LocationViewHolder {
        val binding = ItemLocationHistoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return LocationViewHolder(binding)
    }

    override fun onBindViewHolder(holder: LocationViewHolder, position: Int) {
        // List is ordered newest-first; chronological number is (itemCount - position)
        val stopNumber = itemCount - position
        holder.bind(getItem(position), stopNumber)
    }

    inner class LocationViewHolder(
        private val binding: ItemLocationHistoryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(point: LocationPoint, stopNumber: Int) {
            binding.tvIndexBadge.text = "#$stopNumber"
            binding.tvAddress.text = point.address.ifBlank {
                DateTimeUtils.formatCoordinates(point.latitude, point.longitude)
            }
            binding.tvCoordinates.text = String.format(
                Locale.US,
                "%.5f, %.5f  •  ±%.0fm",
                point.latitude,
                point.longitude,
                point.accuracy
            )
            binding.tvTimestamp.text = DateTimeUtils.formatDateTime(point.timestamp)
            binding.tvSourceTag.text = point.source
            val isBackground = point.source == LocationTrackingWorker.SOURCE_BACKGROUND_15M
            binding.tvSourceTag.setBackgroundResource(
                if (isBackground) R.drawable.bg_pill_teal else R.drawable.bg_pill_primary
            )
            binding.tvSourceTag.setTextColor(
                ContextCompat.getColor(
                    binding.root.context,
                    if (isBackground) R.color.tm_on_secondary_container else R.color.tm_on_primary_container
                )
            )

            binding.root.setOnClickListener { onItemClick(point) }
            binding.btnDelete.setOnClickListener { onDeleteClick(point) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<LocationPoint>() {
        override fun areItemsTheSame(oldItem: LocationPoint, newItem: LocationPoint): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: LocationPoint, newItem: LocationPoint): Boolean =
            oldItem == newItem
    }
}

