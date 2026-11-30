package com.tdtu.bunrieud2c.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.tdtu.bunrieud2c.BunRieuApplication

/**
 * Lesson 12: PeriodicWorkRequest (CoroutineWorker) với Constraint NetworkType.CONNECTED.
 * Định kỳ làm mới Thực đơn vào Room Database giúp mở app lên tải dữ liệu tức thì.
 */
class MenuSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val UNIQUE_WORK_NAME = "bunrieu_periodic_menu_sync"
        const val KEY_SYNCED_COUNT = "SYNCED_MENU_COUNT"
        private const val TAG = "MenuSyncWorker"
    }

    override suspend fun doWork(): Result {
        return try {
            val repo = (applicationContext as BunRieuApplication).repository
            val store = repo.getDefaultStore()
            val categories = repo.fetchAndCacheMenu(store.id)
            val count = categories.sumOf { it.items.size }
            Log.i(TAG, "Background synced $count menu items into Room")
            Result.success(workDataOf(KEY_SYNCED_COUNT to count))
        } catch (e: Exception) {
            Log.w(TAG, "MenuSyncWorker retryable error: ${e.message}")
            Result.retry()
        }
    }
}
