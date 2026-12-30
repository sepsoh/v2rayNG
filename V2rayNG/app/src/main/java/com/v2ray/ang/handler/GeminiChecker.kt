package com.v2ray.ang.handler

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.v2ray.ang.AppConfig
import com.v2ray.ang.util.JsonUtil
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Pure verdict/config helpers and HTTP probe logic for checking whether a server configuration
 * can reach `gemini.google.com` with HTTP 200 and no error or anti-bot redirect.
 */
internal object GeminiChecker {
    private const val GEMINI_INBOUND_TAG = "gemini-test-in"
    private const val DEFAULT_TIMEOUT_MS = 8_000L
    private const val PORT_READY_TIMEOUT_MS = 1_500L
    private const val PORT_POLL_INTERVAL_MS = 50L
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val baseClient by lazy { OkHttpClient() }

    /**
     * Returns true only for HTTP 200 responses that did not land on Google's `/sorry` block page.
     * Any other status (400, 403, 429, 204, 3xx, 5xx, etc.) returns false.
     */
    fun isGeminiResponseOk(statusCode: Int, finalUrl: String? = null): Boolean {
        if (statusCode != 200) return false
        if (!finalUrl.isNullOrBlank()) {
            val parsed = finalUrl.toHttpUrlOrNull() ?: return false
            val host = parsed.host.lowercase()
            val path = parsed.encodedPath.lowercase()
            if (host == "sorry.google.com" || host.endsWith(".sorry.google.com")) {
                return false
            }
            if (path == "/sorry" || path.startsWith("/sorry/")) {
                return false
            }
        }
        return true
    }

    /**
     * Replaces the `inbounds` section of a V2Ray/Xray JSON configuration with a single local
     * HTTP proxy inbound bound to [listen]:[port] so a temporary core instance can proxy a probe.
     */
    fun injectLocalHttpInbound(
        configJson: String,
        listen: String = AppConfig.LOOPBACK,
        port: Int,
    ): String? {
        if (port !in 1..65535 || configJson.isBlank()) return null
        val root = try {
            val element = JsonParser.parseString(configJson)
            if (element.isJsonObject) element.asJsonObject else null
        } catch (_: Exception) {
            null
        } ?: return null
        val inbound = JsonObject().apply {
            addProperty("tag", GEMINI_INBOUND_TAG)
            addProperty("listen", listen)
            addProperty("port", port)
            addProperty("protocol", "http")
            add("settings", JsonObject())
        }
        root.add("inbounds", JsonArray().apply { add(inbound) })
        return JsonUtil.toJson(root)
    }

    suspend fun waitForLocalPort(
        port: Int,
        listen: String = AppConfig.LOOPBACK,
        timeoutMs: Long = PORT_READY_TIMEOUT_MS,
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val ready = try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(listen, port), 150)
                    true
                }
            } catch (_: IOException) {
                false
            }
            if (ready) return true
            delay(PORT_POLL_INTERVAL_MS)
        }
        return false
    }

    suspend fun probeGeminiViaProxy(
        guid: String,
        httpPort: Int,
        url: String = AppConfig.GEMINI_TEST_URL,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    ): Boolean {
        val client = baseClient.newBuilder()
            .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(AppConfig.LOOPBACK, httpPort)))
            .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        val request = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Connection", "close")
            .build()

        val call = client.newCall(request)
        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation {
                call.cancel()
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!call.isCanceled()) {
                        LogUtil.w(AppConfig.TAG, "GeminiChecker: probe failed for $guid: ${e.message}")
                    }
                    if (continuation.isActive) {
                        continuation.resume(false)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    val ok = response.use { resp ->
                        val finalUrl = resp.request.url.toString()
                        val allowed = isGeminiResponseOk(resp.code, finalUrl)
                        LogUtil.i(
                            AppConfig.TAG,
                            "GeminiChecker: $guid status=${resp.code} allowed=$allowed"
                        )
                        allowed
                    }
                    if (continuation.isActive) {
                        continuation.resume(ok)
                    }
                }
            })
        }
    }
}
