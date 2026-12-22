package com.sameerasw.essentials.ui.features.display

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.modifiers.LocalHighlightSetting
import com.sameerasw.essentials.ui.modifiers.LocalWhatsNewScope
import com.sameerasw.essentials.ui.modifiers.whatsNewFeature
import com.sameerasw.essentials.ui.navigation.islandDefaultsCategoryForHighlight
import com.sameerasw.essentials.viewmodels.MainViewModel

internal enum class IslandDefaultsCategory(val title: Int, val description: Int, val icon: Int) {
    VISIBILITY(R.string.island_defaults_visibility_title, R.string.island_defaults_visibility_desc, R.drawable.rounded_visibility_24),
    NOTIFICATIONS(R.string.island_section_notifications, R.string.island_defaults_notification_desc, R.drawable.rounded_notifications_unread_24),
    BUBBLES(R.string.island_defaults_bubbles_title, R.string.island_defaults_bubbles_desc, R.drawable.rounded_bubble_24),
    BRIEF(R.string.island_settings_daily_summary, R.string.island_defaults_brief_desc, R.drawable.rounded_calendar_today_24),
}

@Composable
internal fun IslandRuleDefaultsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenTiming: () -> Unit,
    highlightSetting: String?,
    isActive: Boolean = true,
) {
    var category by rememberSaveable(highlightSetting) {
        mutableStateOf(islandDefaultsCategoryForHighlight(highlightSetting))
    }
    var activeHighlight by rememberSaveable(highlightSetting) { mutableStateOf(highlightSetting) }
    fun back() {
        if (category == null) onBack()
        else {
            category = null
            activeHighlight = null
        }
    }
    BackHandler(enabled = isActive && category != null, onBack = ::back)

    RulePage(category?.title ?: R.string.island_rule_defaults_title, ::back) {
        CompositionLocalProvider(
            LocalHighlightSetting provides activeHighlight,
            LocalWhatsNewScope provides ISLAND_BEHAVIOR_FEATURE_ID,
        ) {
            val current = category
            if (current == null) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    fun open(next: IslandDefaultsCategory) {
                        activeHighlight = null
                        category = next
                    }
                    val visibility = IslandDefaultsCategory.VISIBILITY
                    DefaultsCategoryRow(visibility.title, visibility.description, visibility.icon) { open(visibility) }
                    DefaultsCategoryRow(R.string.island_rule_sources_title, R.string.island_rule_sources_summary, R.drawable.rounded_apps_24, onClick = onOpenSources)
                    for (item in listOf(IslandDefaultsCategory.NOTIFICATIONS, IslandDefaultsCategory.BUBBLES, IslandDefaultsCategory.BRIEF)) {
                        val highlight = if (item == IslandDefaultsCategory.BRIEF) Modifier.whatsNewFeature(ISLAND_BRIEF_FEATURE_ID) else Modifier
                        DefaultsCategoryRow(item.title, item.description, item.icon, modifier = highlight) { open(item) }
                    }
                    DefaultsCategoryRow(R.string.island_section_duration, R.string.island_settings_duration_summary, R.drawable.rounded_timer_24, onClick = onOpenTiming)
                }
            } else {
                key(current) {
                    IslandBehaviorDefaults(
                        viewModel = viewModel,
                        category = current,
                        highlightSetting = activeHighlight,
                        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    )
                }
            }
        }
    }
}

@Composable
private fun DefaultsCategoryRow(title: Int, description: Int, icon: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    RoundedCardContainer {
        IconToggleItem(
            iconRes = icon,
            modifier = modifier,
            title = stringResource(title),
            description = stringResource(description),
            showToggle = false,
            onClick = onClick,
            trailingContent = { Icon(painterResource(R.drawable.rounded_chevron_right_24), null) },
        )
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
