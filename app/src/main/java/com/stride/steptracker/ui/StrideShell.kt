package com.stride.steptracker.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.core.view.WindowCompat
import com.stride.steptracker.R
import kotlinx.coroutines.launch

enum class Tracking { ON, NEEDS_PERMISSION, NO_SENSOR }

private val Tabs = listOf("Today" to R.drawable.ic_walk, "History" to R.drawable.ic_bars, "Settings" to R.drawable.ic_tune)

@Composable
fun StrideShell(dark: Boolean, today: @Composable () -> Unit, history: @Composable () -> Unit, settings: @Composable () -> Unit) {
    val pager = rememberPagerState { Tabs.size }
    val scope = rememberCoroutineScope()
    val window = LocalActivity.current?.window
    // Today has a navy header in both themes, so its status bar icons are always white.
    val lightBar = !dark && pager.targetPage != 0
    SideEffect {
        if (window != null) with(WindowCompat.getInsetsController(window, window.decorView)) {
            isAppearanceLightStatusBars = lightBar
            isAppearanceLightNavigationBars = !dark
        }
    }
    BackHandler(pager.targetPage != 0) { scope.launch { pager.animateScrollToPage(0) } }

    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            // Keeping every page composed makes the first swipe as smooth as the rest.
            HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = Tabs.size - 1) { page ->
                Box(Modifier.fillMaxSize()) {
                    when (page) { 0 -> today(); 1 -> history(); else -> settings() }
                }
            }
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tabs.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = pager.targetPage == index,
                        onClick = { scope.launch { pager.animateScrollToPage(index) } },
                        icon = { Icon(painterResource(icon), null) },
                        label = { Text(label) }
                    )
                }
            }
        }
    }
}
