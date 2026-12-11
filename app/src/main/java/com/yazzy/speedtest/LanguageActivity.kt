package com.yazzy.speedtest

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.yazzy.speedtest.databinding.ActivityLanguageBinding

class LanguageActivity : BaseActivity() {
    private lateinit var binding: ActivityLanguageBinding
    private lateinit var adapter: LanguageAdapter
    private var selectedLanguage: Language? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityLanguageBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.languageActivity) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val fromSettings = intent.getBooleanExtra("from_settings", false)
        if (!fromSettings) {
            binding.btnBack.visibility = View.GONE
        }

        setupRecyclerView()

        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnApply.setOnClickListener {
            selectedLanguage?.let { language ->
                getSharedPreferences("settings", MODE_PRIVATE)
                    .edit()
                    .putBoolean("is_language_selected", true)
                    .apply()

                LocaleHelper.setLocale(this, language.code)

                val intent = Intent(this, MainActivity::class.java)
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                startActivity(intent)
                finish()
            }
        }
    }

    private fun setupRecyclerView() {
        val preferences = getSharedPreferences("settings", MODE_PRIVATE)
        val savedLangCode = preferences.getString("Locale.Helper.Selected.Language", "en") ?: "en"

        val languages = listOf(
            Language(R.string.english, "en", R.drawable.ic_english, savedLangCode == "en"),
            Language(R.string.urdu, "ur", R.drawable.ic_pakistan, savedLangCode == "ur"),
            Language(R.string.spanish, "es", R.drawable.ic_spainsh, savedLangCode == "es"),
            Language(R.string.french, "fr", R.drawable.ic_franch, savedLangCode == "fr"),
            Language(R.string.hindi, "hi", R.drawable.ic_india, savedLangCode == "hi")
        )

        selectedLanguage = languages.firstOrNull { it.isSelected } ?: languages[0]

        adapter = LanguageAdapter(languages) { language ->
            selectedLanguage = language
        }

        binding.rvLanguages.layoutManager = LinearLayoutManager(this)
        binding.rvLanguages.adapter = adapter
    }
}