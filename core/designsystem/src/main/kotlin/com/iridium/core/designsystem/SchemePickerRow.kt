package com.iridium.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.iridium.core.model.AppColorScheme
import com.iridium.core.model.ThemeMode
import com.iridium.core.model.ThemePreferences

/** Whether the named scheme is currently in effect (dynamic off + match). */
fun isSchemeSelected(
    dynamicColor: Boolean,
    current: AppColorScheme,
    choice: AppColorScheme,
): Boolean = !dynamicColor && current == choice

/**
 * Scrollable system and preset palettes with previews for onboarding and settings.
 */
@Composable
fun SchemePickerRow(
    theme: ThemePreferences,
    onDynamic: () -> Unit,
    onScheme: (AppColorScheme) -> Unit,
    modifier: Modifier = Modifier,
    pagePreviews: Boolean = false,
) {
    val darkTheme = when (theme.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val spacing = 12.dp
        val cardWidth = ((maxWidth - spacing * 2) / 3.15f).coerceIn(96.dp, 132.dp)
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        ) {
            key("dynamic") {
                SchemeOption(
                    label = "Dynamic",
                    selected = theme.dynamicColor,
                    onClick = onDynamic,
                    darkTheme = darkTheme,
                    dynamicColor = true,
                    choice = AppColorScheme.IRIDIUM,
                    amoled = theme.amoled,
                    pagePreview = pagePreviews,
                    cardWidth = cardWidth,
                )
            }
            AppColorScheme.entries.forEach { choice ->
                key(choice) {
                    SchemeOption(
                        label = choice.displayName,
                        selected = isSchemeSelected(theme.dynamicColor, theme.colorScheme, choice),
                        onClick = { onScheme(choice) },
                        darkTheme = darkTheme,
                        dynamicColor = false,
                        choice = choice,
                        amoled = theme.amoled,
                        pagePreview = pagePreviews,
                        cardWidth = cardWidth,
                    )
                }
            }
        }
    }
}

@Composable
private fun SchemeOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    darkTheme: Boolean,
    dynamicColor: Boolean,
    choice: AppColorScheme,
    amoled: Boolean,
    pagePreview: Boolean,
    cardWidth: Dp,
) {
    val haptics = rememberIridiumHaptics()
    val optionShape = RoundedCornerShape(16.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(cardWidth)
            .padding(vertical = 2.dp)
            .selectable(
                selected = selected,
                onClick = {
                    haptics(IridiumHaptic.Select)
                    onClick()
                },
                role = Role.RadioButton,
            ),
    ) {
        IridiumTheme(
            darkTheme = darkTheme,
            dynamicColor = dynamicColor,
            colorScheme = choice,
            amoled = amoled,
            expressiveMotion = false,
        ) {
            if (pagePreview) {
                PalettePage(selected = selected, shape = optionShape)
            } else {
                PhoneMockup(selected = selected)
            }
        }
        Text(
            text = label,
            style = if (pagePreview) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
            fontWeight = if (selected && pagePreview) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = if (pagePreview) Int.MAX_VALUE else 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected || !pagePreview) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp, bottom = if (pagePreview) 2.dp else 0.dp).fillMaxWidth(),
        )
    }
}

@Composable
private fun PalettePage(
    selected: Boolean,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
) {
    val colors = MaterialTheme.colorScheme
    val expressive = LocalExpressiveMotionEnabled.current
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.outlineVariant,
        animationSpec = if (expressive) IridiumMotion.defaultEffectsSpec() else IridiumMotion.calmFadeSpec(),
        label = "paletteBorderColor",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        animationSpec = if (expressive) IridiumMotion.fastSpatialSpec() else IridiumMotion.calmFadeSpec(),
        label = "paletteBorderWidth",
    )
    Surface(
        shape = shape,
        color = colors.background,
        border = BorderStroke(
            width = borderWidth,
            color = borderColor,
        ),
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
    ) {
        Column(
            modifier = Modifier.heightIn(min = 76.dp).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Aa", color = colors.onBackground, style = MaterialTheme.typography.titleLarge)
                AnimatedVisibility(
                    visible = selected,
                    enter = fadeIn(IridiumMotion.defaultEffectsSpec()) +
                        scaleIn(IridiumMotion.fastSpatialSpec(), initialScale = 0.6f),
                    exit = fadeOut(IridiumMotion.defaultEffectsSpec()) +
                        scaleOut(IridiumMotion.fastSpatialSpec(), targetScale = 0.6f),
                ) {
                    Icon(
                        imageVector = IridiumIcons.Check,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Box(Modifier.fillMaxWidth(0.68f).height(4.dp).background(colors.primary, CircleShape))
            Box(Modifier.fillMaxWidth(0.48f).height(4.dp).background(colors.onBackground.copy(alpha = 0.40f), CircleShape))
        }
    }
}

@Composable
private fun PhoneMockup(selected: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.background,
        border = if (selected) {
            BorderStroke(4.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 16f)
            .padding(4.dp)
            .clip(MaterialTheme.shapes.medium),
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .height(8.dp)
                        .weight(1f)
                        .background(
                            MaterialTheme.colorScheme.onSurface,
                            MaterialTheme.shapes.extraSmall,
                        ),
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .height(10.dp)
                    .fillMaxWidth(0.7f)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.shapes.extraSmall,
                    ),
            )
            Spacer(Modifier.height(4.dp))
            repeat(2) {
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                            MaterialTheme.shapes.extraSmall,
                        ),
                )
                Spacer(Modifier.height(3.dp))
            }
            Spacer(Modifier.weight(1f))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.align(Alignment.End),
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(
                            MaterialTheme.colorScheme.tertiaryContainer,
                            CircleShape,
                        ),
                )
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}
