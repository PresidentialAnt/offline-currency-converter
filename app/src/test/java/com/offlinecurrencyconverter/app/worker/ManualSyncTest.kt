package com.offlinecurrencyconverter.app.worker

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.offlinecurrencyconverter.app.data.PreferencesManager
import com.offlinecurrencyconverter.app.domain.usecase.SyncExchangeRatesUseCase
import com.offlinecurrencyconverter.app.domain.usecase.SyncHistoricalRatesUseCase
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ManualSyncTest {
    @Test
    fun pendingWorkersSkipBothDownloads() = runTest {
        val context = mockk<Context>(relaxed = true)
        val params = mockk<WorkerParameters>(relaxed = true)
        val preferences = mockk<PreferencesManager>()
        every { preferences.syncInterval } returns flowOf(0L)

        val latest = mockk<SyncExchangeRatesUseCase>()
        val history = mockk<SyncHistoricalRatesUseCase>()
        assertEquals(ListenableWorker.Result.success(), SyncWorker(context, params, latest, preferences).doWork())
        assertEquals(ListenableWorker.Result.success(),
            SyncHistoricalRatesWorker(context, params, preferences, history).doWork())
        coVerify(exactly = 0) { latest(any()) }
        coVerify(exactly = 0) { history(any()) }
    }

    @Test
    fun cancellationIncludesInstallAndPeriodicWork() {
        val context = mockk<Context>()
        val manager = mockk<WorkManager>(relaxed = true)
        mockkObject(WorkManager.Companion)
        try {
            every { WorkManager.getInstance(context) } returns manager
            SyncScheduler(context).cancelSync()
            for (name in listOf(SyncScheduler.INITIAL_SYNC_WORK_NAME, SyncScheduler.INITIAL_HISTORICAL_SYNC_WORK_NAME,
                SyncWorker.WORK_NAME, SyncHistoricalRatesWorker.WORK_NAME)) {
                verify(exactly = 1) { manager.cancelUniqueWork(name) }
            }
        } finally {
            unmockkObject(WorkManager.Companion)
        }
    }
}
