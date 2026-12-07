package com.yazzy.speedtest

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pk.farimarwat.speedtest.ApiStatus
import pk.farimarwat.speedtest.MainFragmentViewModel
import pk.farimarwat.speedtest.models.STServer
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URL
import java.util.Collections
import java.util.Locale

class Speed_Fragment : Fragment() {

    private val viewModel: SpeedTestViewModel by activityViewModels()
    private val mainViewModel: MainFragmentViewModel by viewModels()

    private lateinit var speedometerView: SpeedometerView
    private lateinit var tvUploadValue: TextView
    private lateinit var tvDownloadValue: TextView
    private lateinit var tvPingLabel: TextView
    private lateinit var tvJitterLabel: TextView
    private lateinit var btnStart: Button

    private var serverUrl: String? = null
    private var selectedServer: STServer? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_speed_, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        btnStart = view.findViewById(R.id.btnStartTest)
        speedometerView = view.findViewById(R.id.speedometer)
        tvDownloadValue = view.findViewById(R.id.DownloadValue)
        tvUploadValue = view.findViewById(R.id.UploadValues)
        tvPingLabel = view.findViewById(R.id.ms_update)
        tvJitterLabel = view.findViewById(R.id.JitterUnit)

        // Start button ko bottom navigation bar se upar shift karein
        view.post {
            val minTopAllowed = tvPingLabel.bottom + dpToPx(16)
            val gapFromBottom = view.height - btnStart.bottom
            val desiredGap = dpToPx(56)
            if (gapFromBottom < desiredGap) {
                val maxPossibleShift = (btnStart.top - minTopAllowed).coerceAtLeast(0)
                val shiftUp = minOf(desiredGap - gapFromBottom, maxPossibleShift)
                btnStart.translationY = -shiftUp.toFloat()
            }
        }

        // Show 00.00 instead of --- on screen open
        resetUI()

        mainViewModel.loadServers()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                mainViewModel.mListSTServer.collect { state ->
                    when (state) {
                        is ApiStatus.Success -> {
                            val sortedServers = state.data
                                .filter { !it.url.isNullOrBlank() }
                                .sortedBy { it.distance }
                            selectedServer = sortedServers.firstOrNull()
                            serverUrl = selectedServer?.url
                            Log.d("servers", "Best Server: ${selectedServer?.sponsor} (${selectedServer?.distance} km)")
                        }
                        is ApiStatus.Error -> {
                            Log.d("servers", "Error: ${state.message}, using fallback")
                            serverUrl = "https://speed.cloudflare.com/__up"
                        }
                        ApiStatus.Loading -> Log.d("servers", "Loading...")
                    }
                }
            }
        }

        btnStart.setOnClickListener {
            val url = serverUrl
            if (url != null) {
                speedometerView.applyTestingColors()
                viewModel.startDownload(url)
            } else {
                Toast.makeText(requireContext(), "Finding best server...", Toast.LENGTH_SHORT).show()
                mainViewModel.loadServers()
            }
        }

        viewModel.downloadSpeed.observe(viewLifecycleOwner) { speed ->
            tvDownloadValue.text = formatSpeed(speed)
            speedometerView.animateSpeed(speed.toFloat())
        }

        viewModel.uploadSpeed.observe(viewLifecycleOwner) { speed ->
            tvUploadValue.text = formatSpeed(speed)
            speedometerView.animateSpeed(speed.toFloat())
        }

        viewModel.ping.observe(viewLifecycleOwner) {
            tvPingLabel.text = "$it"
        }

        viewModel.jitter.observe(viewLifecycleOwner) {
            tvJitterLabel.text = "$it"
        }

        viewModel.status.observe(viewLifecycleOwner) { phase ->
            if (viewModel.isTesting.value == true && !phase.isNullOrBlank()) {
                btnStart.text = phase
            }
        }

        viewModel.uploadCompleted.observe(viewLifecycleOwner) { completed ->
            if (completed == true) {
                speedometerView.applyDefaultColors()
                showResultBottomSheet()
                viewModel.resetUploadEvent()
            }
        }

        viewModel.isTesting.observe(viewLifecycleOwner) { isTesting ->
            btnStart.isEnabled = !isTesting
            if (!isTesting) {
                btnStart.text = getString(R.string.start_btn)
            }
        }
    }

    private fun formatSpeed(speed: Double): String {
        return String.format(Locale.US, "%05.2f", speed)
    }

    override fun onDestroyView() {
        viewModel.stopTest()
        resetUI()
        super.onDestroyView()
    }

    private fun resetUI() {
        if (::btnStart.isInitialized) {
            btnStart.isEnabled = true
            btnStart.text = getString(R.string.start_btn)
        }

        if (::speedometerView.isInitialized) {
            speedometerView.reset()
        }

        if (::tvDownloadValue.isInitialized) tvDownloadValue.text = "00.00"
        if (::tvUploadValue.isInitialized) tvUploadValue.text = "00.00"
        if (::tvPingLabel.isInitialized) tvPingLabel.text = "0"
        if (::tvJitterLabel.isInitialized) tvJitterLabel.text = "0"
    }

    private fun showResultBottomSheet() {
        val context = requireContext()
        val dialog = BottomSheetDialog(context)
        val sheetView = layoutInflater.inflate(R.layout.layout_bottom_sheet, null)

        val tvDownloadSheet = sheetView.findViewById<TextView>(R.id.tvDownloadValue)
        val tvUploadSheet = sheetView.findViewById<TextView>(R.id.tvUploadValue)
        val tvPingSheet = sheetView.findViewById<TextView>(R.id.tvPing)
        val tvJitterSheet = sheetView.findViewById<TextView>(R.id.tvJitter)
        val btnRestartSheet = sheetView.findViewById<Button>(R.id.btnRestart)
        val tvServerName = sheetView.findViewById<TextView>(R.id.tvServerName)
        val tvDeviceName = sheetView.findViewById<TextView>(R.id.tvDeviceName)
        val tvInternal = sheetView.findViewById<TextView>(R.id.tvInternal)
        val tvExternal = sheetView.findViewById<TextView>(R.id.tvExternal)

        val dl = viewModel.downloadSpeed.value ?: 0.0
        val ul = viewModel.uploadSpeed.value ?: 0.0
        val pingVal = viewModel.ping.value ?: 0
        val jitterVal = viewModel.jitter.value ?: 0

        val manufacturer = android.os.Build.MANUFACTURER
        tvDeviceName.text = manufacturer.lowercase()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

        val connectivityManager =
            context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
                    as android.net.ConnectivityManager
        val network = connectivityManager.activeNetwork
        val capabilities = connectivityManager.getNetworkCapabilities(network)

        val rawIsp = when {
            capabilities?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) == true -> {
                val telephonyManager = context
                    .getSystemService(android.content.Context.TELEPHONY_SERVICE)
                        as android.telephony.TelephonyManager
                telephonyManager.networkOperatorName ?: "Cellular"
            }
            capabilities?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true -> {
                mainViewModel.mSTProvider.value?.isp ?: "WiFi"
            }
            else -> mainViewModel.mSTProvider.value?.isp ?: "Unknown"
        }

        tvServerName.text = rawIsp.split('(', '-', ',', '/')[0].trim()

        tvDownloadSheet.text = formatSpeed(dl)
        tvUploadSheet.text = formatSpeed(ul)
        tvPingSheet.text = "Ping ms $pingVal"
        tvJitterSheet.text = "Jitter ms $jitterVal"

        tvInternal.text = "Internal IP: ${getInternalIpAddress()}"

        lifecycleScope.launch {
            val externalIp = getExternalIpAddress()
            tvExternal.text = "External IP: $externalIp"
        }

        sheetView.findViewById<ImageView>(R.id.btnClose).setOnClickListener {
            dialog.dismiss()
        }

        btnRestartSheet.setOnClickListener {
            dialog.dismiss()
            btnStart.performClick()
        }

        val statusCard = createSpeedStatusCard(dl, ul)
        attachStatusCardSafely(dialog, sheetView, statusCard)

        dialog.show()
    }

    private fun attachStatusCardSafely(
        dialog: BottomSheetDialog,
        sheetView: View,
        statusCard: View
    ) {
        when {
            sheetView is LinearLayout -> {
                val insertIndex = if (sheetView.childCount > 1) 1 else 0
                sheetView.addView(statusCard, insertIndex)
                dialog.setContentView(sheetView)
            }
            sheetView is ViewGroup && sheetView.childCount == 1 && sheetView.getChildAt(0) is LinearLayout -> {
                val inner = sheetView.getChildAt(0) as LinearLayout
                val insertIndex = if (inner.childCount > 1) 1 else 0
                inner.addView(statusCard, insertIndex)
                dialog.setContentView(sheetView)
            }
            else -> {
                val wrapper = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundColor(Color.TRANSPARENT)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
                val lp = statusCard.layoutParams as LinearLayout.LayoutParams
                lp.setMargins(dpToPx(16), 0, dpToPx(16), dpToPx(10))
                statusCard.layoutParams = lp
                wrapper.addView(statusCard)
                wrapper.addView(sheetView)
                dialog.setContentView(wrapper)

                dialog.setOnShowListener {
                    val bottomSheet = dialog.findViewById<View>(
                        com.google.android.material.R.id.design_bottom_sheet
                    )
                    bottomSheet?.setBackgroundColor(Color.TRANSPARENT)
                }
            }
        }

        statusCard.alpha = 0f
        statusCard.scaleX = 0.9f
        statusCard.scaleY = 0.9f
        statusCard.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(450L)
            .setStartDelay(120L)
            .setInterpolator(OvershootInterpolator(1.2f))
            .start()
    }

    private fun createSpeedStatusCard(downloadMbps: Double, uploadMbps: Double): LinearLayout {
        val context = requireContext()

        val (title, subtitle, startColor, endColor, strokeColor) = when {
            downloadMbps >= 50.0 -> SpeedBannerStyle(
                "🚀 Wah! Ultra Fast Internet",
                "4K streaming, online gaming & ultra-fast uploads ready!",
                "#1A00E676", "#2600B0FF", "#00E5FF"
            )
            downloadMbps >= 20.0 -> SpeedBannerStyle(
                "⚡ Fast Internet!",
                "Smooth HD streaming, video calls & fast browsing.",
                "#1A008CFF", "#266497F8", "#008CFF"
            )
            downloadMbps >= 5.0 -> SpeedBannerStyle(
                "👍 Good Internet",
                "Great for social media, browsing & standard video.",
                "#1AFFB300", "#26FF8F00", "#FFB300"
            )
            downloadMbps > 0.0 -> SpeedBannerStyle(
                "🐢 Ohh! Slow Internet",
                "Speed is low. Try moving closer to Wi-Fi or checking signal.",
                "#1AFF5252", "#26FF1744", "#FF5252"
            )
            else -> SpeedBannerStyle(
                "⚠️ Very Weak Connection",
                "Could not detect usable speed. Check your network.",
                "#1AFF5252", "#26B71C1C", "#FF5252"
            )
        }

        val bg = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor(startColor), Color.parseColor(endColor))
        ).apply {
            cornerRadius = dpToPx(16).toFloat()
            setStroke(dpToPx(1), Color.parseColor(strokeColor))
            setColor(Color.parseColor("#18173D"))
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = bg
            setPadding(dpToPx(16), dpToPx(12), dpToPx(16), dpToPx(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(dpToPx(16), dpToPx(8), dpToPx(16), dpToPx(8))
            }
        }

        val tvTitle = TextView(context).apply {
            text = title
            setTextColor(Color.parseColor(strokeColor))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        val tvSubtitle = TextView(context).apply {
            text = "$subtitle  (${formatSpeed(downloadMbps)} ↓ / ${formatSpeed(uploadMbps)} ↑ Mbps)"
            setTextColor(Color.parseColor("#D8D8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            setPadding(0, dpToPx(4), 0, 0)
        }

        card.addView(tvTitle)
        card.addView(tvSubtitle)
        return card
    }

    private data class SpeedBannerStyle(
        val title: String,
        val subtitle: String,
        val startColor: String,
        val endColor: String,
        val strokeColor: String
    )

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun getInternalIpAddress(): String {
        return try {
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            var ipAddress = "Unknown"
            for (intf in interfaces) {
                val addrs = Collections.list(intf.inetAddresses)
                for (addr in addrs) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        ipAddress = addr.hostAddress ?: "Unknown"
                        break
                    }
                }
                if (ipAddress != "Unknown") break
            }
            ipAddress
        } catch (ex: Exception) {
            "Unknown"
        }
    }

    private suspend fun getExternalIpAddress(): String {
        return withContext(Dispatchers.IO) {
            try {
                URL("https://api.ipify.org").readText()
            } catch (e: Exception) {
                "Unknown"
            }
        }
    }
}