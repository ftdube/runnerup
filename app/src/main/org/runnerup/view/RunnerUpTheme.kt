/*
 * Copyright (C) 2026 RunnerUp contributors
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.runnerup.view

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.runnerup.R

// Text without a style
private val RunnerUpTypography = Typography(
    bodyLarge = TextStyle(
        fontSize = 14.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = true),
    ),
)

/**
 * The colours of the app, from the RunnerUp navy.
 *
 * They are resources, as the dialogs that are still Android views use them too. The app bar has the
 * navy itself, `primaryContainer`.
 */
@Composable
private fun runnerUpDarkColorScheme() = darkColorScheme(
    primary = colorResource(R.color.md_theme_primary),
    onPrimary = colorResource(R.color.md_theme_onPrimary),
    primaryContainer = colorResource(R.color.md_theme_primaryContainer),
    onPrimaryContainer = colorResource(R.color.md_theme_onPrimaryContainer),
    inversePrimary = colorResource(R.color.md_theme_inversePrimary),
    secondary = colorResource(R.color.md_theme_secondary),
    onSecondary = colorResource(R.color.md_theme_onSecondary),
    secondaryContainer = colorResource(R.color.md_theme_secondaryContainer),
    onSecondaryContainer = colorResource(R.color.md_theme_onSecondaryContainer),
    tertiary = colorResource(R.color.md_theme_tertiary),
    onTertiary = colorResource(R.color.md_theme_onTertiary),
    tertiaryContainer = colorResource(R.color.md_theme_tertiaryContainer),
    onTertiaryContainer = colorResource(R.color.md_theme_onTertiaryContainer),
    error = colorResource(R.color.md_theme_error),
    onError = colorResource(R.color.md_theme_onError),
    errorContainer = colorResource(R.color.md_theme_errorContainer),
    onErrorContainer = colorResource(R.color.md_theme_onErrorContainer),
    background = colorResource(R.color.md_theme_surface),
    onBackground = colorResource(R.color.md_theme_onSurface),
    surface = colorResource(R.color.md_theme_surface),
    onSurface = colorResource(R.color.md_theme_onSurface),
    surfaceVariant = colorResource(R.color.md_theme_outlineVariant),
    onSurfaceVariant = colorResource(R.color.md_theme_onSurfaceVariant),
    surfaceTint = colorResource(R.color.md_theme_primary),
    inverseSurface = colorResource(R.color.md_theme_onSurface),
    inverseOnSurface = colorResource(R.color.md_theme_inverseOnSurface),
    outline = colorResource(R.color.md_theme_outline),
    outlineVariant = colorResource(R.color.md_theme_outlineVariant),
    surfaceBright = colorResource(R.color.md_theme_surfaceBright),
    surfaceDim = colorResource(R.color.md_theme_surface),
    surfaceContainerLowest = colorResource(R.color.md_theme_surfaceContainerLowest),
    surfaceContainerLow = colorResource(R.color.md_theme_surfaceContainerLow),
    surfaceContainer = colorResource(R.color.md_theme_surfaceContainer),
    surfaceContainerHigh = colorResource(R.color.md_theme_surfaceContainerHigh),
    surfaceContainerHighest = colorResource(R.color.md_theme_surfaceContainerHighest),
)

@Composable
fun RunnerUpTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = runnerUpDarkColorScheme(),
        typography = RunnerUpTypography,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
            content = content,
        )
    }
}
