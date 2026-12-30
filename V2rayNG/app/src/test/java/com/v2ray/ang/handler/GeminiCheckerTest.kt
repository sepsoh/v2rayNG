package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.ServerAffiliationInfo
import com.v2ray.ang.util.JsonUtil
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GeminiCheckerTest {

    @Test
    fun acceptsOnlyHttp200WithoutSorryRedirect() {
        assertTrue(GeminiChecker.isGeminiResponseOk(200, "https://gemini.google.com/"))
        assertTrue(GeminiChecker.isGeminiResponseOk(200, "https://gemini.google.com/app"))
        assertTrue(GeminiChecker.isGeminiResponseOk(200, null))
    }

    @Test
    fun rejectsNon200StatusCodes() {
        listOf(204, 301, 302, 400, 401, 403, 404, 429, 500, 502, 503).forEach { code ->
            assertFalse(
                GeminiChecker.isGeminiResponseOk(code, "https://gemini.google.com/app"),
                "Expected status $code to be rejected"
            )
        }
    }

    @Test
    fun rejectsHttp200OnGoogleSorryChallengePage() {
        assertFalse(GeminiChecker.isGeminiResponseOk(200, "https://www.google.com/sorry/index"))
        assertFalse(GeminiChecker.isGeminiResponseOk(200, "https://sorry.google.com/"))
        assertFalse(GeminiChecker.isGeminiResponseOk(200, "https://www.google.com/sorry"))
        assertFalse(GeminiChecker.isGeminiResponseOk(200, "not-a-valid-url"))
    }

    @Test
    fun injectsSingleLocalHttpInboundAndReplacesExistingInbounds() {
        val input = """{"inbounds":[{"tag":"old","port":10808,"protocol":"socks"}],"outbounds":[]}"""
        val output = GeminiChecker.injectLocalHttpInbound(input, "127.0.0.1", 43210)
        assertNotNull(output)
        val parsed = JsonUtil.parseString(output)
        assertNotNull(parsed)
        val inbounds = parsed!!.getAsJsonArray("inbounds")
        assertEquals(1, inbounds.size())
        val inbound = inbounds[0].asJsonObject
        assertEquals("http", inbound.get("protocol").asString)
        assertEquals("127.0.0.1", inbound.get("listen").asString)
        assertEquals(43210, inbound.get("port").asInt)
    }

    @Test
    fun injectRejectsInvalidPortOrInvalidJson() {
        assertNull(GeminiChecker.injectLocalHttpInbound("""{"outbounds":[]}""", port = 0))
        assertNull(GeminiChecker.injectLocalHttpInbound("""{"outbounds":[]}""", port = 70000))
        assertNull(GeminiChecker.injectLocalHttpInbound("not-json", port = 12345))
    }

    @Test
    fun serverAffiliationInfoDeserializesLegacyJsonWithoutGeminiField() {
        val legacy = JsonUtil.fromJsonSafe("""{"testDelayMillis":142}""", ServerAffiliationInfo::class.java)
        assertNotNull(legacy)
        assertEquals(142L, legacy!!.testDelayMillis)
        assertNull(legacy.geminiAvailable)
    }
}
