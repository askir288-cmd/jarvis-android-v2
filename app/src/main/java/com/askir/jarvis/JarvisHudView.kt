package com.askir.jarvis

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.animation.LinearInterpolator
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class JarvisHudView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var suitAngle = 0f
    private var pulse = 0f

    private val suitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.parseColor("#55EF4444")
    }

    private val goldAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.parseColor("#66F59E0B")
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = Color.parseColor("#38BDF8")
    }

    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#BAE6FD")
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#2838BDF8")
    }

    private val rotateAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 18000L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            suitAngle = it.animatedValue as Float
            invalidate()
        }
    }

    private val pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1600L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        addUpdateListener {
            pulse = it.animatedValue as Float
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!rotateAnimator.isStarted) rotateAnimator.start()
        if (!pulseAnimator.isStarted) pulseAnimator.start()
    }

    override fun onDetachedFromWindow() {
        rotateAnimator.cancel()
        pulseAnimator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height * 0.44f
        val baseRadius = min(width, height) * 0.24f

        // Вращающийся силуэт костюма Тони на фоне
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(suitAngle)
        val suitPath = buildSuitSilhouette(baseRadius * 1.45f)
        canvas.drawPath(suitPath, suitPaint)
        canvas.drawCircle(0f, -baseRadius * 0.85f, baseRadius * 0.24f, goldAccentPaint)
        canvas.restore()

        // Пульсирующий реактор
        val outerR = baseRadius * (0.78f + 0.14f * pulse)
        val midR = baseRadius * (0.52f + 0.08f * pulse)
        val coreR = baseRadius * (0.24f + 0.05f * pulse)

        canvas.drawCircle(cx, cy, outerR * 1.25f, glowPaint)
        ringPaint.alpha = (140 + (115 * pulse)).toInt()
        canvas.drawCircle(cx, cy, outerR, ringPaint)

        // Сегменты реактора
        for (i in 0 until 6) {
            val rad = Math.toRadians((i * 60.0) + suitAngle * 0.5)
            val x1 = cx + cos(rad).toFloat() * (midR * 0.7f)
            val y1 = cy + sin(rad).toFloat() * (midR * 0.7f)
            val x2 = cx + cos(rad).toFloat() * outerR
            val y2 = cy + sin(rad).toFloat() * outerR
            canvas.drawLine(x1, y1, x2, y2, goldAccentPaint)
        }

        canvas.drawCircle(cx, cy, midR, ringPaint)
        canvas.drawCircle(cx, cy, coreR, corePaint)
    }

    private fun buildSuitSilhouette(scale: Float): Path {
        return Path().apply {
            // Шлем/верх
            moveTo(0f, -scale)
            lineTo(scale * 0.25f, -scale * 0.72f)
            // Правое плечо и рука
            lineTo(scale * 0.78f, -scale * 0.45f)
            lineTo(scale * 0.62f, scale * 0.35f)
            // Торс
            lineTo(scale * 0.38f, scale * 0.72f)
            lineTo(0f, scale * 0.92f)
            // Левая сторона
            lineTo(-scale * 0.38f, scale * 0.72f)
            lineTo(-scale * 0.62f, scale * 0.35f)
            lineTo(-scale * 0.78f, -scale * 0.45f)
            lineTo(-scale * 0.25f, -scale * 0.72f)
            close()
        }
    }
}
