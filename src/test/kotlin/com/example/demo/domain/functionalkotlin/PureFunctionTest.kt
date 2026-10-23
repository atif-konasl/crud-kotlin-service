package com.example.demo.domain.functionalkotlin

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertNull
import java.time.Duration
import java.time.Instant

class PureFunctionTest {
    @Nested
    inner class TimeTest{
        private val fixedTime = Instant.parse("2026-10-22T12:00:00Z")

        @Test
        fun `return false when expiry is strictly after now`() {
            val expiry = fixedTime.plusSeconds(1)
            assertFalse(expiry.isExpiredAt(fixedTime))
        }

        @Test
        fun `return true when expiry is strictly before now`() {
            val expiry = fixedTime.minusSeconds(1)
            assertTrue(expiry.isExpiredAt(fixedTime))
        }

        @Test
        fun `return true when expiry is null`() {
            val nullExpiry: Instant? = null
            assertTrue(nullExpiry.isExpiredAt(fixedTime))
        }

        @Test
        fun `return false when expired by 10 sec but within time-skew leeway 30 sec`() {
            val expiry = fixedTime.minusSeconds(10)
            assertFalse(expiry.isExpiredAt(fixedTime, Duration.ofSeconds(30)))
        }
    }

    @Nested
    inner class SpringPipelineTest {
        @Test
        fun `extracts valid bearer token and normalizes whitespace`() {
            val header = "   Bearer    eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig   "
            assertEquals(BearerToken("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig"), header.toBearerTokenOrNull())
        }

        @Test
        fun `returns null when value is null, wrong, malformed, empty string`() {
            assertNull((null as String?).toBearerTokenOrNull())
            assertNull("  ".toBearerTokenOrNull())
            assertNull("Bearer    ".toBearerTokenOrNull())
            assertNull("Bearer".toBearerTokenOrNull())
            assertNull("Basic dXNlcjpwYXNz".toBearerTokenOrNull())
        }
    }

    @Nested
    inner class Problem4Test {
        @Test
        fun `returns normalised vital and executes side-effects`() {
            val alerts = mutableListOf<NormalisedVital>()
            val vitalReading = VitalReading(patientId =" pat-id-1", heartRateBpm = 200, recordedEpochSec = 1729504800L)

            val result = processVital(vitalReading) { alerts.add(it) }

            assertEquals(
                NormalisedVital(
                    patientId ="pat-id-1",
                    heartRateBpm = 200,
                    recordedAt = Instant.ofEpochSecond( 1729504800L),
                    isTachycardia = true
                ), result
            )
            assertEquals(1, alerts.size)
        }

        @Test
        fun `returns normalised vital without executing side-effects`() {
            var alerted = false
            val vitalReading = VitalReading(patientId =" pat-id-1", heartRateBpm = 100, recordedEpochSec = 1729504800L)

            val result = processVital(vitalReading) { alerted = true }

            assertEquals(
                NormalisedVital(
                    patientId ="pat-id-1",
                    heartRateBpm = 100,
                    recordedAt = Instant.ofEpochSecond( 1729504800L),
                    isTachycardia = false
                ), result
            )
            assertEquals(false, alerted)
        }

        @Test
        fun `returns null when reading is null or out of heart rate bounds`() {
            assertNull(processVital(null) {})
            assertNull(processVital(VitalReading("pat-id-1", 0, 1729500000L)) {})
        }
    }
}