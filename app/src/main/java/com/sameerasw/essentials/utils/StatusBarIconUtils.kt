/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Utilities - General
 * File: StatusBarIconUtils.kt
 * Description: Utility helper for StatusBarIconUtils.kt.
 */

package com.sameerasw.essentials.utils

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.core.content.edit
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.StatusBarIconBlacklistPolicy
import com.sameerasw.essentials.domain.StatusBarIconRegistry
import com.sameerasw.essentials.viewmodels.StatusBarIconViewModel

/**
 * Extensions and utilities for managing statusbar icon visibility
 */

private const val ICON_BLACKLIST_KEY = "icon_blacklist"
private const val MOTOROLA_IMS_ICON = "ims"
private val CLOCK_POSITION_BLACKLIST_NAMES =
    setOf("left_clock_position", "middle_clock_position", "right_clock_position")

private data class SecureSettingRead(
    val succeeded: Boolean,
    val value: String?,
)

fun writeSecureSetting(
    context: Context,
    key: String,
    value: String?,
): Boolean {
    if (PermissionUtils.canWriteSecureSettings(context)) {
        try {
            if (Settings.Secure.putString(context.contentResolver, key, value)) return true
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    if (!ShellUtils.hasPermission(context)) return false
    val command =
        if (value == null) {
            "settings delete secure $key"
        } else {
            "settings put secure $key ${ShellUtils.quoteArg(value)}"
        }
    ShellUtils.runCommand(context, command, notifyOnError = false)
    return true
}

/**
 * Reconcile the icon blacklist while preserving entries not owned by Essentials.
 */
fun updateIconBlacklistSetting(
    context: Context,
    blacklistNames: Set<String>,
    motorolaImsHiddenOverride: Boolean? = null,
): Boolean {
    val prefs = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
    val isEnabled =
        prefs.getBoolean(SettingsRepository.KEY_STATUS_BAR_ICON_CONTROL_ENABLED, false)
    val motorolaImsHidden =
        prefs.getBoolean(StatusBarIconViewModel.PREF_MOTOROLA_IMS_HIDDEN, false)
    val current = readIconBlacklistSetting(context)
    if (!current.succeeded) return false

    val isMotorola = StatusBarIconBlacklistPolicy.isMotorolaManufacturer(Build.MANUFACTURER)
    val baselineKey = StatusBarIconViewModel.PREF_MOTOROLA_IMS_PREEXISTING
    if (isMotorola && isEnabled && !prefs.contains(baselineKey)) {
        prefs.edit {
            putBoolean(baselineKey, current.value.orEmpty().split(',').any { it.trim() == MOTOROLA_IMS_ICON })
        }
    }
    val managesMotorolaIms = isMotorola && (isEnabled || prefs.contains(baselineKey))
    val position =
        prefs.getInt(StatusBarIconViewModel.PREF_CLOCK_POSITION, 0)
    val managedNames =
        buildSet {
            StatusBarIconRegistry.ALL_ICONS.forEach { addAll(it.blacklistNames) }
            addAll(CLOCK_POSITION_BLACKLIST_NAMES)
            if (managesMotorolaIms) add(MOTOROLA_IMS_ICON)
        }
    val desiredNames =
        buildSet {
            if (isEnabled) {
                addAll(blacklistNames)
                addAll(clockPositionBlacklist(position))
            }
            val preservePreexistingIms =
                prefs.getBoolean(StatusBarIconViewModel.PREF_MOTOROLA_IMS_PREEXISTING, false)
            val shouldHideIms =
                StatusBarIconBlacklistPolicy.shouldHideMotorolaIms(
                    iconControlEnabled = isEnabled,
                    hideRequested = motorolaImsHidden,
                    wasPresentBeforeEssentials = preservePreexistingIms,
                    hideOverride = motorolaImsHiddenOverride,
                )
            if (managesMotorolaIms && shouldHideIms) add(MOTOROLA_IMS_ICON)
        }
    val updated =
        StatusBarIconBlacklistPolicy.reconcile(
            currentBlacklist = current.value,
            managedNames = managedNames,
            desiredNames = desiredNames,
        )
    val succeeded = updated == current.value || writeSecureSetting(context, ICON_BLACKLIST_KEY, updated)
    if (succeeded && managesMotorolaIms && !isEnabled) {
        prefs.edit { remove(baselineKey) }
    }
    return succeeded
}

fun applySavedStatusBarIconBlacklist(context: Context) {
    val prefs = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
    val visibilities =
        StatusBarIconRegistry.ALL_ICONS.associate { icon ->
            icon.id to prefs.getBoolean(icon.preferencesKey, icon.defaultVisible)
        }
    updateIconBlacklistSetting(context, StatusBarIconRegistry.getBlacklistNames(visibilities))
}

fun isIconBlacklistEntryPresent(
    context: Context,
    entry: String,
): Boolean {
    val current = readIconBlacklistSetting(context)
    return current.succeeded && current.value.orEmpty().split(',').any { it.trim() == entry }
}

private fun readIconBlacklistSetting(context: Context): SecureSettingRead {
    if (PermissionUtils.canWriteSecureSettings(context)) {
        try {
            return SecureSettingRead(
                succeeded = true,
                value = Settings.Secure.getString(context.contentResolver, ICON_BLACKLIST_KEY),
            )
        } catch (_: Exception) {
        }
    }

    if (!ShellUtils.hasPermission(context)) {
        return SecureSettingRead(succeeded = false, value = null)
    }
    val value =
        ShellUtils.runCommandWithOutput(
            context,
            "settings get secure $ICON_BLACKLIST_KEY",
            notifyOnError = false,
        )?.takeIf { it.isNotBlank() } ?: return SecureSettingRead(succeeded = false, value = null)
    return SecureSettingRead(
        succeeded = true,
        value = value.takeUnless { it == "null" },
    )
}

private fun clockPositionBlacklist(position: Int): Set<String> =
    when (position) {
        1 -> setOf("right_clock_position", "middle_clock_position")
        2 -> setOf("left_clock_position", "right_clock_position")
        3 -> setOf("left_clock_position", "middle_clock_position")
        else -> emptySet()
    }

/**
 * Save icon visibility to shared preferences
 */
fun saveIconVisibilities(
    context: Context,
    visibilities: Map<String, Boolean>,
) {
    val prefs = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
    prefs.edit {
        for ((iconId, isVisible) in visibilities) {
            putBoolean("icon_${iconId}_visible", isVisible)
        }
    }
}

/**
 * Load icon visibility from shared preferences
 */
fun loadIconVisibilities(
    context: Context,
    defaultVisibilities: Map<String, Boolean>,
): Map<String, Boolean> {
    val prefs = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
    return defaultVisibilities.mapValues { (iconId, default) ->
        prefs.getBoolean("icon_${iconId}_visible", default)
    }
}

/**
 * Reset all icon visibility settings to defaults
 */
fun resetAllIconVisibilities(
    context: Context,
    defaultVisibilities: Map<String, Boolean>,
) {
    val prefs = context.getSharedPreferences("essentials_prefs", Context.MODE_PRIVATE)
    prefs.edit {
        for ((iconId, default) in defaultVisibilities) {
            putBoolean("icon_${iconId}_visible", default)
        }
    }
}
