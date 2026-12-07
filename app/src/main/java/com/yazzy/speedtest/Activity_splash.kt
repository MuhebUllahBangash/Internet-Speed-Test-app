package com.yazzy.speedtest

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import kotlin.math.cos
import kotlin.math.sin

class Activity_splash : BaseActivity() {

    private val runningAnimators = mutableListOf<ValueAnimator>()
    private var floatAnimatorSet: AnimatorSet? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#0D0B2B"))
        )
        setContentView(R.layout.activity_splash)
        applyVisibleWhiteSystemBars()

        val btnGetStarted = findViewById<Button>(R.id.btnGetStarted)
        val contentRoot = findViewById<ViewGroup>(android.R.id.content)
        val xmlRoot = contentRoot.getChildAt(0)

        xmlRoot?.post {
            // Purana static "SPEED TEST" hide kar dein (background glow & button safe rahenge)
            hideOldCenterLogo(xmlRoot, btnGetStarted.id, xmlRoot.height)
            // Naya 3D word-by-word animated "Internet Speed Test" add karein
            setup3DSplashCenterpiece(contentRoot)
        }

        btnGetStarted.setOnClickListener {
            val prefs = getSharedPreferences("settings", MODE_PRIVATE)
            val isLanguageSelected = prefs.getBoolean("is_language_selected", false)

            val nextIntent = if (!isLanguageSelected) {
                Intent(this, LanguageActivity::class.java)
            } else {
                Intent(this, MainActivity::class.java)
            }

            startActivity(nextIntent)
            finish()
        }

        // GET STARTED button slide-up animation
        btnGetStarted.alpha = 0f
        btnGetStarted.translationY = 130f
        btnGetStarted.scaleX = 0.88f
        btnGetStarted.scaleY = 0.88f
        btnGetStarted.animate()
            .alpha(1f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(650L)
            .setStartDelay(1550L)
            .setInterpolator(OvershootInterpolator(1.1f))
            .start()
    }

    private fun hideOldCenterLogo(view: View, btnId: Int, rootHeight: Int) {
        if (view.id == btnId) return

        if (view is TextView) {
            view.visibility = View.INVISIBLE
            return
        }

        if (view is ImageView) {
            // Sirf center wale logo ko hide karein, top-right background glow ko nahi
            val inCenterBand = view.top > rootHeight * 0.18f && view.bottom < rootHeight * 0.78f
            if (inCenterBand) {
                view.visibility = View.INVISIBLE
            }
            return
        }

        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                hideOldCenterLogo(view.getChildAt(i), btnId, rootHeight)
            }
        }
    }

    private fun setup3DSplashCenterpiece(contentRoot: ViewGroup) {
        val density = resources.displayMetrics.density
        val cameraDist = 14000f * density

        val overlayContainer = FrameLayout(this).apply {
            isClickable = false
            isFocusable = false
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val centerStack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            clipChildren = false
            clipToPadding = false
            cameraDistance = cameraDist
            setPadding(dpToPx(24), 0, dpToPx(24), dpToPx(110))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        // 1. Glowing 3D Speedometer Emblem
        val gaugeView = NeonGaugeEmblemView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dpToPx(118), dpToPx(118)).apply {
                bottomMargin = dpToPx(16)
            }
            cameraDistance = cameraDist
            alpha = 0f
            scaleX = 0.4f
            scaleY = 0.4f
            rotationY = -90f
        }

        // 2. Word 1: INTERNET
        val tvInternet = TextView(this).apply {
            text = "INTERNET"
            setTextColor(Color.parseColor("#80E5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.35f
            gravity = Gravity.CENTER
            setShadowLayer(18f, 0f, 6f, Color.parseColor("#9900B0FF"))
            cameraDistance = cameraDist
            alpha = 0f
            scaleX = 0.5f
            scaleY = 0.5f
            rotationX = -85f
            translationY = -40f
        }

        // 3. Word 2: SPEED (3D Gradient + Shimmer)
        val tvSpeed = TextView(this).apply {
            text = "SPEED"
            setTextColor(Color.parseColor("#008CFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 52f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            letterSpacing = 0.08f
            gravity = Gravity.CENTER
            setPadding(dpToPx(12), dpToPx(2), dpToPx(12), 0)
            setShadowLayer(24f, 4f, 10f, Color.parseColor("#AA6A00FF"))
            cameraDistance = cameraDist
            alpha = 0f
            scaleX = 0.45f
            scaleY = 0.45f
            rotationY = -75f
            rotationX = 35f
            translationX = -90f
        }

        // 4. Word 3: TEST (3D Depth White + Cyan Glow)
        val tvTest = TextView(this).apply {
            text = "TEST"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 48f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            letterSpacing = 0.14f
            gravity = Gravity.CENTER
            setPadding(dpToPx(12), 0, dpToPx(12), dpToPx(6))
            setShadowLayer(22f, -4f, 10f, Color.parseColor("#99008CFF"))
            cameraDistance = cameraDist
            alpha = 0f
            scaleX = 0.45f
            scaleY = 0.45f
            rotationY = 75f
            rotationX = -35f
            translationX = 90f
        }

        // 5. Sexy Glowing Pill Badge
        val badgeBg = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#2200E5FF"), Color.parseColor("#269C4DFF"))
        ).apply {
            cornerRadius = dpToPx(24).toFloat()
            setStroke(dpToPx(1), Color.parseColor("#5500E5FF"))
        }

        val tvTagline = TextView(this).apply {
            text = "⚡  Wi-Fi  •  4G  •  5G Analyzer"
            setTextColor(Color.parseColor("#D9E8FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.06f
            gravity = Gravity.CENTER
            background = badgeBg
            setPadding(dpToPx(18), dpToPx(7), dpToPx(18), dpToPx(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(14)
            }
            alpha = 0f
            translationY = 40f
            scaleX = 0.85f
            scaleY = 0.85f
        }

        centerStack.addView(gaugeView)
        centerStack.addView(tvInternet)
        centerStack.addView(tvSpeed)
        centerStack.addView(tvTest)
        centerStack.addView(tvTagline)
        overlayContainer.addView(centerStack)
        contentRoot.addView(overlayContainer)

        // --- ONE BY ONE 3D ANIMATIONS ---

        // Step 1: 3D Gauge pop-in (100ms)
        gaugeView.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .rotationY(0f)
            .setDuration(750L)
            .setStartDelay(100L)
            .setInterpolator(OvershootInterpolator(1.3f))
            .withEndAction {
                gaugeView.startNeedleSweep()
            }
            .start()

        // Step 2: Word 1 "INTERNET" 3D flip (350ms)
        tvInternet.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .rotationX(0f)
            .translationY(0f)
            .setDuration(650L)
            .setStartDelay(350L)
            .setInterpolator(OvershootInterpolator(1.35f))
            .start()

        // Step 3: Word 2 "SPEED" 3D flip (750ms)
        tvSpeed.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .rotationY(0f)
            .rotationX(0f)
            .translationX(0f)
            .setDuration(720L)
            .setStartDelay(750L)
            .setInterpolator(OvershootInterpolator(1.25f))
            .withEndAction {
                startShimmerOnText(tvSpeed)
            }
            .start()

        // Step 4: Word 3 "TEST" 3D flip (1150ms)
        tvTest.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .rotationY(0f)
            .rotationX(0f)
            .translationX(0f)
            .setDuration(720L)
            .setStartDelay(1150L)
            .setInterpolator(OvershootInterpolator(1.25f))
            .withEndAction {
                start3DFloatingLoop(centerStack)
            }
            .start()

        // Step 5: Tagline badge (1500ms)
        tvTagline.animate()
            .alpha(1f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(550L)
            .setStartDelay(1500L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun start3DFloatingLoop(target: View) {
        val rotY = ObjectAnimator.ofFloat(target, View.ROTATION_Y, -5f, 5f).apply {
            duration = 2800L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = LinearInterpolator()
        }
        val rotX = ObjectAnimator.ofFloat(target, View.ROTATION_X, 3f, -3f).apply {
            duration = 3400L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = LinearInterpolator()
        }
        val transY = ObjectAnimator.ofFloat(target, View.TRANSLATION_Y, -10f, 10f).apply {
            duration = 2400L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = DecelerateInterpolator()
        }

        floatAnimatorSet?.cancel()
        floatAnimatorSet = AnimatorSet().apply {
            playTogether(rotY, rotX, transY)
            start()
        }
    }

    private fun startShimmerOnText(textView: TextView) {
        val width = textView.width.toFloat()
        if (width <= 0f) return

        val colors = intArrayOf(
            Color.parseColor("#008CFF"),
            Color.parseColor("#00E5FF"),
            Color.WHITE,
            Color.parseColor("#B36BFF"),
            Color.parseColor("#008CFF")
        )

        val shader = LinearGradient(
            0f, 0f, width, 0f,
            colors,
            null,
            Shader.TileMode.CLAMP
        )
        textView.paint.shader = shader
        val matrix = Matrix()

        val anim = ValueAnimator.ofFloat(-width, width * 2f).apply {
            duration = 2200L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                val tx = it.animatedValue as Float
                matrix.setTranslate(tx, 0f)
                shader.setLocalMatrix(matrix)
                textView.invalidate()
            }
            start()
        }
        runningAnimators.add(anim)
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    override fun onDestroy() {
        floatAnimatorSet?.cancel()
        floatAnimatorSet = null
        runningAnimators.forEach { it.cancel() }
        runningAnimators.clear()
        super.onDestroy()
    }

    /**
     * Custom Glowing 3D Mini Speedometer Emblem for Splash Screen
     */
    private inner class NeonGaugeEmblemView(context: Context) : View(context) {

        private var needleProgress = 0f
        private var ringRotation = 0f

        private val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#5500E5FF")
            pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
        }

        private val bgCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#161538")
        }

        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 18f
            strokeCap = Paint.Cap.ROUND
        }

        private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f
            strokeCap = Paint.Cap.ROUND
        }

        private val hubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#00E5FF")
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            val cx = w / 2f
            val cy = h / 2f
            val arcColors = intArrayOf(
                Color.parseColor("#C94EFE"),
                Color.parseColor("#7A5CFF"),
                Color.parseColor("#008CFF"),
                Color.parseColor("#00E5FF"),
                Color.parseColor("#C94EFE")
            )
            arcPaint.shader = SweepGradient(cx, cy, arcColors, null).apply {
                val m = Matrix()
                m.postRotate(135f, cx, cy)
                setLocalMatrix(m)
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val outerR = width * 0.45f
            val arcR = width * 0.34f

            canvas.drawCircle(cx, cy, outerR, bgCirclePaint)

            canvas.save()
            canvas.rotate(ringRotation, cx, cy)
            canvas.drawCircle(cx, cy, outerR, outerRingPaint)
            canvas.restore()

            val rect = RectF(cx - arcR, cy - arcR, cx + arcR, cy + arcR)
            canvas.drawArc(rect, 135f, 270f, false, arcPaint)

            val angleDeg = 135f + needleProgress * 225f
            val rad = Math.toRadians(angleDeg.toDouble())
            val needleLen = arcR * 0.68f
            val endX = cx + needleLen * cos(rad).toFloat()
            val endY = cy + needleLen * sin(rad).toFloat()

            needlePaint.shader = LinearGradient(
                cx, cy, endX, endY,
                Color.parseColor("#40FFFFFF"),
                Color.WHITE,
                Shader.TileMode.CLAMP
            )
            canvas.drawLine(cx, cy, endX, endY, needlePaint)
            canvas.drawCircle(cx, cy, 10f, hubPaint)
        }

        fun startNeedleSweep() {
            val sweepAnim = ValueAnimator.ofFloat(0f, 0.85f, 0.55f, 0.92f).apply {
                duration = 2600L
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    needleProgress = it.animatedValue as Float
                    invalidate()
                }
                start()
            }

            val rotAnim = ValueAnimator.ofFloat(0f, 360f).apply {
                duration = 9000L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    ringRotation = it.animatedValue as Float
                    invalidate()
                }
                start()
            }

            runningAnimators.add(sweepAnim)
            runningAnimators.add(rotAnim)
        }
    }
}