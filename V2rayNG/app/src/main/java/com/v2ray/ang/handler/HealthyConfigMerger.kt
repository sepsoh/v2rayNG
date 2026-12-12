package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.util.JsonUtil
import java.security.MessageDigest

internal data class HealthyProfileRecord(
    val identityKey: String,
    val subscriptionId: String,
    val profile: ProfileItem,
    val rawConfig: String? = null,
    val testDelayMillis: Long,
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * Pure merge and deduplication logic for persisting healthy server configurations across
 * subscription updates that replace the active server list.
 */
internal object HealthyConfigMerger {
    const val DEFAULT_MAX_HEALTHY_RECORDS = 300

    fun computeIdentityKey(profile: ProfileItem, rawConfig: String? = null): String {
        val normalized = profile.duplicateIdentity()
        val canonical = buildString {
            append(JsonUtil.toJson(normalized))
            if (profile.configType.isComplexType() && !rawConfig.isNullOrBlank()) {
                append('|')
                append(rawConfig.trim())
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    fun mergeHealthyRecords(
        existingRecords: List<HealthyProfileRecord>,
        testedCandidates: List<HealthyProfileRecord>,
        maxEntries: Int = DEFAULT_MAX_HEALTHY_RECORDS,
    ): List<HealthyProfileRecord> {
        if (maxEntries <= 0) return emptyList()

        val merged = LinkedHashMap<String, HealthyProfileRecord>()
        existingRecords
            .asSequence()
            .filter { it.testDelayMillis > 0L && it.identityKey.isNotBlank() }
            .forEach { record ->
                merged[record.identityKey] = record
            }

        testedCandidates
            .asSequence()
            .filter { it.testDelayMillis > 0L && it.identityKey.isNotBlank() }
            .forEach { candidate ->
                merged[candidate.identityKey] = candidate
            }

        return merged.values
            .sortedWith(
                compareBy<HealthyProfileRecord> { it.testDelayMillis }
                    .thenByDescending { it.updatedAt }
            )
            .take(maxEntries)
    }

    fun findMissingHealthyRecords(
        savedRecords: List<HealthyProfileRecord>,
        currentProfiles: List<Pair<ProfileItem, String?>>,
    ): List<HealthyProfileRecord> {
        val currentKeys = currentProfiles.mapTo(HashSet()) { (profile, rawConfig) ->
            computeIdentityKey(profile, rawConfig)
        }
        return savedRecords
            .asSequence()
            .filter { it.testDelayMillis > 0L && it.identityKey !in currentKeys }
            .sortedWith(
                compareBy<HealthyProfileRecord> { it.testDelayMillis }
                    .thenByDescending { it.updatedAt }
            )
            .toList()
    }
}
