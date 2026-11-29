package com.cuberchi.virtualbezel.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.cuberchi.virtualbezel.R
import com.cuberchi.virtualbezel.bezel.BezelDiagnostics
import com.cuberchi.virtualbezel.data.BezelSettings
import com.cuberchi.virtualbezel.data.SettingsStore
import java.util.Locale

private sealed interface Route {
    data object Home : Route
    data object Settings : Route
    data object Diagnostics : Route
    data class Number(val key: NumberKey) : Route
    data object ScrollMode : Route
}

@Composable
fun BezelApp(
    store: SettingsStore,
    serviceEnabled: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
) {
    val settings by store.settings.collectAsState()
    val diagnostics by BezelDiagnostics.state.collectAsState()
    var route by remember { mutableStateOf<Route>(Route.Home) }

    BackHandler(enabled = route != Route.Home) { route = Route.Home }

    VirtualBezelTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BezelColors.Background),
        ) {
            when (val current = route) {
                Route.Home -> HomeScreen(
                    settings = settings,
                    serviceEnabled = serviceEnabled,
                    regionFailed = diagnostics.regionFailed,
                    onToggleOverlay = { enabled ->
                        store.update { it.copy(overlayEnabled = enabled) }
                    },
                    onOpenSettings = { route = Route.Settings },
                    onEnableService = onOpenAccessibilitySettings,
                    onOpenDiagnostics = { route = Route.Diagnostics },
                )

                Route.Settings -> SettingsScreen(
                    settings = settings,
                    serviceEnabled = serviceEnabled,
                    onBack = { route = Route.Home },
                    onOpenAccessibility = onOpenAccessibilitySettings,
                    onOpenDiagnostics = { route = Route.Diagnostics },
                    onEdit = { key -> route = Route.Number(key) },
                    onScrollMode = { route = Route.ScrollMode },
                    onUpdate = { transform -> store.update(transform) },
                    onReset = { store.reset() },
                )

                Route.Diagnostics -> DiagnosticsScreen(
                    settings = settings,
                    onBack = { route = Route.Settings },
                    onUpdate = { transform -> store.update(transform) },
                )

                is Route.Number -> NumberEditorScreen(
                    title = stringResource(current.key.titleRes),
                    unit = stringResource(current.key.unitRes),
                    hint = numberHint(current.key, settings),
                    value = current.key.valueIn(settings),
                    min = current.key.min,
                    max = current.key.max,
                    step = current.key.step,
                    onValueChange = { value ->
                        store.update { s -> current.key.withValue(s, value) }
                    },
                    onBack = { route = Route.Settings },
                )

                Route.ScrollMode -> ScrollModeScreen(
                    current = settings.scrollMode,
                    onSelect = { mode ->
                        store.update { it.copy(scrollMode = mode) }
                        route = Route.Settings
                    },
                    onBack = { route = Route.Settings },
                )
            }
        }
    }
}

@Composable
private fun numberHint(key: NumberKey, settings: BezelSettings): String = when (key) {
    NumberKey.SENSITIVITY ->
        stringResource(R.string.hint_sensitivity, formatDegrees(settings.gainDpPerDegree))

    else -> stringResource(key.hintRes)
}

private fun formatDegrees(value: Float): String {
    val rounded = Math.round(value * 10f) / 10f
    return if (rounded == rounded.toInt().toFloat()) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.getDefault(), "%.1f", rounded)
    }
}
