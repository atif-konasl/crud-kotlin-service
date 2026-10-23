package com.example.demo.domain.functionalkotlin

import java.time.Instant
import java.time.Duration

@JvmInline
value class BearerToken(val value: String)
private const val BEARER_PREFIX = "Bearer "

fun Instant?.isExpiredAt(
    now: Instant = Instant.now(),
    leeway: Duration = Duration.ZERO
): Boolean =
    this
        ?.let { expiry -> !now.isBefore(expiry.plus(leeway)) }
        ?: true

fun String?.toBearerTokenOrNull(): BearerToken? =
    this
        ?.trim()
        ?.takeIf { it.startsWith(BEARER_PREFIX, true) }
        ?.drop(BEARER_PREFIX.length)
        ?.trim()
        ?.takeIf { it.isNotEmpty() && it.none(Char::isWhitespace) }
        ?.let(::BearerToken)


data class VitalReading(val patientId: String, val heartRateBpm: Int, val recordedEpochSec: Long)
data class NormalisedVital(val patientId: String, val heartRateBpm: Int, val recordedAt: Instant, val isTachycardia: Boolean)


fun processVital(
    raw: VitalReading?,
    onHighHeartRateAlert: (NormalisedVital) -> Unit
): NormalisedVital? =
    raw
        ?.takeIf { raw.patientId.isNotBlank() && raw.heartRateBpm in 1..300 }
        ?.let { vital ->
            NormalisedVital(
                patientId = vital.patientId.trim(),
                heartRateBpm = vital.heartRateBpm,
                recordedAt = Instant.ofEpochSecond(vital.recordedEpochSec),
                isTachycardia = vital.heartRateBpm > 100
            )
        }
        ?.also { normalized ->
            if(normalized.isTachycardia) onHighHeartRateAlert(normalized)
        }