package com.sameerasw.essentials.island.model

import com.sameerasw.essentials.data.repository.SettingsRepository

internal fun SettingsRepository.islandHiding() = IslandHiding(
    landscape = !isFoldableDevice() && !isIslandKeepOnLandscapeEnabled(),
    fullscreen = !isIslandKeepInFullscreenEnabled(),
    owner = isIslandHideInOwnerAppEnabled(),
    mediaOwner = isIslandHideMediaInOwnerAppEnabled(),
    navigationOwner = isIslandNavigationHideInAppEnabled(),
)
