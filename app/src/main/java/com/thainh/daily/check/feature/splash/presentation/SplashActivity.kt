package com.thainh.daily.check.feature.splash.presentation

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.Keyframe
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.annotation.SuppressLint
import android.content.Intent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.thainh.daily.check.core.database.DatabaseSeeder
import com.thainh.daily.check.core.locale.LanguageManager
import com.thainh.daily.check.core.notification.ReminderScheduler
import com.thainh.daily.check.core.ui.BaseActivity
import com.thainh.daily.check.databinding.ActivitySplashBinding
import com.thainh.daily.check.feature.language.presentation.LanguageActivity
import com.thainh.daily.check.feature.main.presentation.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

@SuppressLint("CustomSplashScreen")
@AndroidEntryPoint
class SplashActivity : BaseActivity<ActivitySplashBinding>(ActivitySplashBinding::inflate) {

    @Inject
    lateinit var databaseSeeder: DatabaseSeeder

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    private var bgZoomAnimator: AnimatorSet? = null
    private var fallAnimator: ObjectAnimator? = null
    private var bounceAnimator: ObjectAnimator? = null
    private var pulseAnimator: AnimatorSet? = null
    private var logoGlowAnimator: AnimatorSet? = null
    private var textPulseAnimator: ObjectAnimator? = null
    private var entryAnimator: AnimatorSet? = null
    private val isNavigating = AtomicBoolean(false)

    override fun beforeSuperOnCreate() {
        installSplashScreen()
    }

    override fun shouldHideSystemUI(): Boolean = true

    override fun shouldApplyAppBackground(): Boolean = false

    override fun initViewBase() {
        if (!isTaskRoot && intent.hasCategory(Intent.CATEGORY_LAUNCHER) && intent.action == Intent.ACTION_MAIN) {
            finish()
            return
        }

        val density = resources.displayMetrics.density
        binding.vLogoGlow.alpha = 0f
        binding.ivLogo.alpha = 0f
        binding.tvAppName.alpha = 0f
        binding.tvTagline.alpha = 0f
        binding.progressBar.alpha = 0f
        binding.tvLoading.alpha = 0f

        binding.progressBar.translationY = 18f * density
        binding.tvLoading.translationY = 14f * density
        binding.main.scaleX = 1.06f
        binding.main.scaleY = 1.06f

        startLogoAnimation()
        binding.progressBar.post { startProgressAnimation() }
        binding.floatingParticlesView.startAnimation()

        lifecycleScope.launch {
            runCatching { databaseSeeder.seedDefaultsIfNeeded() }
            runCatching { reminderScheduler.rescheduleAll() }
            delay(1800L)
            navigateNext()
        }
    }

    private fun navigateNext() {
        if (isFinishing || isDestroyed || !isNavigating.compareAndSet(false, true)) return
        binding.progressBar.finishProgress {
            if (isFinishing || isDestroyed) return@finishProgress
            val alreadySelectedLanguage = LanguageManager.isLanguageSelected(this@SplashActivity)
            val nextIntent = if (!alreadySelectedLanguage) {
                Intent(this@SplashActivity, LanguageActivity::class.java).apply {
                    putExtra(LanguageActivity.EXTRA_FROM_SPLASH, true)
                }
            } else {
                Intent(this@SplashActivity, MainActivity::class.java)
            }
            startActivity(nextIntent)
            finish()
        }
    }

    private fun startLogoAnimation() {
        binding.ivLogo.post {
            if (isFinishing || isDestroyed) return@post
            val distance = binding.ivLogo.top + binding.ivLogo.height
            if (distance <= 0) {
                binding.vLogoGlow.alpha = 0.8f
                binding.ivLogo.alpha = 1f
                binding.tvAppName.alpha = 1f
                binding.tvTagline.alpha = 1f
                binding.main.scaleX = 1f
                binding.main.scaleY = 1f
                return@post
            }

            binding.ivLogo.translationY = -distance.toFloat()
            binding.ivLogo.alpha = 1f

            bgZoomAnimator = AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(binding.main, View.SCALE_X, 1.06f, 1.0f),
                    ObjectAnimator.ofFloat(binding.main, View.SCALE_Y, 1.06f, 1.0f)
                )
                duration = 2200L
                interpolator = DecelerateInterpolator()
                start()
            }

            val fall = ObjectAnimator.ofFloat(binding.ivLogo, View.TRANSLATION_Y, -distance.toFloat(), 0f).apply {
                duration = 520L
                interpolator = AccelerateInterpolator(1.7f)
            }
            fallAnimator = fall

            binding.ivLogo.pivotX = binding.ivLogo.width / 2f
            binding.ivLogo.pivotY = binding.ivLogo.height.toFloat()

            val density = resources.displayMetrics.density
            val pvhX = PropertyValuesHolder.ofKeyframe(
                View.SCALE_X,
                Keyframe.ofFloat(0f, 1.0f),
                Keyframe.ofFloat(0.2f, 1.22f),
                Keyframe.ofFloat(0.4f, 0.88f),
                Keyframe.ofFloat(0.6f, 1.08f),
                Keyframe.ofFloat(0.8f, 0.96f),
                Keyframe.ofFloat(1f, 1.0f)
            )
            val pvhY = PropertyValuesHolder.ofKeyframe(
                View.SCALE_Y,
                Keyframe.ofFloat(0f, 1.0f),
                Keyframe.ofFloat(0.2f, 0.70f),
                Keyframe.ofFloat(0.4f, 1.16f),
                Keyframe.ofFloat(0.6f, 0.92f),
                Keyframe.ofFloat(0.8f, 1.04f),
                Keyframe.ofFloat(1f, 1.0f)
            )
            val pvhT = PropertyValuesHolder.ofKeyframe(
                View.TRANSLATION_Y,
                Keyframe.ofFloat(0f, 0f),
                Keyframe.ofFloat(0.2f, 0f),
                Keyframe.ofFloat(0.4f, -20f * density),
                Keyframe.ofFloat(0.6f, 0f),
                Keyframe.ofFloat(0.8f, -6f * density),
                Keyframe.ofFloat(1f, 0f)
            )
            val bounce = ObjectAnimator.ofPropertyValuesHolder(binding.ivLogo, pvhX, pvhY, pvhT).apply {
                duration = 850L
                interpolator = DecelerateInterpolator()
            }
            bounceAnimator = bounce

            val breathe = AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(binding.ivLogo, View.SCALE_X, 1.0f, 1.05f).apply {
                        repeatCount = ObjectAnimator.INFINITE
                        repeatMode = ObjectAnimator.REVERSE
                    },
                    ObjectAnimator.ofFloat(binding.ivLogo, View.SCALE_Y, 1.0f, 1.03f).apply {
                        repeatCount = ObjectAnimator.INFINITE
                        repeatMode = ObjectAnimator.REVERSE
                    }
                )
                duration = 1500L
                interpolator = AccelerateDecelerateInterpolator()
            }

            fall.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (isFinishing || isDestroyed) return
                    bounce.start()
                    binding.tvAppName.animate().alpha(1f).setDuration(420L).start()
                    binding.tvTagline.animate().alpha(1f).setStartDelay(120L).setDuration(420L).start()
                }
            })

            bounce.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (isFinishing || isDestroyed) return
                    binding.ivLogo.pivotX = binding.ivLogo.width / 2f
                    binding.ivLogo.pivotY = binding.ivLogo.height / 2f
                    pulseAnimator = breathe
                    breathe.start()
                    startLogoGlowAnimation()
                }
            })

            fall.start()
        }
    }

    private fun startLogoGlowAnimation() {
        logoGlowAnimator?.cancel()
        logoGlowAnimator = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(binding.vLogoGlow, View.ALPHA, 0.4f, 0.9f).apply {
                    repeatCount = ObjectAnimator.INFINITE
                    repeatMode = ObjectAnimator.REVERSE
                },
                ObjectAnimator.ofFloat(binding.vLogoGlow, View.SCALE_X, 0.94f, 1.08f).apply {
                    repeatCount = ObjectAnimator.INFINITE
                    repeatMode = ObjectAnimator.REVERSE
                },
                ObjectAnimator.ofFloat(binding.vLogoGlow, View.SCALE_Y, 0.94f, 1.08f).apply {
                    repeatCount = ObjectAnimator.INFINITE
                    repeatMode = ObjectAnimator.REVERSE
                }
            )
            duration = 1800L
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    private fun startProgressAnimation() {
        binding.progressBar.startSmartLoading()
        entryAnimator?.cancel()
        entryAnimator = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(binding.progressBar, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(binding.progressBar, View.TRANSLATION_Y, binding.progressBar.translationY, 0f),
                ObjectAnimator.ofFloat(binding.tvLoading, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(binding.tvLoading, View.TRANSLATION_Y, binding.tvLoading.translationY, 0f)
            )
            startDelay = 260L
            duration = 440L
            interpolator = DecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (isFinishing || isDestroyed) return
                    textPulseAnimator = ObjectAnimator.ofFloat(binding.tvLoading, View.ALPHA, 0.6f, 1.0f).apply {
                        duration = 1000L
                        repeatCount = ObjectAnimator.INFINITE
                        repeatMode = ObjectAnimator.REVERSE
                        interpolator = AccelerateDecelerateInterpolator()
                        start()
                    }
                }
            })
            start()
        }
    }

    override fun onPause() {
        super.onPause()
        binding.floatingParticlesView.stopAnimation()
        binding.progressBar.stopAmbientLoop()
    }

    override fun onResume() {
        super.onResume()
        binding.floatingParticlesView.startAnimation()
        binding.progressBar.startAmbientLoop()
    }

    override fun onDestroy() {
        bgZoomAnimator?.cancel()
        fallAnimator?.removeAllListeners()
        fallAnimator?.cancel()
        bounceAnimator?.removeAllListeners()
        bounceAnimator?.cancel()
        pulseAnimator?.cancel()
        logoGlowAnimator?.cancel()
        textPulseAnimator?.cancel()
        entryAnimator?.removeAllListeners()
        entryAnimator?.cancel()
        binding.tvAppName.animate().cancel()
        binding.tvTagline.animate().cancel()
        binding.floatingParticlesView.cleanUp()
        binding.progressBar.cleanUp()
        super.onDestroy()
    }
}
