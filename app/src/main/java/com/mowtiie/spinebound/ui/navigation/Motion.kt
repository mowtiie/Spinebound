package com.mowtiie.spinebound.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute

// What Navigation Compose does by itself, kept for the screens that are not drawer destinations.
private const val DEFAULT_FADE_MILLIS = 700

// Material's "fade through", for screens with no relation to each other: the old one fades out, and only then the
// new one fades in and grows a little, so one screen is on stage at a time.
internal const val FADE_THROUGH_OUT_MILLIS = 90
internal const val FADE_THROUGH_IN_MILLIS = 210
private const val FADE_THROUGH_INITIAL_SCALE = 0.92f

private val FadeThroughOutEasing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
private val FadeThroughInEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

private fun fadeThroughIn(): EnterTransition = fadeIn(
    animationSpec = tween(FADE_THROUGH_IN_MILLIS, delayMillis = FADE_THROUGH_OUT_MILLIS, easing = FadeThroughInEasing)
) + scaleIn(
    animationSpec = tween(FADE_THROUGH_IN_MILLIS, delayMillis = FADE_THROUGH_OUT_MILLIS, easing = FadeThroughInEasing),
    initialScale = FADE_THROUGH_INITIAL_SCALE
)

private fun fadeThroughOut(): ExitTransition =
    fadeOut(animationSpec = tween(FADE_THROUGH_OUT_MILLIS, easing = FadeThroughOutEasing))

private fun NavDestination.isDrawerDestination() = TopLevelDestination.entries.any { hasRoute(it.routeClass) }

// Between two screens the drawer leads to, in either direction.
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isDrawerChange() =
    initialState.destination.isDrawerDestination() && targetState.destination.isDrawerDestination()

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.enterTransition(): EnterTransition =
    if (isDrawerChange()) fadeThroughIn() else fadeIn(tween(DEFAULT_FADE_MILLIS))

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.exitTransition(): ExitTransition =
    if (isDrawerChange()) fadeThroughOut() else fadeOut(tween(DEFAULT_FADE_MILLIS))
