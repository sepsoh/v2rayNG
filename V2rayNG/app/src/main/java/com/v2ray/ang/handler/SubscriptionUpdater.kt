package com.v2ray.ang.handler

import android.annotation.SuppressLint
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.multiprocess.RemoteWorkManager
import androidx.work.workDataOf
import com.v2ray.ang.AngApplication
import com.v2ray.ang.AppConfig
import com.v2ray.ang.core.CoreNativeManager
import com.v2ray.ang.dto.RealPingEvent
import com.v2ray.ang.dto.SubscriptionUpdateMessage
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.service.RealPingWorkerService
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object SubscriptionUpdater {

    // -------------------------------------------------------------------------
    // Public API — the only methods external callers should ever use
    // -------------------------------------------------------------------------

    /**
     * Sync all subscription tasks with current settings.
     *
     * Startup/boot callers should use the default mode so existing periodic work is kept.
     * Use forceReschedule=true only when the next run time needs to be recalculated from
     * the latest persisted subscription state (for example after a manual refresh).
     * Call from: MainActivity.onCreate(), BootReceiver.onReceive().
     */
    fun sync(
        context: Context = AngApplication.application,
        forceReschedule: Boolean = false
    ) {
        if (!SettingsManager.isBackgroundWorkerEnabled()) {
            cancelAll(context)
            LogUtil.i(AppConfig.TAG, "SubscriptionUpdater: background worker disabled, cancelled tasks")
            return
        }

        val existingWorkPolicy =
            if (forceReschedule) {
                ExistingPeriodicWorkPolicy.REPLACE
            } else {
                ExistingPeriodicWorkPolicy.KEEP
            }

        MmkvManager.decodeSubscriptions()
            .filter { it.subscription.autoUpdate && it.subscription.url.isNotEmpty() }
            .forEach { sub ->
                scheduleOne(
                    context = context,
                    subId = sub.guid,
                    existingWorkPolicy = existingWorkPolicy
                )
            }
        LogUtil.i(
            AppConfig.TAG,
            "SubscriptionUpdater: sync complete forceReschedule=$forceReschedule"
        )
    }

    /**
     * Enables or disables the optional background subscription worker.
     * Persists the toggle and updates the managed node subscription's autoUpdate flag.
     */
    fun setBackgroundWorkerEnabled(
        context: Context = AngApplication.application,
        enabled: Boolean,
    ) {
        MmkvManager.encodeSettings(AppConfig.PREF_BACKGROUND_WORKER_ENABLED, enabled)
        MmkvManager.decodeSubscription(AppConfig.DEFAULT_NODE_SUBSCRIPTION_ID)?.let { subItem ->
            subItem.autoUpdate = enabled
            if (subItem.updateInterval < AppConfig.SUBSCRIPTION_MIN_INTERVAL_MINUTES) {
                subItem.updateInterval = AppConfig.SUBSCRIPTION_MIN_INTERVAL_MINUTES
            }
            MmkvManager.encodeSubscription(AppConfig.DEFAULT_NODE_SUBSCRIPTION_ID, subItem)
        }
        if (enabled) {
            sync(context, forceReschedule = true)
        } else {
            cancelAll(context)
        }
    }

    /**
     * Cancel all scheduled subscription auto-update tasks.
     */
    fun cancelAll(context: Context = AngApplication.application) {
        RemoteWorkManager.getInstance(context)
            .cancelAllWorkByTag(AppConfig.SUBSCRIPTION_UPDATE_TASK_NAME)
    }

    /**
     * Sync a single subscription's task.
     * Call from: SubEditActivity after saving, after a manual update (to reset the timer).
     */
    fun syncOne(context: Context = AngApplication.application, subId: String) {
        scheduleOne(
            context = context,
            subId = subId,
            existingWorkPolicy = ExistingPeriodicWorkPolicy.REPLACE
        )
    }

    /**
     * Cancel the auto-update task for a single subscription.
     * Call from: when a subscription is deleted.
     */
    fun cancelOne(context: Context = AngApplication.application, subId: String) {
        RemoteWorkManager.getInstance(context)
            .cancelUniqueWork(taskName(subId))
    }

    /**
     * Update the last updated timestamp and reschedule the task.
     * This is used to reset the periodic timer and prevent rapid rescheduling loops.
     */
    fun updateLastUpdatedAndReschedule(context: Context = AngApplication.application, subId: String) {
        val subItem = MmkvManager.decodeSubscription(subId) ?: return
        subItem.lastUpdated = System.currentTimeMillis()
        MmkvManager.encodeSubscription(subId, subItem)
        syncOne(context, subId)
    }

    // -------------------------------------------------------------------------
    // Internal scheduling logic
    // -------------------------------------------------------------------------

    private fun taskName(subId: String) = "${AppConfig.SUBSCRIPTION_UPDATE_TASK_NAME}_$subId"

    private fun scheduleOne(
        context: Context,
        subId: String,
        existingWorkPolicy: ExistingPeriodicWorkPolicy
    ) {
        val subItem = MmkvManager.decodeSubscription(subId) ?: return
        val rw = RemoteWorkManager.getInstance(context)
        if (!SettingsManager.isBackgroundWorkerEnabled() || !subItem.autoUpdate) {
            cancelOne(context, subId)
            LogUtil.d(AppConfig.TAG, "SubscriptionUpdater: cancelled task for ${subItem.remarks}")
            return
        }

        if (subItem.url.isEmpty()) {
            LogUtil.i(AppConfig.TAG, "SubscriptionUpdater: url isEmpty for ${subItem.remarks}, skip")
            return
        }

        val intervalMinutes = maxOf(
            AppConfig.SUBSCRIPTION_MIN_INTERVAL_MINUTES,
            subItem.updateInterval
        )

        // Base initial delay on the last successful update time persisted in subscription.
        val lastUpdated = subItem.lastUpdated
        val intervalMillis = intervalMinutes * 60 * 1000L
        val now = System.currentTimeMillis()
        var initialDelayMillis = if (lastUpdated <= 0L) {
            0L
        } else {
            maxOf(0L, lastUpdated + intervalMillis - now)
        }

        // Add a small floor to initial delay to prevent rapid rescheduling loops.
        if (existingWorkPolicy == ExistingPeriodicWorkPolicy.REPLACE && initialDelayMillis < 5000L) {
            initialDelayMillis = 5000L
        }

        val request = PeriodicWorkRequestBuilder<UpdateTask>(intervalMinutes, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setInputData(workDataOf(KEY_SUB_ID to subId))
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .addTag(AppConfig.SUBSCRIPTION_UPDATE_TASK_NAME)
            .build()

        rw.enqueueUniquePeriodicWork(
            taskName(subId),
            existingWorkPolicy,
            request
        )

        LogUtil.i(
            AppConfig.TAG,
            "SubscriptionUpdater: scheduled [${subItem.remarks}] interval=${intervalMinutes}min " +
                    "initialDelay=${initialDelayMillis / 1000}s policy=$existingWorkPolicy"
        )
    }

    // -------------------------------------------------------------------------
    // Worker
    // -------------------------------------------------------------------------

    private const val KEY_SUB_ID = "subId"

    class UpdateTask(context: Context, params: WorkerParameters) :
        CoroutineWorker(context, params) {

        @SuppressLint("MissingPermission")
        override suspend fun doWork(): Result {
            if (!SettingsManager.isBackgroundWorkerEnabled()) {
                LogUtil.i(AppConfig.TAG, "SubscriptionUpdater: background worker disabled, skipping run")
                return Result.success()
            }

            val subId = inputData.getString(KEY_SUB_ID)
            LogUtil.i(AppConfig.TAG, "SubscriptionUpdater update starting via Service: $subId")

            if (subId.isNullOrEmpty()) {
                LogUtil.w(AppConfig.TAG, "SubscriptionUpdater: missing subId in worker input")
                return Result.success()
            }

            updateLastUpdatedAndReschedule(applicationContext, subId)

            val dispatchedToService = MessageHelper.sendMsg2SubscriptionService(
                applicationContext,
                SubscriptionUpdateMessage(AppConfig.MSG_SUB_UPDATE_START, true, listOf(subId))
            )
            if (!dispatchedToService) {
                LogUtil.i(
                    AppConfig.TAG,
                    "SubscriptionUpdater: foreground service unavailable, running sync in worker for $subId"
                )
                withContext(Dispatchers.IO) {
                    CoreNativeManager.initCoreEnv(applicationContext)
                    NodeSubscriptionSync.updateAndTestSubscription(
                        subId = subId,
                        forcedUpdate = true,
                        runPingTests = { _, guids ->
                            runWorkerPingTests(applicationContext, guids)
                        }
                    )
                    MessageHelper.sendMsg2UI(applicationContext, AppConfig.MSG_SUB_UPDATE_FINISH, "")
                }
            }

            return Result.success()
        }

        private suspend fun runWorkerPingTests(context: Context, guids: List<String>) {
            if (guids.isEmpty()) return
            val deferred = CompletableDeferred<Unit>()
            val worker = RealPingWorkerService(
                context = context,
                guids = guids,
                onEvent = { event ->
                    when (event) {
                        is RealPingEvent.Progress -> Unit
                        is RealPingEvent.Result -> {
                            MmkvManager.encodeServerTestDelayMillis(event.guid, event.delayMillis)
                        }
                        is RealPingEvent.GeminiResult -> Unit
                        is RealPingEvent.Finish -> {
                            deferred.complete(Unit)
                        }
                    }
                }
            )
            worker.start()
            try {
                deferred.await()
            } finally {
                worker.cancel()
            }
        }
    }
}
