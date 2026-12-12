package com.imhamiddev.wgclient.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imhamiddev.wgclient.R

private enum class Tab(val label: Int) {
    HOME(R.string.nav_home), USAGE(R.string.nav_usage), SETTINGS(R.string.nav_settings)
}

private fun Tab.icon() = when (this) {
    Tab.HOME -> Icons.Rounded.Home
    Tab.USAGE -> Icons.Rounded.BarChart
    Tab.SETTINGS -> Icons.Rounded.Settings
}

@Composable
fun AppRoot(vm: MainViewModel) {
    val ctx = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var editId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSheet by rememberSaveable { mutableStateOf(false) }
    val tunnels by vm.tunnels.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        vm.messages.collect { m ->
            snackbar.showSnackbar(ctx.getString(m.resId, *m.args.toTypedArray()))
        }
    }

    AnimatedContent(
        targetState = editId,
        transitionSpec = {
            if (targetState != null) (slideInHorizontally(tween(300)) { it / 5 } + fadeIn(tween(300))) togetherWith fadeOut(tween(200))
            else fadeIn(tween(250)) togetherWith (slideOutHorizontally(tween(300)) { it / 5 } + fadeOut(tween(200)))
        },
        label = "route",
    ) { id ->
        if (id != null) {
            TunnelEditScreen(vm, id, snackbar) { editId = null }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 720.dp
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbar) },
                    bottomBar = {
                        if (!wide) NavigationBar {
                            Tab.entries.forEach { t ->
                                NavigationBarItem(
                                    selected = tab == t, onClick = { tab = t },
                                    icon = { Icon(t.icon(), null) }, label = { Text(stringResource(t.label)) },
                                )
                            }
                        }
                    },
                    floatingActionButton = {
                        if (tab == Tab.HOME && tunnels.isNotEmpty()) {
                            ExtendedFloatingActionButton(
                                onClick = { showSheet = true },
                                icon = { Icon(Icons.Rounded.Add, null) },
                                text = { Text(stringResource(R.string.add_config)) },
                            )
                        }
                    },
                ) { inner ->
                    Row(Modifier.fillMaxSize()) {
                        if (wide) NavigationRail(Modifier.padding(top = inner.calculateTopPadding())) {
                            Tab.entries.forEach { t ->
                                NavigationRailItem(
                                    selected = tab == t, onClick = { tab = t },
                                    icon = { Icon(t.icon(), null) }, label = { Text(stringResource(t.label)) },
                                )
                            }
                        }
                        AnimatedContent(
                            targetState = tab,
                            modifier = Modifier.weight(1f),
                            transitionSpec = {
                                (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 24 }) togetherWith fadeOut(tween(120))
                            },
                            label = "tab",
                        ) { t ->
                            val pad = PaddingValues(
                                top = inner.calculateTopPadding(),
                                bottom = inner.calculateBottomPadding(),
                            )
                            when (t) {
                                Tab.HOME -> HomeScreen(vm, wide, { editId = it }, { showSheet = true }, pad)
                                Tab.USAGE -> UsageScreen(vm, pad)
                                Tab.SETTINGS -> SettingsScreen(vm, pad)
                            }
                        }
                    }
                }
            }
        }
    }

    AddConfigHost(vm, showSheet) { showSheet = false }
}
