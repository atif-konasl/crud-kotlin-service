package com.example.demo.domain.functionalkotlin

import com.example.demo.domain.model.Resource
import com.example.demo.domain.model.ResourceStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class SealedRailwayTest {
    @Nested
    inner class ExhaustiveResourceActivation {
        private val initialTime = Instant.parse("2026-10-21T08:00:00Z")
        private val activationTime = Instant.parse("2026-10-21T09:30:00Z")

        @Test
        fun `transitions DRAFT resource to ACTIVE and updates timestamp`() {
            val draft = Resource(
                name = "Patient Chart",
                description = "Ward 3B",
                status = ResourceStatus.DRAFT,
                createdAt = initialTime,
                updatedAt = initialTime,
            )

            val outcome = draft.activateFunctionally(now = activationTime)

            val expected = draft.copy(status = ResourceStatus.ACTIVE, updatedAt = activationTime)
            assertEquals(ActivationOutcome.Activated(expected), outcome)
        }

        @Test
        fun `returns AlreadyActive without changing updatedAt when status is already ACTIVE`() {
            val active = Resource(
                name = "Patient Chart",
                description = "Ward 3B",
                status = ResourceStatus.ACTIVE,
                createdAt = initialTime,
                updatedAt = initialTime,
            )

            val outcome = active.activateFunctionally(now = activationTime)

            assertEquals(ActivationOutcome.AlreadyActivated(active), outcome)
        }

        @Test
        fun `returns CannotActivateArchived when status is ARCHIVED`() {
            val archived = Resource(
                name = "Legacy Chart",
                description = "Discharged",
                status = ResourceStatus.ARCHIVED,
                createdAt = initialTime,
                updatedAt = initialTime,
            )

            val outcome = archived.activateFunctionally(now = activationTime)

            assertEquals(ActivationOutcome.CannotActivateArchived(archived.id), outcome)
        }
    }

    @Nested
    inner class RailwayResultPipeline {
        private val fixedNow = Instant.parse("2026-10-21T10:02:00Z")
        private val maxAge = Duration.ofMinutes(5)

        @Test
        fun `accepts valid ISO-8601 timestamp within maxAge window`() {
            val status = verifyWebhookTimestamp(
                rawTimestamp = "2026-10-21T10:00:00Z",
                now = fixedNow,
                maxAge = maxAge,
            )
            assertEquals("ACCEPTED: age=120s", status)
        }

        @Test
        fun `accepts valid epoch seconds string within maxAge window`() {
            val epochSec = fixedNow.minusSeconds(45).epochSecond.toString()
            val status = verifyWebhookTimestamp(
                rawTimestamp = "  $epochSec  ",
                now = fixedNow,
                maxAge = maxAge,
            )
            assertEquals("ACCEPTED: age=45s", status)
        }

        @Test
        fun `rejects expired webhook older than maxAge`() {
            val status = verifyWebhookTimestamp(
                rawTimestamp = "2026-10-21T09:50:00Z",
                now = fixedNow,
                maxAge = maxAge,
            )
            assertEquals("REJECTED: Webhook expired (720s old)", status)
        }

        @Test
        fun `rejects timestamp in the future`() {
            val status = verifyWebhookTimestamp(
                rawTimestamp = "2026-10-21T10:02:10Z",
                now = fixedNow,
                maxAge = maxAge,
            )
            assertEquals("REJECTED: Timestamp is in the future", status)
        }

        @Test
        fun `rejects malformed timestamp string`() {
            val status = verifyWebhookTimestamp(
                rawTimestamp = "not-a-timestamp",
                now = fixedNow,
                maxAge = maxAge,
            )
            assertEquals("REJECTED: Malformed timestamp 'not-a-timestamp'", status)
        }
    }

    @Nested
    inner class ErrorAccumulationValidation {
        private val fixedNow = Instant.parse("2026-10-21T14:00:00Z")

        @Test
        fun `returns Valid when all 5 rules pass`() {
            val draft = MedicationOrderDraft(
                patientId = "pat-100",
                medicationName = "Ibuprofen",
                dosageMg = 400.0,
                confidenceScore = 0.94,
                recordedAt = fixedNow.minusSeconds(10),
            )

            assertEquals(ValidationOutcome.Valid(draft), draft.validate(now = fixedNow))
        }

        @Test
        fun `accumulates all validation errors in a single pass when multiple fields are invalid`() {
            val futureTime = fixedNow.plusSeconds(30)
            val invalidDraft = MedicationOrderDraft(
                patientId = "   ",
                medicationName = "",
                dosageMg = -10.0,
                confidenceScore = 0.55,
                recordedAt = futureTime,
            )

            val result = invalidDraft.validate(now = fixedNow, minConfidence = 0.80)

            assertEquals(
                ValidationOutcome.Invalid(
                    listOf(
                        MedicationValidationError.BlankPatientId,
                        MedicationValidationError.BlankMedicationName,
                        MedicationValidationError.InvalidDosage(-10.0),
                        MedicationValidationError.LowTranscriptionConfidence(0.55, 0.80),
                        MedicationValidationError.RecordedInFuture(futureTime, fixedNow),
                    ),
                ),
                result,
            )
        }
    }
}