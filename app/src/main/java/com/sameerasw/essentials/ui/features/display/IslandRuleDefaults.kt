package com.sameerasw.essentials.ui.features.display

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.modifiers.LocalHighlightSetting
import com.sameerasw.essentials.ui.modifiers.LocalWhatsNewScope
import com.sameerasw.essentials.viewmodels.MainViewModel

@Composable
internal fun IslandRuleDefaultsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenTiming: () -> Unit,
    highlightSetting: String?,
) {
    RulePage(R.string.island_rule_defaults_title, onBack) {
        CompositionLocalProvider(
            LocalHighlightSetting provides highlightSetting,
            LocalWhatsNewScope provides ISLAND_BEHAVIOR_FEATURE_ID,
        ) {
            IslandBehaviorDefaults(
                viewModel = viewModel,
                onOpenSources = onOpenSources,
                onOpenTiming = onOpenTiming,
                highlightSetting = highlightSetting,
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            )
        }
    }
}

@Composable
internal fun IslandRuleTimingScreen(viewModel: MainViewModel, onBack: () -> Unit, highlightSetting: String?) {
    RulePage(R.string.island_section_duration, onBack) {
        CompositionLocalProvider(
            LocalHighlightSetting provides highlightSetting,
            LocalWhatsNewScope provides ISLAND_DURATION_FEATURE_ID,
        ) {
            IslandDurationSettingsUI(
                viewModel = viewModel,
                highlightSetting = highlightSetting,
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            )
        }
    }
}
