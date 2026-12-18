package com.mowtiie.spinebound.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

val LocalAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

// Carries a cover from the library to its details screen. Does nothing outside the NavHost, as in previews.
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedCover(bookId: Long, isEnabled: Boolean = true): Modifier {
    if (!isEnabled) return this
    val sharedScope = LocalSharedTransitionScope.current ?: return this
    val visibilityScope = LocalAnimatedVisibilityScope.current ?: return this
    return with(sharedScope) {
        sharedElement(rememberSharedContentState("cover-$bookId"), visibilityScope)
    }
}
