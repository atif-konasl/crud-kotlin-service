package com.example.demo.domain.functionalkotlin

import com.example.demo.domain.model.Resource
import com.example.demo.domain.model.ResourceId
import com.example.demo.domain.model.ResourceStatus
import java.time.Duration
import java.time.Instant

/**
 * fun activate(): Resource {
 *         if (status == ResourceStatus.ACTIVE) {
 *             throw InvalidResourceStateException("Cannot activate an archived resource.")
 *         }
 *         return this.copy(status = ResourceStatus.ACTIVE, updatedAt = Instant.now())
 *     }
 */

sealed interface ActivationOutcome {
    data class Activated(val resource: Resource): ActivationOutcome
    data class AlreadyActivated(val resource: Resource): ActivationOutcome
    data class CannotActivateArchived(val resourceId: ResourceId): ActivationOutcome
}

fun Resource.activateFunctionally(now: Instant = Instant.now()): ActivationOutcome =
    when(status) {
        ResourceStatus.DRAFT ->
            ActivationOutcome.Activated(resource = copy(status = ResourceStatus.ACTIVE, updatedAt = now))
        ResourceStatus.ACTIVE ->
            ActivationOutcome.AlreadyActivated(resource = this)
        ResourceStatus.ARCHIVED ->
            ActivationOutcome.CannotActivateArchived(resourceId = id)
    }


/**
 * fun verifyWebhookTimestampImperative(
 *     rawTimestamp: String,
 *     now: Instant,
 *     maxAge: Duration,
 * ): String {
 *     val parsed: Instant
 *     try {
 *         val epochSec = rawTimestamp.trim().toLongOrNull()
 *         if (epochSec != null) {
 *             parsed = Instant.ofEpochSecond(epochSec)
 *         } else {
 *             parsed = Instant.parse(rawTimestamp.trim())
 *         }
 *     } catch (e: Exception) {
 *         return "REJECTED: Malformed timestamp '$rawTimestamp'"
 *     }
 *
 *     val age = Duration.between(parsed, now)
 *     if (age.isNegative) {
 *         return "REJECTED: Timestamp is in the future"
 *     }
 *     if (age > maxAge) {
 *         return "REJECTED: Webhook expired (${age.seconds}s old)"
 *     }
 *     return "ACCEPTED: age=${age.seconds}s"
 * }
 */

fun verifyWebhookTimestamp(
    rawTimestamp: String,
    now: Instant = Instant.now(),
    maxAge: Duration = Duration.ofMinutes(5),
): String =
    runCatching {
        val parsed = parseInstantOrNull(rawTimestamp)
            ?: error("Malformed timestamp '$rawTimestamp'")
        val age = Duration.between(parsed, now)

        require(!age.isNegative) { "Timestamp is in the future" }
        require(age <= maxAge) { "Webhook expired (${age.seconds}s old)" }

        age
    }.fold (
        onSuccess = { age -> "ACCEPTED: age=${age.seconds}s" },
        onFailure = { err -> "REJECTED: ${err.message}" }
    )

fun parseInstantOrNull(raw: String): Instant? =
    runCatching {
        val trimmed = raw.trim()
        trimmed.toLongOrNull()
            ?.let(Instant::ofEpochSecond)
            ?: Instant.parse(trimmed)
    }.getOrNull()


data class MedicationOrderDraft(
    val patientId: String,
    val medicationName: String,
    val dosageMg: Double,
    val confidenceScore: Double,
    val recordedAt: Instant,
)

sealed interface MedicationValidationError {
    data object BlankPatientId : MedicationValidationError
    data object BlankMedicationName : MedicationValidationError
    data class InvalidDosage(val dosageMg: Double) : MedicationValidationError
    data class LowTranscriptionConfidence(val score: Double, val minimumRequired: Double) : MedicationValidationError
    data class RecordedInFuture(val recordedAt: Instant, val now: Instant) : MedicationValidationError
}

sealed interface ValidationOutcome<out T> {
    data class Valid<T>(val value: T) : ValidationOutcome<T>
    data class Invalid(val errors: List<MedicationValidationError>) : ValidationOutcome<Nothing>
}

fun MedicationOrderDraft.validate(
    now: Instant = Instant.now(),
    minConfidence: Double = 0.80,
    clockSkew: Duration = Duration.ofSeconds(5),
): ValidationOutcome<MedicationOrderDraft> =
    listOfNotNull(
        MedicationValidationError.BlankPatientId.takeIf { patientId.isBlank() },
        MedicationValidationError.BlankMedicationName.takeIf { medicationName.isBlank() },
        MedicationValidationError.InvalidDosage(dosageMg).takeIf { dosageMg <= 0.0 || dosageMg > 5000.0 },
        MedicationValidationError.LowTranscriptionConfidence(confidenceScore, minConfidence)
            .takeIf { confidenceScore !in minConfidence..1.0 },
        MedicationValidationError.RecordedInFuture(recordedAt, now)
            .takeIf { recordedAt.isAfter(now.plus(clockSkew)) },
    ).let { errors ->
        if (errors.isEmpty()) {
            ValidationOutcome.Valid(this)
        } else {
            ValidationOutcome.Invalid(errors)
        }
    }