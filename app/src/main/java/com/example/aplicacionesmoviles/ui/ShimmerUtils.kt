package com.example.aplicacionesmoviles.ui

import android.view.View
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.view.animation.AnimationSet
import android.view.animation.LinearInterpolator
import android.view.animation.RotateAnimation

fun View.startShimmerPulse() {
    if (animation != null) return
    val alphaAnim = AlphaAnimation(0.4f, 1.0f).apply {
        duration = 800
        repeatMode = Animation.REVERSE
        repeatCount = Animation.INFINITE
    }
    val rotateAnim = RotateAnimation(
        0f, 360f,
        Animation.RELATIVE_TO_SELF, 0.5f,
        Animation.RELATIVE_TO_SELF, 0.5f
    ).apply {
        duration = 1200
        repeatCount = Animation.INFINITE
        interpolator = LinearInterpolator()
    }
    val set = AnimationSet(true).apply {
        addAnimation(alphaAnim)
        addAnimation(rotateAnim)
    }
    startAnimation(set)
}

fun View.stopShimmerPulse() {
    clearAnimation()
}
