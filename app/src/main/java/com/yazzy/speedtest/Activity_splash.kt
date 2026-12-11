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
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.cos
import kotlin.math.sin

class Activity_splash : BaseActivity() {

    private val runningAnimators = mutableListOf<ValueAnimator>()
    private var floatAnimatorSet: AnimatorSet? = null
    private var isNavigating = false
    private var currentStatusTopInset = 0
    private var currentNavBottomInset = 0
    private var overlayContainerRef: FrameLayout? = null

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

        ViewCompat.setOnApplyWindowInsetsListener(contentRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            currentStatusTopInset = bars.top
            currentNavBottomInset = bars.bottom

            (btnGetStarted.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                lp.bottomMargin = dpToPx(28) + bars.bottom
                btnGetStarted.layoutParams = lp
            }
            overlayContainerRef?.let { oc ->
                (oc.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                    lp.topMargin = bars.top + dpToPx(12)
                    lp.bottomMargin = dpToPx(162) + bars.bottom
                    oc.layoutParams = lp
                }
            }
            insets
        }

        val techArcView = setupTechArcButton(btnGetStarted, xmlRoot)

        xmlRoot?.post {
            hideOldCenterLogo(xmlRoot, btnGetStarted.id, xmlRoot.height)
            setup3DSplashCenterpiece(contentRoot)
        }

        btnGetStarted.setOnClickListener {
            if (isNavigating) return@setOnClickListener
            isNavigating = true

            btnGetStarted.animate()
                .scaleX(0.94f)
                .scaleY(0.94f)
                .setDuration(80L)
                .withEndAction {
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
                .start()
        }

        btnGetStarted.alpha = 0f
        btnGetStarted.scaleX = 0.92f
        btnGetStarted.scaleY = 0.92f
        btnGetStarted.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(450L)
            .setStartDelay(1350L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        techArcView?.let { arc ->
            arc.alpha = 0f
            arc.animate()
                .alpha(1f)
                .setDuration(300L)
                .setStartDelay(1300L)
                .withEndAction { arc.playOnceDrawIn() }
                .start()
        }
    }

    private fun setupTechArcButton(
        btnGetStarted: Button,
        xmlRoot: View?
    ): TechArcButtonView? {
        btnGetStarted.setTextColor(Color.parseColor("#66E8FF"))
        btnGetStarted.setShadowLayer(14f, 0f, 0f, Color.parseColor("#AA008CFF"))

        val constraintRoot = xmlRoot as? ConstraintLayout ?: return null
        val arcView = TechArcButtonView(this).apply {
            id = View.generateViewId()
            isClickable = false
            isFocusable = false
            layoutParams = ConstraintLayout.LayoutParams(dpToPx(124), dpToPx(124)).apply {
                topToTop = btnGetStarted.id
                bottomToBottom = btnGetStarted.id
                startToStart = btnGetStarted.id
                endToEnd = btnGetStarted.id
            }
        }

        val btnIndex = constraintRoot.indexOfChild(btnGetStarted).coerceAtLeast(0)
        constraintRoot.addView(arcView, btnIndex)
        return arcView
    }

    private fun hideOldCenterLogo(view: View, btnId: Int, rootHeight: Int) {
        if (view.id == btnId || view is TechArcButtonView) return

        if (view is TextView) {
            view.visibility = View.INVISIBLE
            return
        }

        if (view is ImageView) {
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
            ).apply {
                topMargin = currentStatusTopInset + dpToPx(12)
                bottomMargin = dpToPx(162) + currentNavBottomInset
            }
        }
        overlayContainerRef = overlayContainer

        val centerStack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            clipChildren = false
            clipToPadding = false
            cameraDistance = cameraDist
            setPadding(dpToPx(20), 0, dpToPx(20), 0)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        val gaugeView = NeonGaugeEmblemView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dpToPx(104), dpToPx(104)).apply {
                bottomMargin = dpToPx(12)
            }
            cameraDistance = cameraDist
            alpha = 0f
            scaleX = 0.4f
            scaleY = 0.4f
            rotationY = -90f
        }

        val tvInternet = TextView(this).apply {
            text = "INTERNET"
            setTextColor(Color.parseColor("#80E5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.32f
            gravity = Gravity.CENTER
            setShadowLayer(18f, 0f, 6f, Color.parseColor("#9900B0FF"))
            cameraDistance = cameraDist
            alpha = 0f
            scaleX = 0.5f
            scaleY = 0.5f
            rotationX = -85f
            translationY = -40f
        }

        val tvSpeed = TextView(this).apply {
            text = "SPEED"
            setTextColor(Color.parseColor("#008CFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 46f)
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

        val tvTest = TextView(this).apply {
            text = "TEST"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 42f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            letterSpacing = 0.14f
            gravity = Gravity.CENTER
            setPadding(dpToPx(12), 0, dpToPx(12), dpToPx(4))
            setShadowLayer(22f, -4f, 10f, Color.parseColor("#99008CFF"))
            cameraDistance = cameraDist
            alpha = 0f
            scaleX = 0.45f
            scaleY = 0.45f
            rotationY = 75f
            rotationX = -35f
            translationX = 90f
        }

        val badgeBg = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#2200E5FF"), Color.parseColor("#269C4DFF"))
        ).apply {
            cornerRadius = dpToPx(24).toFloat()
            setStroke(dpToPx(1), Color.parseColor("#5500E5FF"))
        }

        val tvTagline = TextView(this).apply {
            text = "Wi-Fi  •  4G  •  5G Analyzer"
            setTextColor(Color.parseColor("#D9E8FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.05f
            gravity = Gravity.CENTER
            background = badgeBg
            setPadding(dpToPx(16), dpToPx(6), dpToPx(16), dpToPx(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(12)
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

        // Safety auto-scale on very short devices so centerStack NEVER overlaps START button
        centerStack.post {
            val availH = overlayContainer.height - dpToPx(12)
            if (availH > 0 && centerStack.height > availH) {
                val s = (availH.toFloat() / centerStack.height.toFloat()).coerceIn(0.65f, 1f)
                centerStack.scaleX = s
                centerStack.scaleY = s
            }
        }

        gaugeView.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .rotationY(0f)
            .setDuration(750L)
            .setStartDelay(100L)
            .setInterpolator(OvershootInterpolator(1.3f))
            .withEndAction { gaugeView.startNeedleSweep() }
            .start()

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
            .withEndAction { startShimmerOnText(tvSpeed) }
            .start()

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
            .withEndAction { start3DFloatingLoop(centerStack) }
            .start()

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
        val rotY = ObjectAnimator.ofFloat(target, View.ROTATION_Y, -4f, 4f).apply {
            duration = 2800L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = LinearInterpolator()
        }
        val rotX = ObjectAnimator.ofFloat(target, View.ROTATION_X, 2.5f, -2.5f).apply {
            duration = 3400L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = LinearInterpolator()
        }
        val transY = ObjectAnimator.ofFloat(target, View.TRANSLATION_Y, -6f, 6f).apply {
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

    private inner class TechArcButtonView(context: Context) : View(context) {
        private val density = resources.displayMetrics.density
        private var drawProgress = 0f

        private val thickWidth = 5f * density
        private val thinWidth = 2.2f * density

        private val innerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        private val glowArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f * density
            strokeCap = Paint.Cap.BUTT
        }

        private val thickArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = thickWidth
            strokeCap = Paint.Cap.BUTT
        }

        private val thinArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = thinWidth
            strokeCap = Paint.Cap.BUTT
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            val cx = w / 2f
            val cy = h / 2f
            val r = (minOf(w, h) / 2f).coerceAtLeast(1f)

            innerBgPaint.shader = RadialGradient(
                cx, cy, r * 0.85f,
                intArrayOf(
                    Color.parseColor("#24008CFF"),
                    Color.parseColor("#140D0B2B"),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )

            val mainShader = SweepGradient(
                cx, cy,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.parseColor("#00008CFF"),
                    Color.parseColor("#008CFF"),
                    Color.parseColor("#00E5FF"),
                    Color.parseColor("#66E8FF"),
                    Color.parseColor("#00E5FF"),
                    Color.parseColor("#008CFF"),
                    Color.parseColor("#00008CFF"),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.08f, 0.24f, 0.40f, 0.50f, 0.62f, 0.78f, 0.92f, 1f)
            ).apply {
                val m = Matrix()
                m.postRotate(90f, cx, cy)
                setLocalMatrix(m)
            }

            val glowShader = SweepGradient(
                cx, cy,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT,
                    Color.parseColor("#33008CFF"),
                    Color.parseColor("#4400E5FF"),
                    Color.parseColor("#33008CFF"),
                    Color.TRANSPARENT,
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.10f, 0.28f, 0.50f, 0.75f, 0.90f, 1f)
            ).apply {
                val m = Matrix()
                m.postRotate(90f, cx, cy)
                setLocalMatrix(m)
            }

            thickArcPaint.shader = mainShader
            thinArcPaint.shader = mainShader
            glowArcPaint.shader = glowShader
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = width * 0.42f

            canvas.drawCircle(cx, cy, radius, innerBgPaint)

            val totalStart = 125f
            val totalSweep = 290f
            val currentEnd = totalStart + (totalSweep * drawProgress)

            val thickRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            val thinRadius = radius + (thickWidth - thinWidth) / 2f
            val thinRect = RectF(cx - thinRadius, cy - thinRadius, cx + thinRadius, cy + thinRadius)

            if (currentEnd > totalStart) {
                canvas.drawArc(thickRect, totalStart, currentEnd - totalStart, false, glowArcPaint)
            }

            drawClippedArc(canvas, thickRect, 125f, 212f, currentEnd, thickArcPaint)
            drawClippedArc(canvas, thinRect, 212f, 272f, currentEnd, thinArcPaint)
            drawClippedArc(canvas, thickRect, 272f, 415f, currentEnd, thickArcPaint)
        }

        private fun drawClippedArc(
            canvas: Canvas,
            rect: RectF,
            segStart: Float,
            segEnd: Float,
            currentEnd: Float,
            paint: Paint
        ) {
            if (currentEnd <= segStart) return
            val sweep = (minOf(segEnd, currentEnd) - segStart).coerceAtLeast(0f)
            if (sweep > 0f) {
                canvas.drawArc(rect, segStart, sweep, false, paint)
            }
        }

        fun playOnceDrawIn() {
            val anim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 650L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    drawProgress = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
            runningAnimators.add(anim)
        }
    }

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
            strokeWidth = 16f
            strokeCap = Paint.Cap.ROUND
        }

        private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 8f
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
            canvas.drawCircle(cx, cy, 9f, hubPaint)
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