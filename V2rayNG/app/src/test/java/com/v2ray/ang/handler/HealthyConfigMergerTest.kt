package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class HealthyConfigMergerTest {

    @Test
    fun `computeIdentityKey ignores remarks and subscription metadata`() {
        val first = profile(remarks = "Node A", server = "1.2.3.4", port = "443", subId = "sub1")
        val second = profile(remarks = "Node A renamed", server = "1.2.3.4", port = "443", subId = "sub2")
        val differentPort = profile(remarks = "Node A", server = "1.2.3.4", port = "8443", subId = "sub1")

        assertEquals(
            HealthyConfigMerger.computeIdentityKey(first),
            HealthyConfigMerger.computeIdentityKey(second),
        )
        assertNotEquals(
            HealthyConfigMerger.computeIdentityKey(first),
            HealthyConfigMerger.computeIdentityKey(differentPort),
        )
    }

    @Test
    fun `mergeHealthyRecords preserves prior healthy configs updates overlapping ones and sorts by ping`() {
        val oldFast = record(server = "10.0.0.1", delay = 80L, updatedAt = 100L)
        val oldReplaced = record(server = "10.0.0.2", delay = 200L, updatedAt = 100L)
        val newOverlap = record(server = "10.0.0.2", delay = 45L, updatedAt = 200L)
        val newHealthy = record(server = "10.0.0.3", delay = 120L, updatedAt = 200L)
        val newInvalid = record(server = "10.0.0.4", delay = -1L, updatedAt = 200L)
        val newUntested = record(server = "10.0.0.5", delay = 0L, updatedAt = 200L)

        val merged = HealthyConfigMerger.mergeHealthyRecords(
            existingRecords = listOf(oldFast, oldReplaced),
            testedCandidates = listOf(newOverlap, newHealthy, newInvalid, newUntested),
        )

        assertEquals(
            listOf("10.0.0.2", "10.0.0.1", "10.0.0.3"),
            merged.map { it.profile.server },
        )
        assertEquals(listOf(45L, 80L, 120L), merged.map { it.testDelayMillis })
    }

    @Test
    fun `mergeHealthyRecords enforces maxEntries keeping lowest ping entries`() {
        val records = listOf(300L, 50L, 150L, 90L).mapIndexed { index, delay ->
            record(server = "10.0.1.$index", delay = delay, updatedAt = 100L)
        }

        val merged = HealthyConfigMerger.mergeHealthyRecords(
            existingRecords = emptyList(),
            testedCandidates = records,
            maxEntries = 2,
        )

        assertEquals(listOf(50L, 90L), merged.map { it.testDelayMillis })
    }

    @Test
    fun `findMissingHealthyRecords returns only prior healthy configs absent from active list`() {
        val savedA = record(server = "10.0.2.1", delay = 110L)
        val savedB = record(server = "10.0.2.2", delay = 60L)
        val savedC = record(server = "10.0.2.3", delay = 220L)

        val currentInSub = listOf(
            profile(remarks = "Current A", server = "10.0.2.1", port = "443") to null
        )

        val missing = HealthyConfigMerger.findMissingHealthyRecords(
            savedRecords = listOf(savedA, savedB, savedC),
            currentProfiles = currentInSub,
        )

        assertEquals(listOf("10.0.2.2", "10.0.2.3"), missing.map { it.profile.server })
    }

    private fun profile(
        remarks: String = "test",
        server: String,
        port: String = "443",
        subId: String = AppConfig.DEFAULT_NODE_SUBSCRIPTION_ID,
    ): ProfileItem = ProfileItem(
        configType = EConfigType.VLESS,
        subscriptionId = subId,
        addedTime = 1L,
        remarks = remarks,
        server = server,
        serverPort = port,
        password = "uuid-$server",
    )

    private fun record(
        server: String,
        delay: Long,
        updatedAt: Long = 100L,
    ): HealthyProfileRecord {
        val item = profile(remarks = "node-$server", server = server)
        return HealthyProfileRecord(
            identityKey = HealthyConfigMerger.computeIdentityKey(item),
            subscriptionId = AppConfig.DEFAULT_NODE_SUBSCRIPTION_ID,
            profile = item,
            testDelayMillis = delay,
            updatedAt = updatedAt,
        )
    }
}
