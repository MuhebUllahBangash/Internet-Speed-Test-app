package com.yazzy.speedtest

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Window
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class SettingActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setting)

        val rootLayout = findViewById<androidx.constraintlayout.widget.ConstraintLayout>(R.id.settingActivity)
        if (rootLayout != null) {
            ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { v, insets ->
                val cutout = insets.getInsets((WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()))
                v.setPadding(cutout.left, cutout.top, cutout.right, cutout.bottom)
                insets
            }
        }

        findViewById<ImageView>(R.id.setting_back).setOnClickListener {
            finish()
        }

        findViewById<LinearLayout>(R.id.btnRateUs).setOnClickListener {
            showRatingDialog()
        }

        findViewById<LinearLayout>(R.id.btnLanguages).setOnClickListener {
            val intent = Intent(this, LanguageActivity::class.java)
            intent.putExtra("from_settings", true)
            startActivity(intent)
        }

        findViewById<LinearLayout>(R.id.btnPrivacy).setOnClickListener {
            val url = "https://sites.google.com/view/internet-speed-testing-app"
            val intent = Intent(Intent.ACTION_VIEW, url.toUri())
            startActivity(intent)
        }

        findViewById<LinearLayout>(R.id.btnShareapp).setOnClickListener {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, getString(R.string.app_name))
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Check out the Speed Test app: https://play.google.com/store/apps/details?id=$packageName"
                )
            }
            startActivity(Intent.createChooser(shareIntent, "Share via"))
        }

        findViewById<LinearLayout>(R.id.btnFeedBack).setOnClickListener {
            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = "mailto:".toUri()
                putExtra(Intent.EXTRA_EMAIL, arrayOf("muheb.playstore@gmail.com"))
                putExtra(Intent.EXTRA_SUBJECT, "Feedback for ${getString(R.string.app_name)}")
            }
            try {
                startActivity(Intent.createChooser(emailIntent, "Send Feedback"))
            } catch (e: Exception) {
                Toast.makeText(this, "No email app found", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showRatingDialog() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(true)
        dialog.setContentView(R.layout.activity_dialog_rating)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val btnRate = dialog.findViewById<Button>(R.id.btnRate)
        val btnNo = dialog.findViewById<Button>(R.id.btnNo)

        btnRate.setOnClickListener {
            val uri = "market://details?id=$packageName".toUri()
            val goToMarket = Intent(Intent.ACTION_VIEW, uri)
            goToMarket.addFlags(
                Intent.FLAG_ACTIVITY_NO_HISTORY or
                    Intent.FLAG_ACTIVITY_NEW_DOCUMENT or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            )
            try {
                startActivity(goToMarket)
            } catch (e: Exception) {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        "http://play.google.com/store/apps/details?id=$packageName".toUri()
                    )
                )
            }
            dialog.dismiss()
        }

        btnNo.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }
}