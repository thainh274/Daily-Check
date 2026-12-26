package com.thainh.daily.check.core.ui

import android.content.Context
import android.view.View
import android.view.animation.BounceInterpolator
import android.widget.Toast

private const val TAG_LAST_CLICK = 0x7F0A9901

fun View.setOnClickBounceListener(
    scaleBounce: Float = 0.95f,
    duration: Long = 260L,
    interval: Long = 350L,
    listener: () -> Unit
) {
    setOnClickListener {
        val now = System.currentTimeMillis()
        val last = (getTag(TAG_LAST_CLICK) as? Long) ?: 0L
        if (now - last > interval) {
            setTag(TAG_LAST_CLICK, now)
            scaleX = scaleBounce
            scaleY = scaleBounce
            animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(duration)
                .setInterpolator(BounceInterpolator())
                .start()
            listener()
        }
    }
}

fun View.visible() {
    visibility = View.VISIBLE
}

fun View.invisible() {
    visibility = View.INVISIBLE
}

fun View.gone() {
    visibility = View.GONE
}

fun Context.showToast(msg: String) {
    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
