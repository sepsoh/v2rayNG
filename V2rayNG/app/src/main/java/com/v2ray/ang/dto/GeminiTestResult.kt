package com.v2ray.ang.dto

import java.io.Serializable

/** One persisted Gemini availability result delivered from the task process to the UI. */
data class GeminiTestResult(
    val guid: String,
    val available: Boolean,
) : Serializable
