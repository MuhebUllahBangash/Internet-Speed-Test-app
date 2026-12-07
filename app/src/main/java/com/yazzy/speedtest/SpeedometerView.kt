package com.yazzy.speedtest

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

class SpeedometerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var currentSpeed = 0f
    private var speedAnimator: ValueAnimator? = null
    var isTesting = false

    private var centerX = 0f
    private var centerY = 0f

    private val defaultColor = Color.parseColor("#232140")

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 35f
        color = defaultColor
        strokeCap = Paint.Cap.ROUND
    }

    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CCCCCC")
        val density = resources.displayMetrics.density
        textSize = 19f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
    }

    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = defaultColor
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w / 2f
        centerY = h / 2f
        applyDefaultColors()
    }

    fun applyDefaultColors() {
        arcPaint.shader = null
        centerPaint.shader = null
        arcPaint.color = defaultColor
        centerPaint.color = defaultColor
        invalidate()
    }

    fun applyTestingColors() {
        val arcColors = intArrayOf(
            Color.parseColor("#C94EFE"),
            Color.parseColor("#8354FE"),
            Color.parseColor("#6497F8"),
            Color.parseColor("#51BFF4"),
            Color.parseColor("#C94EFE")
        )

        arcPaint.shader = SweepGradient(centerX, centerY, arcColors, null).apply {
            val matrix = Matrix()
            matrix.postRotate(175f, centerX, centerY)
            setLocalMatrix(matrix)
        }

        centerPaint.shader = LinearGradient(
            centerX - 25f, centerY,
            centerX + 25f, centerY,
            Color.parseColor("#CD00ED"),
            Color.parseColor("#0E6CFC"),
            Shader.TileMode.CLAMP
        )

        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val cx = width / 2f
        val cy = height / 2f
        val radius = width * 0.38f

        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(rect, 135f, 270f, false, arcPaint)

        drawTicksAndNumbers(canvas, cx, cy, radius)
        drawNeedleAndCenter(canvas, cx, cy, radius)
        drawDigitalReadout(canvas, cx, cy)
    }

    private fun drawTicksAndNumbers(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val angleMap = mapOf(
            0 to 139f, 5 to 171f, 10 to 210f, 20 to 254f,
            30 to 295f, 50 to 340f, 75 to 375f, 100 to 401f
        )

        for ((value, angleDeg) in angleMap) {
            val rad = Math.toRadians(angleDeg.toDouble())
            val dotX = cx + radius * cos(rad).toFloat()
            val dotY = cy + radius * sin(rad).toFloat()
            canvas.drawCircle(dotX, dotY, 5f, tickPaint)

            val textRadius = radius - 55f
            val tx = cx + textRadius * cos(rad).toFloat()
            val ty = cy + textRadius * sin(rad).toFloat() + (textPaint.textSize / 4)
            canvas.drawText(value.toString(), tx, ty, textPaint)
        }
    }

    private fun drawNeedleAndCenter(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val clamped = currentSpeed.coerceIn(0f, 100f)
        val needleAngle = when {
            clamped <= 20f -> 135f + (clamped / 20f) * 135f
            else -> 270f + ((clamped - 20f) / 80f) * 135f
        }
        val rad = Math.toRadians(needleAngle.toDouble())

        val needleLen = radius * 0.4f
        val endX = cx + needleLen * cos(rad).toFloat()
        val endY = cy + needleLen * sin(rad).toFloat()

        needlePaint.strokeWidth = 15f
        needlePaint.shader = LinearGradient(
            cx, cy, endX, endY,
            intArrayOf(Color.TRANSPARENT, Color.parseColor("#80FFFFFF"), Color.WHITE),
            floatArrayOf(0f, 0.4f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawLine(cx, cy, endX, endY, needlePaint)
        canvas.drawCircle(cx, cy, 25f, centerPaint)
    }

    private fun drawDigitalReadout(canvas: Canvas, cx: Float, cy: Float) {
        textPaint.color = Color.WHITE
        textPaint.textSize = 19f * resources.displayMetrics.density
        canvas.drawText(String.format(Locale.US, "%.1f", currentSpeed), cx, cy + 150f, textPaint)

        textPaint.textSize = 19f * resources.displayMetrics.density
        textPaint.color = Color.parseColor("#FFFFFF")
        canvas.drawText("Mbps", cx, cy + 200f, textPaint)
    }

    fun animateSpeed(toSpeed: Float) {
        speedAnimator?.cancel()
        speedAnimator = ValueAnimator.ofFloat(currentSpeed, toSpeed).apply {
            duration = 250
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                currentSpeed = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun reset() {
        speedAnimator?.cancel()
        currentSpeed = 0f
        applyDefaultColors()
    }
}