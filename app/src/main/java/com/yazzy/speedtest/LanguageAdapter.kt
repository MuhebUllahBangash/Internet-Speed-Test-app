package com.yazzy.speedtest

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RadioButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class LanguageAdapter(
    private val languages: List<Language>,
    private val onLanguageSelected: (Language) -> Unit
) : RecyclerView.Adapter<LanguageAdapter.LanguageViewHolder>() {

    private var selectedPosition = languages.indexOfFirst { it.isSelected }

    inner class LanguageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imgFlag: ImageView = itemView.findViewById(R.id.imgFlag)
        private val txtLanguage: TextView = itemView.findViewById(R.id.txtLanguage)
        private val radioButton: RadioButton = itemView.findViewById(R.id.radioButton)

        fun bind(language: Language, position: Int) {
            imgFlag.setImageResource(language.flagResId)
            txtLanguage.setText(language.nameResId)

            radioButton.isChecked = position == selectedPosition

            itemView.setOnClickListener {
                if (selectedPosition != position) {
                    val previousPosition = selectedPosition
                    selectedPosition = position

                    if (previousPosition != -1) {
                        languages[previousPosition].isSelected = false
                    }
                    languages[selectedPosition].isSelected = true

                    notifyDataSetChanged()
                    onLanguageSelected(languages[selectedPosition])
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LanguageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.activity_language_item, parent, false)
        return LanguageViewHolder(view)
    }

    override fun onBindViewHolder(holder: LanguageViewHolder, position: Int) {
        holder.bind(languages[position], position)
    }

    override fun getItemCount(): Int = languages.size
}