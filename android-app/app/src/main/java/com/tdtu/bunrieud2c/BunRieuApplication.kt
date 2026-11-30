package com.tdtu.bunrieud2c

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.tdtu.bunrieud2c.data.local.AppDatabase
import com.tdtu.bunrieud2c.data.local.SessionManager
import com.tdtu.bunrieud2c.data.remote.RealtimeSocketManager
import com.tdtu.bunrieud2c.data.repository.FnbRepository
import com.tdtu.bunrieud2c.notification.AppNotificationHelper
import com.tdtu.bunrieud2c.worker.MenuSyncWorker
import java.util.concurrent.TimeUnit

/**
 * Application class khởi tạo các thành phần lõi 1 lần duy nhất:
 * - Notification Channels (Chuông Bếp & Rung Khách)
 * - Room Database Singleton (Lesson 9)
 * - Repository Pattern (Lesson 12)
 * - WorkManager Periodic Sync với NetworkType.CONNECTED (Lesson 12)
 */
class BunRieuApplication : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var sessionManager: SessionManager
        private set
    lateinit var repository: FnbRepository
        private set
    lateinit var socketManager: RealtimeSocketManager
        private set

    override fun onCreate() {
        super.onCreate()
        AppNotificationHelper.createChannels(this)
        database = AppDatabase.getInstance(this)
        sessionManager = SessionManager(this)
        repository = FnbRepository(database.fnbDao(), sessionManager)
        socketManager = RealtimeSocketManager(this)
        scheduleBackgroundMenuSync()
    }

    private fun scheduleBackgroundMenuSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncRequest = PeriodicWorkRequestBuilder<MenuSyncWorker>(
            1, TimeUnit.HOURS,
            15, TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            MenuSyncWorker.UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            syncRequest
        )
    }
}
