package com.imhamiddev.wgclient.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Top-level destinations. HOME is the connect screen; the others slide in over it. */
enum class Route { HOME, CONFIGS, USAGE, SETTINGS }

@Composable
fun AppRoot(vm: MainViewModel) {
    val ctx = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var route by rememberSaveable { mutableStateOf(Route.HOME) }
    var editId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.messages.collect { m ->
            snackbar.showSnackbar(ctx.getString(m.resId, *m.args.toTypedArray()))
        }
    }

    BackHandler(enabled = route != Route.HOME && editId == null) { route = Route.HOME }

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
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbar) },
                ) { inner ->
                    AnimatedContent(
                        targetState = route,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = {
                            if (targetState == Route.HOME) {
                                fadeIn(tween(240)) togetherWith (slideOutHorizontally(tween(260)) { it / 6 } + fadeOut(tween(160)))
                            } else {
                                (slideInHorizontally(tween(280)) { it / 6 } + fadeIn(tween(260))) togetherWith fadeOut(tween(140))
                            }
                        },
                        label = "route-screen",
                    ) { r ->
                        val pad = PaddingValues(
                            top = inner.calculateTopPadding(),
                            bottom = inner.calculateBottomPadding(),
                        )
                        val back = { route = Route.HOME }
                        when (r) {
                            Route.HOME -> HomeScreen(
                                vm, wide, { editId = it }, { showSheet = true }, { route = it }, pad,
                            )
                            Route.CONFIGS -> ConfigsScreen(
                                vm, pad, onBack = back, onEdit = { editId = it },
                                onAdd = { showSheet = true }, onPicked = back,
                            )
                            Route.USAGE -> UsageScreen(vm, pad, back)
                            Route.SETTINGS -> SettingsScreen(vm, pad, back)
                        }
                    }
                }
            }
        }
    }

    AddConfigHost(vm, showSheet) { showSheet = false }
}
