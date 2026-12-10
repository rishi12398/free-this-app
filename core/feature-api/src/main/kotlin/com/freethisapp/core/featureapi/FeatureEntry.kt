package com.freethisapp.core.featureapi

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The one contract every vertical (Expenses, Cardbook, Fitness, ...) implements.
 * The app shell builds the home hub from the list of entries, so adding a vertical
 * never changes the shell.
 */
interface FeatureEntry {
    /** Stable id, used in navigation routes. */
    val id: String
    val title: String
    val icon: ImageVector
    val accent: Color

    /** Small live summary shown on the vertical's home tile, e.g. this month's spend. */
    @Composable
    fun HomeSummary()

    /** The vertical's own UI. It owns its inner navigation and calls [onExit] to go back home. */
    @Composable
    fun Content(onExit: () -> Unit)
}
