@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.iridium.core.designsystem

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale

/** Shared-element scope, provided by the app's SharedTransitionLayout. */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** Nav animated-visibility scope, provided per NavHost destination. */
val LocalNavAnimatedVisibilityScope =
    compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Stable shared-element key for a book's cover. */
fun bookCoverSharedKey(bookId: String): String = "cover-$bookId"

/**
 * Registers a book cover card as the shared container for [bookId], expanding
 * into the reader on open and reversing back into the card on exit.
 * Degrades to a plain [Modifier] when no shared scope is available (previews, tests).
 */
@Composable
fun Modifier.sharedCover(bookId: String): Modifier {
    if (!LocalExpressiveMotionEnabled.current) return this
    val scope = LocalSharedTransitionScope.current ?: return this
    val animatedScope = LocalNavAnimatedVisibilityScope.current ?: return this
    return with(scope) {
        sharedBounds(
            rememberSharedContentState(key = bookCoverSharedKey(bookId)),
            animatedScope,
            enter = fadeIn(IridiumMotion.screenEnterSpec()),
            exit = fadeOut(IridiumMotion.screenExitSpec()),
            boundsTransform = IridiumMotion.coverMorphTransform(),
            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
            ),
        )
    }
}

/**
 * Registers the full-screen reader root as the destination of [sharedCover]
 * for [bookId], so the book card expands into the screen and shrinks back
 * into the card when navigating back.
 */
@Composable
fun Modifier.sharedBookContainer(bookId: String): Modifier {
    if (!LocalExpressiveMotionEnabled.current) return this
    val scope = LocalSharedTransitionScope.current ?: return this
    val animatedScope = LocalNavAnimatedVisibilityScope.current ?: return this
    return with(scope) {
        sharedBounds(
            rememberSharedContentState(key = bookCoverSharedKey(bookId)),
            animatedScope,
            enter = fadeIn(IridiumMotion.screenEnterSpec()),
            exit = fadeOut(IridiumMotion.screenExitSpec()),
            boundsTransform = IridiumMotion.coverMorphTransform(),
            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
            ),
        )
    }
}

/** Standard screen enter/exit: slide + fade, honoring the motion preference. */
fun screenEnter(expressive: Boolean = true): EnterTransition =
    if (!expressive) {
        fadeIn(animationSpec = IridiumMotion.calmFadeSpec())
    } else {
        // Full-width slide-in over fade (the reference push personality): entering
        // content travels the full width while the parent parallaxes out.
        fadeIn(animationSpec = IridiumMotion.screenEnterSpec()) + slideInHorizontally(
            animationSpec = IridiumMotion.screenEnterSpec(),
            initialOffsetX = { it },
        )
    }

fun screenExit(expressive: Boolean = true): ExitTransition =
    if (!expressive) {
        fadeOut(animationSpec = IridiumMotion.calmFadeSpec())
    } else {
        fadeOut(animationSpec = IridiumMotion.screenExitSpec()) + slideOutHorizontally(
            animationSpec = IridiumMotion.screenExitSpec(),
            targetOffsetX = { -it / 4 },
        )
    }

fun screenPopEnter(expressive: Boolean = true): EnterTransition =
    if (!expressive) {
        fadeIn(animationSpec = IridiumMotion.calmFadeSpec())
    } else {
        fadeIn(animationSpec = IridiumMotion.screenEnterSpec()) + slideInHorizontally(
            animationSpec = IridiumMotion.screenEnterSpec(),
            initialOffsetX = { -it / 4 },
        )
    }

fun screenPopExit(expressive: Boolean = true): ExitTransition =
    if (!expressive) {
        fadeOut(animationSpec = IridiumMotion.calmFadeSpec())
    } else {
        // No fade out on expressive pop exit: system predictive back scrubs
        // this transition directly, keeping the surface fully opaque as it
        // pulls away to reveal the parent beneath.
        slideOutHorizontally(
            animationSpec = IridiumMotion.screenExitSpec(),
            targetOffsetX = { it },
        )
    }

/**
 * Wizard-handoff enter: completing onboarding lands on Main with a fade, not
 * a lateral push — a forward completion reads as arrival.
 */
fun wizardEnter(expressive: Boolean = true): EnterTransition =
    fadeIn(
        animationSpec = if (expressive) {
            IridiumMotion.screenEnterSpec()
        } else {
            IridiumMotion.calmFadeSpec()
        },
    )

/** Wizard-handoff exit: the onboarding screen dissolves as Main arrives. */
fun wizardExit(expressive: Boolean = true): ExitTransition =
    fadeOut(
        animationSpec = if (expressive) {
            IridiumMotion.screenExitSpec()
        } else {
            IridiumMotion.calmFadeSpec()
        },
    )

/** Reader opens with a GPU-only fade + subtle scale (no AndroidView remeasure). */
fun readerEnter(expressive: Boolean = true): EnterTransition =
    if (!expressive) {
        fadeIn(animationSpec = IridiumMotion.calmFadeSpec())
    } else {
        fadeIn(animationSpec = IridiumMotion.readerEnterSpec()) +
            scaleIn(
                initialScale = 0.94f,
                animationSpec = IridiumMotion.fastSpatialSpec(),
            )
    }

fun readerExit(expressive: Boolean = true): ExitTransition =
    if (!expressive) {
        fadeOut(animationSpec = IridiumMotion.calmFadeSpec())
    } else {
        fadeOut(animationSpec = IridiumMotion.readerExitSpec()) +
            scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(
                    durationMillis = IridiumMotion.ReaderFadeOutMs,
                    easing = IridiumMotion.EmphasizedAccelerate,
                ),
            )
    }
