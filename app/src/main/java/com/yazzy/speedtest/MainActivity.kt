package com.yazzy.speedtest

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment

class MainActivity : BaseActivity() {

    private lateinit var navController: NavController

    private lateinit var llSpeed: LinearLayout
    private lateinit var llHistory: LinearLayout
    private lateinit var llSettings: LinearLayout

    private lateinit var ivSpeed: ImageView
    private lateinit var tvSpeed: TextView
    private lateinit var ivHistory: ImageView
    private lateinit var tvHistory: TextView
    private lateinit var ivSettings: ImageView
    private lateinit var tvSettings: TextView

    private val activeColor = Color.parseColor("#008CFF")
    private val inactiveColor = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#0D0B2B"))
        )
        setContentView(R.layout.activity_main)

        window.decorView.setBackgroundColor(Color.parseColor("#0D0B2B"))

        val rootView = findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        rootView?.let { root ->
            ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
                val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
                insets
            }
        }

        initViews()

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController

        setupBottomNavigation()

        navController.addOnDestinationChangedListener { _, destination, _ ->
            updateBottomNavUI(destination.id)
        }
    }

    private fun initViews() {
        llSpeed = findViewById(R.id.llSpeed)
        llHistory = findViewById(R.id.llHistory)
        llSettings = findViewById(R.id.llSettings)

        ivSpeed = findViewById(R.id.ivSpeed)
        tvSpeed = findViewById(R.id.tvSpeed)
        ivHistory = findViewById(R.id.ivHistory)
        tvHistory = findViewById(R.id.tvHistory)
        ivSettings = findViewById(R.id.ivSettings)
        tvSettings = findViewById(R.id.tvSettings)
    }

    private fun setupBottomNavigation() {
        llSpeed.setOnClickListener {
            if (navController.currentDestination?.id != R.id.speed_Fragment) {
                navController.navigate(R.id.speed_Fragment)
            }
        }

        llHistory.setOnClickListener {
            if (navController.currentDestination?.id != R.id.historyFragment) {
                navController.navigate(R.id.historyFragment)
            }
        }

        llSettings.setOnClickListener {
            val intent = Intent(this, SettingActivity::class.java)
            startActivity(intent)
        }
    }

    private fun updateBottomNavUI(currentId: Int) {
        resetBottomNavUI()

        when (currentId) {
            R.id.speed_Fragment -> {
                ivSpeed.setColorFilter(activeColor)
                tvSpeed.setTextColor(activeColor)
            }
            R.id.historyFragment -> {
                ivHistory.setColorFilter(activeColor)
                tvHistory.setTextColor(activeColor)
            }
        }
    }

    private fun resetBottomNavUI() {
        ivSpeed.setColorFilter(inactiveColor)
        tvSpeed.setTextColor(inactiveColor)
        ivHistory.setColorFilter(inactiveColor)
        tvHistory.setTextColor(inactiveColor)
        ivSettings.setColorFilter(inactiveColor)
        tvSettings.setTextColor(inactiveColor)
    }
}