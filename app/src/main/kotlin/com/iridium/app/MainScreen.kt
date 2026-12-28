package com.iridium.app

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.iridium.core.designsystem.IridiumEnter
import com.iridium.core.designsystem.IridiumEnterKind
import com.iridium.core.designsystem.IridiumIcons
import com.iridium.core.designsystem.IridiumMotion
import com.iridium.core.designsystem.LocalExpressiveMotionEnabled
import com.iridium.core.designsystem.LocalNavAnimatedVisibilityScope
import com.iridium.core.model.Book
import com.iridium.feature.history.impl.StatsTabContent
import com.iridium.feature.library.impl.LibraryTabContent
import com.iridium.feature.onboarding.api.OnboardingRoute
import com.iridium.feature.settings.impl.SettingsTabContent
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

/** Top-level main viewport: Library, Stats and Settings as tabs. */
@Serializable
object MainRoute

/** Survives process death so the resume button doesn't vanish after a kill. */
private val ResumeTargetSaver: Saver<Book?, Any> = Saver(
    save = { book -> book?.let { listOf(it.id, it.title, it.progress) } },
    restore = { saved ->
        @Suppress("UNCHECKED_CAST")
        (saved as? List<Any>)?.let { parts ->
            Book(
                id = parts[0] as String,
                title = parts[1] as String,
                sourcePath = "",
                progress = (parts[2] as Number).toFloat(),
                sourceDisplayName = "",
            )
        }
    },
)

fun NavController.navigateToMain() {
    navigate(MainRoute) {
        popUpTo(OnboardingRoute) { inclusive = true }
        launchSingleTop = true
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
fun NavGraphBuilder.mainScreen(
    onReadClick: (String) -> Unit,
    onOpenChapter: (bookId: String, href: String) -> Unit,
    appVersion: String,
    onLicensesClick: () -> Unit = {},
) {
    composable<MainRoute> {
        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
            MainScreen(
                onReadClick = onReadClick,
                onOpenChapter = onOpenChapter,
                appVersion = appVersion,
                onLicensesClick = onLicensesClick,
            )
        }
    }
}

/**
 * Main viewport: tabs live under one floating navigator (plus a resume
 * circle), each keeping its own state so a settings visit never loses the
 * grid's scroll position. System back jumps home to the library.
 */
@OptIn(
    ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun MainScreen(
    onReadClick: (String) -> Unit,
    onOpenChapter: (bookId: String, href: String) -> Unit,
    appVersion: String,
    onLicensesClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(LIBRARY_TAB) }
    val tabStateHolder = rememberSaveableStateHolder()

    val expressiveMotion = LocalExpressiveMotionEnabled.current
    val backPreview = remember { Animatable(0f) }
    PredictiveBackHandler(enabled = selectedTab != LIBRARY_TAB) { progress ->
        try {
            progress.collect { backPreview.snapTo(it.progress) }
            selectedTab = LIBRARY_TAB
            backPreview.snapTo(0f)
        } catch (e: CancellationException) {
            backPreview.animateTo(
                0f,
                animationSpec = if (expressiveMotion) {
                    IridiumMotion.defaultSpatialSpec()
                } else {
                    IridiumMotion.calmFadeSpec()
                },
            )
            throw e
        }
    }

    var resume by rememberSaveable(stateSaver = ResumeTargetSaver) {
        mutableStateOf<Book?>(null)
    }

    Scaffold(
        // Top insets belong to each tab's own top bar (all three tabs draw
        // one); consuming them here too pushed every header a status-bar
        // height down the screen. Horizontal only.
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
        modifier = modifier,
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val useRail = maxWidth >= 600.dp
            val compactNavigation = maxWidth < 400.dp || maxHeight < 480.dp
            Row(Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        header = {
                            resume?.let { target ->
                                ResumeButton(
                                    title = target.title,
                                    onClick = { onReadClick(target.id) },
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                        },
                        modifier = Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
                        ),
                    ) {
                        NavigationRailItem(
                            selected = selectedTab == LIBRARY_TAB,
                            onClick = { selectedTab = LIBRARY_TAB },
                            icon = { Icon(IridiumIcons.MenuBook, contentDescription = null) },
                            label = { Text(stringResource(R.string.main_tab_library)) },
                        )
                        NavigationRailItem(
                            selected = selectedTab == STATS_TAB,
                            onClick = { selectedTab = STATS_TAB },
                            icon = { Icon(IridiumIcons.BarChart, contentDescription = null) },
                            label = { Text(stringResource(R.string.main_tab_stats)) },
                        )
                        NavigationRailItem(
                            selected = selectedTab == SETTINGS_TAB,
                            onClick = { selectedTab = SETTINGS_TAB },
                            icon = { Icon(IridiumIcons.Settings, contentDescription = null) },
                            label = { Text(stringResource(R.string.main_tab_settings)) },
                        )
                    }
                }
                Box(Modifier.weight(1f).fillMaxSize()) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            if (!expressiveMotion) {
                                fadeIn(animationSpec = IridiumMotion.calmFadeSpec()) togetherWith
                                    fadeOut(animationSpec = IridiumMotion.calmFadeSpec())
                            } else {
                                val forward = targetState > initialState
                                val sign = if (forward) 1 else -1
                                (fadeIn(animationSpec = IridiumMotion.tabEnterSpec()) +
                                    slideInHorizontally(animationSpec = IridiumMotion.fastSpatialSpec()) {
                                        sign * it / 12
                                    }) togetherWith
                                    (fadeOut(animationSpec = IridiumMotion.tabExitSpec()) +
                                        slideOutHorizontally(animationSpec = IridiumMotion.tabExitSpec()) {
                                            -sign * it / 12
                                        })
                            }
                        },
                        label = "mainTabs",
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            val pull = backPreview.value
                            translationX = pull * size.width * 0.08f
                            val settle = 1f - 0.02f * pull
                            scaleX = settle
                            scaleY = settle
                        },
                    ) { tab ->
                        tabStateHolder.SaveableStateProvider(tab) {
                            when (tab) {
                                LIBRARY_TAB -> LibraryTabContent(
                                    onReadClick = onReadClick,
                                    onOpenChapter = onOpenChapter,
                                    onResumeAvailable = { resume = it },
                                )
                                STATS_TAB -> StatsTabContent(
                                    onReadClick = onReadClick,
                                )
                                SETTINGS_TAB -> SettingsTabContent(
                                    appVersion = appVersion,
                                    onLicensesClick = onLicensesClick,
                                )
                                else -> Unit
                            }
                        }
                    }
                    if (!useRail) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (compactNavigation) 8.dp else 12.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .windowInsetsPadding(
                                    WindowInsets.navigationBarsIgnoringVisibility
                                        .only(WindowInsetsSides.Bottom)
                                        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom)),
                                )
                                .padding(bottom = if (compactNavigation) 8.dp else 16.dp),
                        ) {
                            MainNavigator(
                                selectedTab = selectedTab,
                                onSelectTab = { selectedTab = it },
                                compact = compactNavigation,
                            )
                            AnimatedVisibility(
                                visible = resume != null,
                                enter = if (expressiveMotion) {
                                    expandHorizontally(animationSpec = IridiumMotion.fastSpatialSpec()) +
                                        fadeIn(animationSpec = IridiumMotion.defaultEffectsSpec()) +
                                        scaleIn(animationSpec = IridiumMotion.heroSpring(), initialScale = 0.7f)
                                } else {
                                    fadeIn(animationSpec = IridiumMotion.calmFadeSpec())
                                },
                                exit = if (expressiveMotion) {
                                    shrinkHorizontally(animationSpec = IridiumMotion.fastSpatialSpec()) +
                                        fadeOut(animationSpec = IridiumMotion.defaultEffectsSpec()) +
                                        scaleOut(animationSpec = IridiumMotion.heroSpring(), targetScale = 0.7f)
                                } else {
                                    fadeOut(animationSpec = IridiumMotion.calmFadeSpec())
                                },
                            ) {
                                resume?.let { target ->
                                    ResumeButton(
                                        title = target.title,
                                        onClick = { onReadClick(target.id) },
                                        compact = compactNavigation,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val LIBRARY_TAB = 0
private const val STATS_TAB = 1
private const val SETTINGS_TAB = 2

