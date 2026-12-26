package com.thainh.daily.check.core.ui.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.graphics.withSave
import kotlin.math.sin
import kotlin.random.Random

/**
 * Ambient falling petals / glowing motes for Splash screen,
 * inspired by mahjong's FallingPetalsView but drawn purely with Canvas vector paths.
 */
class FloatingParticlesView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private data class Particle(
        var x: Float,
        var y: Float,
        val baseX: Float,
        val speedY: Float,
        var rotation: Float,
        val rotationSpeed: Float,
        val size: Float,
        val color: Int,
        var alpha: Float = 0f,
        var swayPhase: Float = 0f,
        val swaySpeed: Float = 0.02f,
        val swayAmplitude: Float = 24f,
        val isPetal: Boolean = true
    )

    private val density = resources.displayMetrics.density
    private val particles = mutableListOf<Particle>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val petalPath = Path()
    private var animator: ValueAnimator? = null
    private var lastSpawnTime = 0L
    private var isCleanedUp = false

    private val palette = intArrayOf(
        Color.parseColor("#C7D2FE"),
        Color.parseColor("#99F6E4"),
        Color.parseColor("#FDE68A"),
        Color.parseColor("#DDD6FE"),
        Color.parseColor("#FFFFFF")
    )

    fun startAnimation() {
        if (isCleanedUp || animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 16_000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                updatePhysics()
                invalidate()
            }
            start()
        }
    }

    fun stopAnimation() {
        animator?.removeAllUpdateListeners()
        animator?.cancel()
        animator = null
    }

    fun cleanUp() {
        isCleanedUp = true
        stopAnimation()
        particles.clear()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!isCleanedUp) startAnimation()
    }

    override fun onDetachedFromWindow() {
        stopAnimation()
        super.onDetachedFromWindow()
    }

    private fun updatePhysics() {
        val now = System.currentTimeMillis()
        val w = width
        val h = height
        if (w <= 0 || h <= 0) return

        if (now - lastSpawnTime > 380L && particles.size < 22) {
            spawnParticle(w)
            lastSpawnTime = now
        }

        val iterator = particles.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            p.y += p.speedY
            p.rotation += p.rotationSpeed
            p.swayPhase += p.swaySpeed
            p.x = p.baseX + sin(p.swayPhase.toDouble()).toFloat() * p.swayAmplitude

            val progress = (p.y + 60f) / (h + 120f)
            p.alpha = when {
                progress < 0.12f -> (progress / 0.12f).coerceIn(0f, 1f)
                progress > 0.85f -> ((1f - progress) / 0.15f).coerceIn(0f, 1f)
                else -> 1f
            }

            if (p.y > h + 60f) iterator.remove()
        }
    }

    private fun spawnParticle(screenW: Int) {
        val startX = Random.nextFloat() * screenW
        val isPetal = Random.nextFloat() < 0.65f
        particles.add(
            Particle(
                x = startX,
                y = -40f * density,
                baseX = startX,
                speedY = (0.9f + Random.nextFloat() * 1.8f) * density,
                rotation = Random.nextFloat() * 360f,
                rotationSpeed = -1.6f + Random.nextFloat() * 3.2f,
                size = (if (isPetal) 6f + Random.nextFloat() * 7f else 2.5f + Random.nextFloat() * 3.5f) * density,
                color = palette[Random.nextInt(palette.size)],
                swayPhase = Random.nextFloat() * (Math.PI.toFloat() * 2f),
                swaySpeed = 0.015f + Random.nextFloat() * 0.025f,
                swayAmplitude = (12f + Random.nextFloat() * 22f) * density,
                isPetal = isPetal
            )
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (isCleanedUp) return

        for (p in particles) {
            paint.color = p.color
            paint.alpha = (p.alpha * 160).toInt().coerceIn(0, 255)
            if (p.isPetal) {
                canvas.withSave {
                    translate(p.x, p.y)
                    rotate(p.rotation)
                    petalPath.reset()
                    petalPath.moveTo(0f, -p.size)
                    petalPath.quadTo(p.size * 0.8f, 0f, 0f, p.size)
                    petalPath.quadTo(-p.size * 0.8f, 0f, 0f, -p.size)
                    petalPath.close()
                    drawPath(petalPath, paint)
                }
            } else {
                canvas.drawCircle(p.x, p.y, p.size, paint)
            }
        }
    }
}
