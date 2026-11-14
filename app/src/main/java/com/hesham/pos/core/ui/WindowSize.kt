package com.hesham.pos.core.ui

import android.app.Activity
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** Expanded = tablet table layouts (the wide Figma frames); otherwise the phone frames. */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun rememberIsExpandedWidth(): Boolean {
    val activity = LocalContext.current as Activity
    val windowSizeClass = calculateWindowSizeClass(activity)
    return windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded
}
