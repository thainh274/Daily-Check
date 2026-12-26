package com.thainh.daily.check.feature.calendar.presentation

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.thainh.daily.check.databinding.ItemCalendarEventBinding
import com.thainh.daily.check.feature.calendar.domain.model.CalendarDayDisplayItem
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEvent

class CalendarEventAdapter(
    private val onEdit: (CalendarEvent) -> Unit,
    private val onDelete: (CalendarEvent) -> Unit
) : ListAdapter<CalendarDayDisplayItem, CalendarEventAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemCalendarEventBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemCalendarEventBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            tvTitle.text = item.title
            tvSubtitle.text = item.subtitle
            tvBadge.text = item.badgeText
            runCatching {
                vAccentBar.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(Color.parseColor(item.colorHex))
            }
            val editable = item.editableEvent
            btnDelete.visibility = if (editable != null) View.VISIBLE else View.GONE
            root.setOnClickListener { editable?.let(onEdit) }
            btnDelete.setOnClickListener { editable?.let(onDelete) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<CalendarDayDisplayItem>() {
            override fun areItemsTheSame(oldItem: CalendarDayDisplayItem, newItem: CalendarDayDisplayItem) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: CalendarDayDisplayItem, newItem: CalendarDayDisplayItem) =
                oldItem == newItem
        }
    }
}
