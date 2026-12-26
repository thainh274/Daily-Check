package com.thainh.daily.check.feature.language.presentation

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.thainh.daily.check.R
import com.thainh.daily.check.core.locale.AppLanguage
import com.thainh.daily.check.core.ui.setOnClickBounceListener
import com.thainh.daily.check.databinding.ItemLanguageBinding

class LanguageAdapter(
    private val items: List<AppLanguage>,
    private var selectedCode: String,
    private val onSelected: (AppLanguage) -> Unit
) : RecyclerView.Adapter<LanguageAdapter.VH>() {

    inner class VH(val binding: ItemLanguageBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemLanguageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun getItemCount(): Int = items.size

    fun updateSelected(code: String) {
        selectedCode = code
        notifyDataSetChanged()
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val lang = items[position]
        val ctx = holder.itemView.context
        val isSelected = lang.code == selectedCode

        with(holder.binding) {
            ivFlag.setImageResource(lang.flagRes)
            tvLanguageName.text = lang.nativeName
            tvLanguageSub.text = if (lang == AppLanguage.DEFAULT) {
                "${lang.englishName} · ${ctx.getString(R.string.default_badge)}"
            } else {
                lang.englishName
            }
            rbSelected.isChecked = isSelected

            if (isSelected) {
                containerLanguage.setBackgroundResource(R.drawable.bg_language_item_selected)
                tvLanguageName.setTextColor(Color.WHITE)
                tvLanguageSub.setTextColor(Color.parseColor("#E0E7FF"))
                rbSelected.buttonTintList = ColorStateList.valueOf(Color.WHITE)
            } else {
                containerLanguage.setBackgroundResource(R.drawable.bg_language_item)
                tvLanguageName.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                tvLanguageSub.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                rbSelected.buttonTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(ctx, R.color.text_muted)
                )
            }

            root.setOnClickBounceListener {
                onSelected(lang)
            }
        }
    }
}
