package com.sara.voiceassistant.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.sin

/**
 * Custom view that displays an animated waveform while Sara is listening.
 * Shows a sine wave that animates when active and stays flat when idle.
 */
class WaveformView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6C63FF")  // Sara purple
        strokeWidth = 6f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private var phase = 0f
    private var amplitude = 0f
    private var targetAmplitude = 0f
    private var isAnimating = false

    private val animator = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
        duration = 1500
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { anim ->
            phase = anim.animatedValue as Float
            // Smoothly interpolate amplitude
            amplitude += (targetAmplitude - amplitude) * 0.15f
            invalidate()
        }
    }

    /**
     * Start the waveform animation.
     */
    fun startAnimation() {
        isAnimating = true
        targetAmplitude = height / 3f
        if (!animator.isRunning) animator.start()
    }

    /**
     * Stop the animation and collapse to flat line.
     */
    fun stopAnimation() {
        isAnimating = false
        targetAmplitude = 0f
        // Animator keeps running but amplitude goes to 0 (flat line)
        if (!animator.isRunning) animator.start()
    }

    /**
     * Update amplitude based on microphone RMS level.
     * @param rms Raw RMS value from SpeechRecognizer (-2 to 10 typical range)
     */
    fun updateRms(rms: Float) {
        if (!isAnimating) return
        val normalized = ((rms + 2f) / 12f).coerceIn(0f, 1f)
        targetAmplitude = normalized * (height / 2.5f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val centerY = height / 2f
        val waveCount = 2  // Number of complete waves

        // Draw multiple sine waves with slight color variations for depth
        for (waveIndex in 0..2) {
            val alpha = 255 - (waveIndex * 60)
            paint.alpha = alpha.coerceAtLeast(80)
            paint.strokeWidth = 6f - waveIndex

            val path = android.graphics.Path()
            var isFirst = true

            for (x in 0..width step 4) {
                val ratio = x.toFloat() / width
                val angle = ratio * waveCount * 2 * Math.PI + phase + (waveIndex * 0.3f)
                val y = centerY + amplitude * sin(angle).toFloat()

                if (isFirst) {
                    path.moveTo(x.toFloat(), y)
                    isFirst = false
                } else {
                    path.lineTo(x.toFloat(), y)
                }
            }

            canvas.drawPath(path, paint)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator.cancel()
    }
}
