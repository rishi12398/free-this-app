package com.freethisapp.core.designsystem

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset

/**
 * One motion language for the whole app: short, eased, never bouncy-heavy.
 * Fast (120ms) for taps and toggles, Base (220ms) for content, Screen (280ms) for navigation.
 */
object Motion {
    const val FAST = 120
    const val BASE = 220
    const val SCREEN = 280

    /** Emphasized decelerate: quick start, soft landing. */
    val Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    fun <T> fast(): FiniteAnimationSpec<T> = tween(FAST, easing = Easing)
    fun <T> base(): FiniteAnimationSpec<T> = tween(BASE, easing = Easing)
    fun <T> screen(): FiniteAnimationSpec<T> = tween(SCREEN, easing = Easing)
    fun <T> snappy(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)

    private const val NUDGE = 0.08f // screens slide only 8% of the width, then fade

    fun screenEnter(): EnterTransition =
        slideInHorizontally(tween<IntOffset>(SCREEN, easing = Easing)) { (it * NUDGE).toInt() } + fadeIn(tween(SCREEN, easing = Easing))

    fun screenExit(): ExitTransition = fadeOut(tween(FAST))

    fun screenPopEnter(): EnterTransition = fadeIn(tween(SCREEN, easing = Easing))

    fun screenPopExit(): ExitTransition =
        slideOutHorizontally(tween<IntOffset>(SCREEN, easing = Easing)) { (it * NUDGE).toInt() } + fadeOut(tween(FAST))

    fun tabSwitch(): ContentTransform =
        fadeIn(tween(BASE, easing = Easing)) + scaleIn(tween(BASE, easing = Easing), initialScale = 0.98f) togetherWith
            fadeOut(tween(FAST))

    /** Numbers roll up when they grow and down when they shrink. */
    fun <S> AnimatedContentTransitionScope<S>.rollNumber(up: Boolean): ContentTransform =
        (slideInVertically(tween(BASE, easing = Easing)) { if (up) it / 2 else -it / 2 } + fadeIn(tween(BASE))) togetherWith
            (slideOutVertically(tween(FAST)) { if (up) -it / 2 else it / 2 } + fadeOut(tween(FAST)))
}
