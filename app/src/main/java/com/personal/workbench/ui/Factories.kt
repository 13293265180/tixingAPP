package com.personal.workbench.ui

import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.personal.workbench.WorkbenchApp
import com.personal.workbench.feature.home.HomeViewModel
import com.personal.workbench.feature.memo.MemoViewModel
import com.personal.workbench.feature.plan.PlanViewModel
import com.personal.workbench.feature.reminder.ReminderViewModel
import com.personal.workbench.feature.settings.SettingsViewModel
import kotlinx.coroutines.launch

object Factories {

    private fun WorkbenchApp.lightTickIfEnabled() {
        appScope.launch {
            if (settingsStore.current().completionHaptic) vibrationPlayer.lightTick()
        }
    }

    fun home(app: WorkbenchApp) = viewModelFactory {
        initializer {
            HomeViewModel(
                plans = app.planRepository,
                memos = app.memoRepository,
                reminders = app.reminderRepository,
                permissionProvider = {
                    NotificationManagerCompat.getEnabledListenerPackages(app).contains(app.packageName)
                },
                onCompleted = { app.lightTickIfEnabled() }
            )
        }
    }

    fun memo(app: WorkbenchApp) = viewModelFactory {
        initializer { MemoViewModel(app.memoRepository) }
    }

    fun settings(app: WorkbenchApp) = viewModelFactory {
        initializer {
            SettingsViewModel(
                backupManager = app.backupManager,
                settingsStore = app.settingsStore,
                autoBackupDir = java.io.File(app.filesDir, "auto-backups")
            )
        }
    }

    fun reminder(app: WorkbenchApp) = viewModelFactory {
        initializer {
            ReminderViewModel(
                store = app.reminderRepository,
                permissionProvider = {
                    NotificationManagerCompat.getEnabledListenerPackages(app).contains(app.packageName)
                },
                onPreview = { timings -> app.vibrationPlayer.playLooping(timings, com.personal.workbench.reminder.VibrationPlayer.PREVIEW_MAX_MS) },
                onStopPreview = { app.vibrationPlayer.cancel() },
                onSetRingMode = { mode -> app.appScope.launch { app.settingsStore.setRingMode(mode) } },
                onPreviewRing = { mode -> app.appScope.launch { app.ringPlayer.play(mode) } },
                onStopRing = { app.appScope.launch { app.ringPlayer.stop() } },
                onSettingsChanged = { s -> app.updateConfig { it.copy(settings = s, ready = true) } },
                onWhitelistChanged = { list -> app.updateConfig { it.copy(whitelist = list, ready = true) } }
            )
        }
    }

    fun plan(app: WorkbenchApp) = viewModelFactory {
        initializer {
            PlanViewModel(
                store = app.planRepository,
                onCompleted = { app.lightTickIfEnabled() }
            )
        }
    }
}
