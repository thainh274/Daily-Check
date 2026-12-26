package com.thainh.daily.check.core.ui.view

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.core.graphics.withSave
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Animated splash progress bar inspired by mahjong's PandaSplashProgressView:
 * - Slim 14dp crystal track with warm metallic rim
 * - Indigo-to-teal luminous fill with sweeping diagonal shimmer
 * - Trailing golden sparkles
 * - Animated Daily Check glowing orb-badge gliding along the progress tip
 */
class DailySplashProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private class Sparkle(
        var active: Boolean = false,
        var x: Float = 0f,
        var y: Float = 0f,
        var vx: Float = 0f,
        var vy: Float = 0f,
        var ageMs: Float = 0f,
        var lifeMs: Float = 480f,
        var radius: Float = 3f
    )

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val trackHeightPx = dp(12f)
    private val badgeSizePx = dp(30f)
    private val verticalPaddingPx = dp(12f)
    private val sidePaddingPx = dp(18f)
    private val borderWidthPx = dp(1.4f)

    private var currentProgress = 0f
    private var lastTipX = -1f
    private var isLoopRunning = false
    private var lastFrameTimeMs = 0L
    private var animTimeMs = 0L
    private var particleSpawnAccumMs = 0f

    private var progressAnimatorSet: AnimatorSet? = null
    private var finishAnimator: ValueAnimator? = null

    private val trackRect = RectF()
    private val innerTrackRect = RectF()
    private val fillRect = RectF()
    private val innerClipPath = Path()
    private val fillClipPath = Path()
    private val shimmerPath = Path()
    private val checkPath = Path()
    private val shimmerMatrix = Matrix()
    private val auraMatrix = Matrix()
    private var shimmerShader: LinearGradient? = null
    private var auraShader: RadialGradient? = null
    private val shimmerWidthPx = dp(48f)
    private val auraRadiusPx = badgeSizePx * 0.44f * 1.9f

    private val sparkles = Array(14) { Sparkle() }

    private val trackBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shimmerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = borderWidthPx
    }
    private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val badgeRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
        color = Color.parseColor("#5EEAD4")
    }
    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.8f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#4F46E5")
    }
    private val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredH = (badgeSizePx + verticalPaddingPx * 2f).toInt()
        val w = resolveSize(dp(300f).toInt(), widthMeasureSpec)
        val h = resolveSize(desiredH, heightMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return

        val cy = h * 0.5f
        val left = sidePaddingPx
        val right = (w - sidePaddingPx).coerceAtLeast(left + dp(80f))
        val top = cy - trackHeightPx * 0.5f
        val bottom = cy + trackHeightPx * 0.5f

        trackRect.set(left, top, right, bottom)
        val inset = borderWidthPx * 0.7f
        innerTrackRect.set(left + inset, top + inset, right - inset, bottom - inset)

        val innerR = innerTrackRect.height() / 2f
        innerClipPath.reset()
        innerClipPath.addRoundRect(innerTrackRect, innerR, innerR, Path.Direction.CW)

        trackBgPaint.shader = LinearGradient(
            0f, innerTrackRect.top, 0f, innerTrackRect.bottom,
            intArrayOf(Color.parseColor("#990F172A"), Color.parseColor("#B31E1B4B")),
            null, Shader.TileMode.CLAMP
        )

        fillPaint.shader = LinearGradient(
            innerTrackRect.left, 0f, innerTrackRect.right, 0f,
            intArrayOf(
                Color.parseColor("#6366F1"),
                Color.parseColor("#2DD4BF"),
                Color.parseColor("#FDE68A")
            ),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )

        borderPaint.shader = LinearGradient(
            0f, trackRect.top, 0f, trackRect.bottom,
            intArrayOf(Color.parseColor("#99E0E7FF"), Color.parseColor("#665EEAD4")),
            null, Shader.TileMode.CLAMP
        )

        shimmerShader = LinearGradient(
            0f, innerTrackRect.top, shimmerWidthPx, innerTrackRect.bottom,
            intArrayOf(Color.TRANSPARENT, Color.parseColor("#66FFFFFF"), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        shimmerPaint.shader = shimmerShader

        auraShader = RadialGradient(
            0f, 0f, auraRadiusPx,
            intArrayOf(Color.parseColor("#885EEAD4"), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        auraPaint.shader = auraShader
    }

    fun startSmartLoading() {
        cancelAnimators()
        currentProgress = 0f
        lastTipX = -1f

        val stage1 = ValueAnimator.ofFloat(0f, 68f).apply {
            duration = 1100L
            interpolator = DecelerateInterpolator(1.4f)
            addUpdateListener {
                currentProgress = it.animatedValue as Float
                invalidate()
            }
        }
        val stage2 = ValueAnimator.ofFloat(68f, 92f).apply {
            duration = 2200L
            interpolator = DecelerateInterpolator(1.8f)
            addUpdateListener {
                currentProgress = it.animatedValue as Float
                invalidate()
            }
        }
        val stage3 = ValueAnimator.ofFloat(92f, 99f).apply {
            duration = 4000L
            interpolator = DecelerateInterpolator(2.0f)
            addUpdateListener {
                currentProgress = it.animatedValue as Float
                invalidate()
            }
        }
        progressAnimatorSet = AnimatorSet().apply {
            playSequentially(stage1, stage2, stage3)
            start()
        }
        startAmbientLoop()
    }

    fun finishProgress(onComplete: () -> Unit) {
        cancelAnimators()
        val startVal = currentProgress.coerceIn(0f, 100f)
        if (startVal >= 99.5f) {
            currentProgress = 100f
            invalidate()
            onComplete()
            return
        }
        var done = false
        finishAnimator = ValueAnimator.ofFloat(startVal, 100f).apply {
            duration = 240L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                currentProgress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (!done) {
                        done = true
                        onComplete()
                    }
                }
            })
            start()
        }
    }

    fun startAmbientLoop() {
        if (isLoopRunning) return
        isLoopRunning = true
        lastFrameTimeMs = SystemClock.uptimeMillis()
        postInvalidateOnAnimation()
    }

    fun stopAmbientLoop() {
        isLoopRunning = false
    }

    fun cleanUp() {
        stopAmbientLoop()
        cancelAnimators()
    }

    private fun cancelAnimators() {
        progressAnimatorSet?.cancel()
        progressAnimatorSet = null
        finishAnimator?.cancel()
        finishAnimator = null
    }

    override fun onDetachedFromWindow() {
        stopAmbientLoop()
        cancelAnimators()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0 || trackRect.width() <= 0f) return

        val now = SystemClock.uptimeMillis()
        val dtMs = if (lastFrameTimeMs == 0L) 16f else (now - lastFrameTimeMs).coerceIn(0L, 50L).toFloat()
        lastFrameTimeMs = now
        if (isLoopRunning) animTimeMs += dtMs.toLong()

        val fraction = (currentProgress / 100f).coerceIn(0f, 1f)
        val innerR = innerTrackRect.height() / 2f
        val outerR = trackRect.height() / 2f
        val cy = trackRect.centerY()

        val minX = trackRect.left + outerR
        val maxX = (trackRect.right - outerR).coerceAtLeast(minX)
        val tipX = minX + (maxX - minX) * fraction
        val fillRight = if (fraction >= 0.992f) innerTrackRect.right else tipX.coerceIn(innerTrackRect.left + innerR, innerTrackRect.right)

        canvas.withSave {
            clipPath(innerClipPath)
            drawRect(innerTrackRect, trackBgPaint)

            fillRect.set(innerTrackRect.left, innerTrackRect.top, fillRight, innerTrackRect.bottom)
            fillClipPath.reset()
            fillClipPath.addRoundRect(fillRect, innerR, innerR, Path.Direction.CW)

            withSave {
                clipPath(fillClipPath)
                drawRect(fillRect, fillPaint)

                val period = 1700f
                val t = (animTimeMs % period.toLong()) / period
                val sx = innerTrackRect.left - shimmerWidthPx + (innerTrackRect.width() + shimmerWidthPx * 2f) * t
                shimmerMatrix.setTranslate(sx, 0f)
                shimmerShader?.setLocalMatrix(shimmerMatrix)
                val skew = dp(10f)
                shimmerPath.reset()
                shimmerPath.moveTo(sx + skew, innerTrackRect.top)
                shimmerPath.lineTo(sx + shimmerWidthPx + skew, innerTrackRect.top)
                shimmerPath.lineTo(sx + shimmerWidthPx, innerTrackRect.bottom)
                shimmerPath.lineTo(sx, innerTrackRect.bottom)
                shimmerPath.close()
                drawPath(shimmerPath, shimmerPaint)
            }
        }

        canvas.drawRoundRect(trackRect, outerR, outerR, borderPaint)

        // Trailing sparkles
        val moved = lastTipX >= 0f && abs(tipX - lastTipX) > 0.1f
        particleSpawnAccumMs += dtMs
        if (particleSpawnAccumMs >= (if (moved) 65f else 150f)) {
            particleSpawnAccumMs = 0f
            sparkles.firstOrNull { !it.active }?.let { s ->
                s.active = true
                s.x = tipX - dp(10f)
                s.y = cy + (Random.nextFloat() - 0.5f) * dp(12f)
                s.vx = -dp(18f + Random.nextFloat() * 20f)
                s.vy = (Random.nextFloat() - 0.5f) * dp(12f)
                s.ageMs = 0f
                s.lifeMs = 360f + Random.nextFloat() * 220f
                s.radius = dp(1.5f + Random.nextFloat() * 2f)
            }
        }
        val dtSec = dtMs / 1000f
        for (s in sparkles) {
            if (!s.active) continue
            s.ageMs += dtMs
            if (s.ageMs >= s.lifeMs) {
                s.active = false
                continue
            }
            s.x += s.vx * dtSec
            s.y += s.vy * dtSec
            val fade = 1f - s.ageMs / s.lifeMs
            sparklePaint.color = Color.argb((fade * fade * 230).toInt().coerceIn(0, 255), 253, 230, 138)
            canvas.drawCircle(s.x, s.y, s.radius * fade, sparklePaint)
        }

        // Bouncing Daily Check orb badge at tip
        val bob = sin(animTimeMs * 0.012).toFloat() * dp(2.2f)
        val badgeY = cy - bob
        val badgeR = badgeSizePx * 0.44f
        auraMatrix.setTranslate(tipX, badgeY)
        auraShader?.setLocalMatrix(auraMatrix)
        canvas.drawCircle(tipX, badgeY, auraRadiusPx, auraPaint)
        canvas.drawCircle(tipX, badgeY, badgeR, badgeBgPaint)
        canvas.drawCircle(tipX, badgeY, badgeR, badgeRingPaint)

        checkPath.reset()
        checkPath.moveTo(tipX - badgeR * 0.42f, badgeY + badgeR * 0.02f)
        checkPath.lineTo(tipX - badgeR * 0.10f, badgeY + badgeR * 0.34f)
        checkPath.lineTo(tipX + badgeR * 0.44f, badgeY - badgeR * 0.28f)
        canvas.drawPath(checkPath, checkPaint)

        lastTipX = tipX
        if (isLoopRunning) postInvalidateOnAnimation()
    }
}
