/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Background Services & Receivers
 * File: AppUpdateWorker.kt
 * Description: Background service component for AppUpdateWorker.kt.
 */

package com.sameerasw.essentials.services

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.data.repository.UpdateRepository
import com.sameerasw.essentials.utils.UpdateNotificationHelper
import com.sameerasw.essentials.viewmodels.MainViewModel
import com.sameerasw.essentials.utils.WearUpdateManager

class AppUpdateWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        Log.d("AppUpdateWorker", "Executing periodic update check")
        val context = applicationContext
        val settingsRepository = SettingsRepository(context)
        val updateRepository = UpdateRepository()

        return try {
            val isAutoUpdateEnabled =
                settingsRepository.getBoolean(
                    SettingsRepository.KEY_AUTO_UPDATE_ENABLED,
                    true,
                )
            if (!isAutoUpdateEnabled) {
                return Result.success()
            }

            val isPreReleaseEnabled =
                settingsRepository.getBoolean(
                    SettingsRepository.KEY_CHECK_PRE_RELEASES_ENABLED,
                    false,
                )

            val result = updateRepository.checkForUpdates(isPreReleaseEnabled)
            MainViewModel.lastUpdateCheck.value = result
            val updateInfo = result.fork ?: return Result.retry()
            if (updateInfo.isUpdateAvailable &&
                settingsRepository.getBoolean(SettingsRepository.KEY_UPDATE_NOTIFICATION_ENABLED, true)
            ) {
                UpdateNotificationHelper.showUpdateNotification(
                    context,
                    updateInfo.versionName,
                    updateInfo.downloadUrl,
                )
            }

            val watchUpdate = WearUpdateManager.refresh(context)
            if (watchUpdate?.isUpdateAvailable == true &&
                settingsRepository.getBoolean(SettingsRepository.KEY_UPDATE_NOTIFICATION_ENABLED, true)
            ) {
                UpdateNotificationHelper.showWearUpdateNotification(context, watchUpdate.versionName)
            }

            settingsRepository.putLong(
                SettingsRepository.KEY_LAST_UPDATE_CHECK_TIME,
                System.currentTimeMillis(),
            )

            Result.success()
        } catch (e: Exception) {
            Log.e("AppUpdateWorker", "Error during periodic update check", e)
            Result.retry()
        }
    }
}
