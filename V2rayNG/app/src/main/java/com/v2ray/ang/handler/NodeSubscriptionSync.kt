package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.util.LogUtil

/**
 * Coordinates subscription fetch, TCP Real Delay measurement, healthy-profile persistence,
 * and ping-based sorting. Used by both [com.v2ray.ang.service.SubscriptionUpdateService] and
 * [SubscriptionUpdater.UpdateTask]'s background fallback.
 */
internal object NodeSubscriptionSync {

    suspend fun updateAndTestSubscription(
        subId: String,
        forcedUpdate: Boolean,
        onStatus: (titleResId: Int, content: String) -> Unit = { _, _ -> },
        runPingTests: suspend (SubscriptionCache, List<String>) -> Unit,
    ) {
        val subItem = MmkvManager.decodeSubscription(subId) ?: return
        if (!subItem.enabled || subItem.url.isEmpty()) {
            return
        }

        val isManagedNodeSub = subId == AppConfig.DEFAULT_NODE_SUBSCRIPTION_ID
        val sub = SubscriptionCache(subId, subItem)

        LogUtil.i(AppConfig.TAG, "NodeSubscriptionSync: Updating ${subItem.remarks} ($subId)")
        onStatus(R.string.title_pref_auto_update_subscription, subItem.remarks)

        if (isManagedNodeSub) {
            MmkvManager.snapshotHealthyServersFromSubscription(subId)
        }

        val shouldFetch = forcedUpdate ||
            isManagedNodeSub ||
            MmkvManager.decodeSettingsBool(AppConfig.PREF_UPDATE_SUBSCRIPTION, false)
        val updateResult = if (shouldFetch) {
            AngConfigManager.updateConfigViaSub(sub)
        } else {
            null
        }

        val shouldTest = isManagedNodeSub ||
            MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_TEST_AFTER_UPDATE_SUBSCRIPTION, false)
        if (shouldTest) {
            val guids = MmkvManager.decodeServerList(subId)
            if (guids.isNotEmpty()) {
                LogUtil.i(AppConfig.TAG, "NodeSubscriptionSync: Testing ${guids.size} configs in ${subItem.remarks}")
                onStatus(R.string.title_real_ping_all_server, subItem.remarks)
                runPingTests(sub, guids)
            }

            if (isManagedNodeSub) {
                val savedCount = MmkvManager.saveHealthyServersFromSubscriptionOrRestore(subId)
                LogUtil.i(AppConfig.TAG, "NodeSubscriptionSync: Preserved $savedCount healthy configs for $subId")
            } else {
                if (MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_REMOVE_INVALID_AFTER_TEST, false)) {
                    onStatus(R.string.title_del_invalid_config, subItem.remarks)
                    AngConfigManager.removeInvalidServer(subId)
                }
                if (MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_SORT_AFTER_TEST, false)) {
                    onStatus(R.string.title_sort_by_test_results, subItem.remarks)
                    AngConfigManager.sortByTestResultsForSub(subId)
                }
            }
        } else if (isManagedNodeSub) {
            restoreAndSortNodePool(subId)
        }

        if (isManagedNodeSub && updateResult != null && updateResult.successCount == 0 &&
            MmkvManager.decodeServerList(subId).isEmpty()
        ) {
            // Allow immediate retry on next app open if the very first node fetch failed.
            MmkvManager.decodeSubscription(subId)?.let { latest ->
                latest.lastUpdated = -1L
                MmkvManager.encodeSubscription(subId, latest)
            }
        }

        LogUtil.i(AppConfig.TAG, "NodeSubscriptionSync: Finished ${subItem.remarks} ($subId)")
    }

    fun restoreAndSortNodePool(subId: String) {
        MmkvManager.restoreHealthyServersToSubscription(subId)
        AngConfigManager.sortByTestResultsForSub(subId)
        ensureSelectedServerForSub(subId)
    }

    private fun ensureSelectedServerForSub(subId: String) {
        val currentSelected = MmkvManager.getSelectServer()
        if (!currentSelected.isNullOrBlank() && MmkvManager.decodeServerConfig(currentSelected) != null) {
            return
        }
        val firstGuid = MmkvManager.decodeServerList(subId).firstOrNull() ?: return
        MmkvManager.setSelectServer(firstGuid)
    }
}
