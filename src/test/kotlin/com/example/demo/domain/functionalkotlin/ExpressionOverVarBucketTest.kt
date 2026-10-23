package com.example.demo.domain.functionalkotlin

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ExpressionOverVarBucketTest {

    @Nested
    inner class Problem1CalculateMedicationDosageMg {
        @Test
        fun `returns proper dosage and executes lambda`() {
            var isPediatricTire = false
            val expectedResult = 100

            val result = calculateMedicationDosageMg(10, false) { isPediatricTire = true}

            assertEquals(expectedResult, result)
            assertTrue(isPediatricTire)
        }

        @Test
        fun `return proper dosage for renal impaired patient`() {
            var isPediatricTire = false
            val expectedResult = 300

            val result = calculateMedicationDosageMg(50, true) { isPediatricTire = true}

            assertEquals(expectedResult, result)
            assertFalse(isPediatricTire)
        }

        @Test
        fun `throws IllegalStateException`() {
            val exception = assertThrows<IllegalArgumentException> {
                calculateMedicationDosageMg(0, false)
            }
            assertEquals("Weight must be positive: 0", exception.message)
        }
    }

    @Nested
    inner class Problem2ResolveAlertChannel {
        @Test
        fun `returns proper alert channel based severity and night shift`() {
            assertEquals(
                AlertChannel.Slack("#ward-alerts"),
                resolveAlertChannel(Severity.HIGH, false)
            )

            assertEquals(
                AlertChannel.PagerDuty("night-float-oncall"),
                resolveAlertChannel(Severity.HIGH, true)
            )
        }
    }


    @Nested
    inner class Problem4SafeConfigParse {
        @Test
        fun `parses valid number within bounds`() {
            assertEquals(1500L, parseSafeTimeoutMs("  1500  "))
        }

        @Test
        fun `clamps values below 100ms or above 10000ms using coerceIn`() {
            assertEquals(100L, parseSafeTimeoutMs("25"))
            assertEquals(100L, parseSafeTimeoutMs("-500"))
            assertEquals(10_000L, parseSafeTimeoutMs("60000"))
        }

        @Test
        fun `returns defaultTimeoutMs when input is null, blank, or non-numeric`() {
            assertEquals(2000L, parseSafeTimeoutMs(null))
            assertEquals(2000L, parseSafeTimeoutMs("   "))
            assertEquals(2000L, parseSafeTimeoutMs("1500ms"))
        }
    }

    @Nested
    inner class ExpressionProblem5LoopBucketsTest {
        @Test
        fun `computes speech count, total duration, and min confidence ignoring silence segments`() {
            val segments = listOf(
                AudioSegment("s1", durationMs = 1200L, confidence = 0.95, isSilence = false),
                AudioSegment("s2", durationMs = 500L, confidence = 0.10, isSilence = true),
                AudioSegment("s3", durationMs = 800L, confidence = 0.82, isSilence = false),
                AudioSegment("s4", durationMs = 1500L, confidence = 0.91, isSilence = false),
            )

            assertEquals(
                TranscriptionQualityReport(
                    speechSegmentCount = 3,
                    totalSpeechDurationMs = 3500L,
                    lowestConfidence = 0.82,
                ),
                segments.toQualityReport(),
            )
        }

        @Test
        fun `returns zeroes and null lowestConfidence when all segments are silence or list is empty`() {
            val silenceOnly = listOf(
                AudioSegment("s1", durationMs = 500L, confidence = 0.20, isSilence = true),
            )

            assertEquals(
                TranscriptionQualityReport(
                    speechSegmentCount = 0,
                    totalSpeechDurationMs = 0L,
                    lowestConfidence = null,
                ),
                silenceOnly.toQualityReport(),
            )
        }
    }

}