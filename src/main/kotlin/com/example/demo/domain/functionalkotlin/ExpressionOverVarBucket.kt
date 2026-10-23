package com.example.demo.domain.functionalkotlin

/**
 * Problem 1: Fixing the "Forgotten Branch" Bug in a var Bucket
 * fun calculateMedicationDosageMg(
 *     weightKg: Int,
 *     isRenalImpaired: Boolean,
 *     onPediatricTier: () -> Unit = {},
 * ): Int {
 *     var dosageMg = 0 // <-- Dangerous mutable bucket with dummy 0!
 *
 *     if (weightKg <= 0) {
 *         throw IllegalArgumentException("Weight must be positive: $weightKg")
 *     } else if (weightKg < 20) {
 *         onPediatricTier()
 *         dosageMg = 100
 *     } else if (weightKg < 40) {
 *         onPediatricTier()
 *         // 🚨 BUG: Developer forgot `dosageMg = 250` here! Silently returns 0!
 *     } else if (isRenalImpaired) {
 *         dosageMg = 300
 *     } else {
 *         dosageMg = 500
 *     }
 *
 *     return dosageMg
 * }
 */

fun calculateMedicationDosageMg(
    weightKg: Int,
    isRenalImpaired: Boolean,
    onPediatricTier: () -> Unit = {}
): Int {
    require(weightKg > 0,) { "Weight must be positive: $weightKg" }
    return when {
        weightKg < 20 -> {
            onPediatricTier()
            100
        }
        weightKg < 40 -> {
            onPediatricTier()
            250
        }
        isRenalImpaired -> 300
        else -> 500
    }
}

/**
 * enum class Severity { LOW, MEDIUM, HIGH, CRITICAL }
 *
 * sealed interface AlertChannel {
 *     data class PagerDuty(val escalationTeam: String) : AlertChannel
 *     data class Slack(val channelName: String) : AlertChannel
 *     data object AuditLogOnly : AlertChannel
 * }
 *
 * fun resolveAlertChannelImperative(
 *     severity: Severity,
 *     isNightShift: Boolean,
 * ): AlertChannel {
 *     var channel: AlertChannel? = null // <-- Nullable `var` bucket!
 *
 *     if (severity == Severity.CRITICAL) {
 *         channel = AlertChannel.PagerDuty("icu-oncall")
 *     } else if (severity == Severity.HIGH) {
 *         if (isNightShift) {
 *             channel = AlertChannel.PagerDuty("night-float-oncall")
 *         } else {
 *             channel = AlertChannel.Slack("#ward-alerts")
 *         }
 *     } else if (severity == Severity.MEDIUM) {
 *         channel = AlertChannel.Slack("#ward-notifications")
 *     } else {
 *         channel = AlertChannel.AuditLogOnly
 *     }
 *
 *     return channel!! // <-- Double-bang `!!` needed only because of the `var` bucket!
 * }
 */

enum class Severity { LOW, MEDIUM, HIGH, CRITICAL }

sealed interface AlertChannel {
    data class PagerDuty(val escalationTeam: String): AlertChannel
    data class Slack(val channelName: String): AlertChannel
    data object AuditLogOnly: AlertChannel
}

fun resolveAlertChannel(
    severity: Severity,
    isNightShift: Boolean,
): AlertChannel =
    when(severity) {
        Severity.CRITICAL -> AlertChannel.PagerDuty("icu-oncall")
        Severity.HIGH -> {
            if (isNightShift) AlertChannel.PagerDuty("night-float-oncall")
            else AlertChannel.Slack("#ward-alerts")
        }
        Severity.MEDIUM -> AlertChannel.Slack("#ward-notification")
        Severity.LOW -> AlertChannel.AuditLogOnly
    }


/**
 * sealed interface SyncFailure {
 *     data object TokenExpired : SyncFailure
 *     data class RateLimited(val retryAfterSeconds: Int) : SyncFailure
 *     data class ValidationFailed(val field: String) : SyncFailure
 *     data object DownstreamUnavailable : SyncFailure
 * }
 *
 * data class HttpErrorSpec(
 *     val statusCode: Int,
 *     val errorCode: String,
 *     val isRetryable: Boolean,
 * )
 *
 * fun toHttpErrorSpecImperative(failure: SyncFailure): HttpErrorSpec {
 *     // ❌ 3 separate mutable `var` buckets!
 *     var statusCode = 500
 *     var errorCode = "INTERNAL_ERROR"
 *     var isRetryable = false
 *
 *     when (failure) {
 *         is SyncFailure.TokenExpired -> {
 *             statusCode = 401
 *             errorCode = "TOKEN_EXPIRED"
 *             isRetryable = false
 *         }
 *         is SyncFailure.RateLimited -> {
 *             statusCode = 429
 *             errorCode = "RATE_LIMITED_${failure.retryAfterSeconds}S"
 *             isRetryable = true
 *         }
 *         is SyncFailure.ValidationFailed -> {
 *             statusCode = 400
 *             errorCode = "INVALID_${failure.field.uppercase()}"
 *             isRetryable = false
 *         }
 *         is SyncFailure.DownstreamUnavailable -> {
 *             statusCode = 503
 *             errorCode = "DOWNSTREAM_UNAVAILABLE"
 *             isRetryable = true
 *         }
 *     }
 *
 *     return HttpErrorSpec(statusCode, errorCode, isRetryable)
 * }
 */

sealed interface SyncFailure {
    data object TokenExpired : SyncFailure
    data class RateLimited(val retryAfterSeconds: Int) : SyncFailure
    data class ValidationFailed(val field: String) : SyncFailure
    data object DownstreamUnavailable : SyncFailure
}

data class HttpErrorSpec(
    val statusCode: Int,
    val errorCode: String,
    val isRetryable: Boolean,
)

fun SyncFailure.toHttpErrorSpec(): HttpErrorSpec =
    when(this) {
        SyncFailure.TokenExpired ->
            HttpErrorSpec(
                statusCode = 401,
                errorCode = "TOKEN_EXPIRED",
                isRetryable = false,
            )
        is SyncFailure.RateLimited ->
            HttpErrorSpec(
                statusCode = 429,
                errorCode = "RATE_LIMITED_${retryAfterSeconds}S",
                isRetryable = true,
            )
        is SyncFailure.ValidationFailed ->
            HttpErrorSpec(
                statusCode = 400,
                errorCode = "INVALID_${field.uppercase()}",
                isRetryable = false,
            )
        SyncFailure.DownstreamUnavailable ->
            HttpErrorSpec(
                statusCode = 503,
                errorCode = "DOWNSTREAM_UNAVAILABLE",
                isRetryable = true,
            )
    }


/**
 * fun parseSafeTimeoutMsImperative(
 *     rawEnvValue: String?,
 *     defaultTimeoutMs: Long = 2000L,
 * ): Long {
 *     var timeoutMs = defaultTimeoutMs
 *
 *     if (rawEnvValue != null && rawEnvValue.isNotBlank()) {
 *         try {
 *             timeoutMs = rawEnvValue.trim().toLong()
 *         } catch (e: NumberFormatException) {
 *             timeoutMs = defaultTimeoutMs
 *         }
 *
 *         if (timeoutMs < 100L) {
 *             timeoutMs = 100L
 *         } else if (timeoutMs > 10_000L) {
 *             timeoutMs = 10_000L
 *         }
 *     }
 *
 *     return timeoutMs
 * }
 */

fun parseSafeTimeoutMs(
    rawEnvValue: String?,
    defaultTimeoutMs: Long = 2000L,
): Long =
    rawEnvValue
        ?. trim()
        ?.toLongOrNull()
        ?.coerceIn(100L..10_000L)
        ?: defaultTimeoutMs

/**
 * data class AudioSegment(
 *     val id: String,
 *     val durationMs: Long,
 *     val confidence: Double,
 *     val isSilence: Boolean,
 * )
 *
 * data class TranscriptionQualityReport(
 *     val speechSegmentCount: Int,
 *     val totalSpeechDurationMs: Long,
 *     val lowestConfidence: Double?,
 * )
 *
 * fun buildQualityReportImperative(segments: List<AudioSegment>): TranscriptionQualityReport {
 *     var count = 0
 *     var totalDurationMs = 0L
 *     var minConfidence: Double? = null
 *
 *     for (seg in segments) {
 *         if (!seg.isSilence) {
 *             count += 1
 *             totalDurationMs += seg.durationMs
 *             if (minConfidence == null || seg.confidence < minConfidence) {
 *                 minConfidence = seg.confidence
 *             }
 *         }
 *     }
 *
 *     return TranscriptionQualityReport(
 *         speechSegmentCount = count,
 *         totalSpeechDurationMs = totalDurationMs,
 *         lowestConfidence = minConfidence,
 *     )
 * }
 */
data class AudioSegment (
    val id: String,
    val durationMs: Long,
    val confidence: Double,
    val isSilence: Boolean,
)

data class TranscriptionQualityReport(
    val speechSegmentCount: Int,
    val totalSpeechDurationMs: Long,
    val lowestConfidence: Double?,
)

fun List<AudioSegment>.toQualityReport(): TranscriptionQualityReport =
    filterNot { it.isSilence }
        .let { segments ->
            TranscriptionQualityReport(
                speechSegmentCount = segments.size,
                totalSpeechDurationMs = segments.sumOf { it.durationMs },
                lowestConfidence = segments.minOfOrNull { it.confidence }
            )
        }
