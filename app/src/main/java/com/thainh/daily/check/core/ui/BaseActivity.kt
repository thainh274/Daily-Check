package com.thainh.daily.check.core.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.viewbinding.ViewBinding
import com.thainh.daily.check.core.common.AppThemeBackground
import com.thainh.daily.check.core.locale.LanguageManager

/**
 * Shared BaseActivity adapted from the mahjong project's BaseActivity pattern:
 * - Lazy ViewBinding via inflater lambda
 * - Consistent locale application (default Vietnamese, RTL-safe)
 * - Optional immersive fullscreen mode (for Splash) or edge-to-edge inset padding
 * - Centralized back-press callback ([callBackPress])
 * - Shared dynamic app background application
 */
abstract class BaseActivity<VB : ViewBinding>(
    private val inflater: (LayoutInflater) -> VB
) : AppCompatActivity() {

    val binding: VB by lazy { inflater(layoutInflater) }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.wrapContext(newBase))
    }

    @SuppressLint("SourceLockedOrientationActivity")
    override fun onCreate(savedInstanceState: Bundle?) {
        beforeSuperOnCreate()
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        enableEdgeToEdge()
        setContentView(binding.root)

        if (shouldHideSystemUI()) {
            hideSystemUI()
        } else if (shouldApplySystemBarsInsets()) {
            applySystemBarsInsets(binding.root)
        }

        if (shouldApplyAppBackground()) {
            applyAppBackground(binding.root)
        }

        onBackPressedDispatcher.addCallback(this) {
            callBackPress()
        }

        initViewBase()
        observeViewModel()
    }

    protected open fun beforeSuperOnCreate() = Unit

    abstract fun initViewBase()

    protected open fun observeViewModel() = Unit

    open fun callBackPress() {
        finish()
    }

    open fun shouldHideSystemUI(): Boolean = false

    open fun shouldApplySystemBarsInsets(): Boolean = true

    open fun shouldApplyAppBackground(): Boolean = true

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && shouldHideSystemUI()) {
            hideSystemUI()
        }
    }

    override fun onResume() {
        super.onResume()
        if (shouldApplyAppBackground()) {
            applyAppBackground(binding.root)
        }
    }

    protected fun applyAppBackground(target: View = binding.root) {
        val bg = AppThemeBackground.fromKey(LanguageManager.getSavedBackgroundKey(this))
        target.setBackgroundResource(bg.drawableRes)
    }

    protected fun applySystemBarsInsets(target: View) {
        ViewCompat.setOnApplyWindowInsetsListener(target) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            WindowInsetsCompat.Builder(insets)
                .setInsets(
                    WindowInsetsCompat.Type.systemBars(),
                    androidx.core.graphics.Insets.NONE
                )
                .build()
        }
    }

    protected fun hideSystemUI() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
