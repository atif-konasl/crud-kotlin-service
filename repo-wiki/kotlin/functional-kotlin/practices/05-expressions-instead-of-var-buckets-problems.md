# Module 05: Expressions Instead of Mutable `var` Buckets (Practice Problems)

> **Koty's Focus:** This practice module drills every pattern from [**01-expressions-vs-statements-and-var-buckets.md**](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/kotlin/functional-kotlin/01-expressions-vs-statements-and-var-buckets.md). For every problem below, your goal is to **delete every `var` bucket**, eliminate dummy default initializations (`var x = ""` or `var x: T? = null`), and let `if`, `when`, `try`, and collection expressions compute immutable values directly.

---

## Problem 1: Fixing the "Forgotten Branch" Bug in a `var` Bucket

### The Scenario
A developer wrote the function below using a mutable `var dosageMg = 0` bucket. When they added a special branch for patients weighing between `20` and `39` kg, they added an audit callback `onPediatricTier()`—and **forgot to assign `dosageMg = 250`**!

Because `dosageMg` was initialized to `0`, the compiler gave **zero warnings**, and patients in the `20..39` kg tier silently received `0 mg`!

### ❌ Buggy Imperative Starter Code (Refactor This!)
```kotlin
fun calculateMedicationDosageMg(
    weightKg: Int,
    isRenalImpaired: Boolean,
    onPediatricTier: () -> Unit = {},
): Int {
    var dosageMg = 0 // <-- Dangerous mutable bucket with dummy 0!

    if (weightKg <= 0) {
        throw IllegalArgumentException("Weight must be positive: $weightKg")
    } else if (weightKg < 20) {
        onPediatricTier()
        dosageMg = 100
    } else if (weightKg < 40) {
        onPediatricTier()
        // 🚨 BUG: Developer forgot `dosageMg = 250` here! Silently returns 0!
    } else if (isRenalImpaired) {
        dosageMg = 300
    } else {
        dosageMg = 500
    }

    return dosageMg
}
```

### 🎯 Your Task & Constraints
Refactor `calculateMedicationDosageMg` so that:
1. It uses `require(weightKg > 0)` for the precondition check.
2. It uses a `when` **expression** (where multi-line branches `{ onPediatricTier(); 250 }` evaluate directly to their last line).
3. It uses **zero `var`**—making it a **compile error** if any branch ever forgets to return an `Int`!

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ExpressionProblem1ForgottenBranchTest {
    @Test
    fun `returns 100mg and triggers pediatric callback when weight is under 20kg`() {
        var pediatricCalled = false
        val dosage = calculateMedicationDosageMg(weightKg = 15, isRenalImpaired = false) {
            pediatricCalled = true
        }
        assertEquals(100, dosage)
        assertTrue(pediatricCalled)
    }

    @Test
    fun `returns 250mg (fixing the forgotten branch bug) when weight is between 20 and 39kg`() {
        var pediatricCalled = false
        val dosage = calculateMedicationDosageMg(weightKg = 32, isRenalImpaired = false) {
            pediatricCalled = true
        }
        assertEquals(250, dosage)
        assertTrue(pediatricCalled)
    }

    @Test
    fun `returns 300mg for adult with renal impairment and 500mg for standard adult`() {
        assertEquals(300, calculateMedicationDosageMg(weightKg = 70, isRenalImpaired = true))
        assertEquals(500, calculateMedicationDosageMg(weightKg = 70, isRenalImpaired = false))
    }

    @Test
    fun `throws IllegalArgumentException when weight is zero or negative`() {
        assertThrows<IllegalArgumentException> {
            calculateMedicationDosageMg(weightKg = 0, isRenalImpaired = false)
        }
    }
}
```

<details>
<summary>💡 <b>Koty's Hint</b> (Click to expand)</summary>

In Kotlin, inside a `when` expression branch, you can open curly braces `{ ... }`, call `onPediatricTier()` on line 1, and put `250` on line 2. The last expression in the block (`250`) is automatically returned as the value of that branch!
</details>

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
fun calculateMedicationDosageMg(
    weightKg: Int,
    isRenalImpaired: Boolean,
    onPediatricTier: () -> Unit = {},
): Int {
    require(weightKg > 0) { "Weight must be positive: $weightKg" }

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
```

**Why This Wins:** Try deleting `250` from the `weightKg < 40` branch above—the Kotlin compiler immediately stops you with `Type mismatch: required Int, found Unit`!
</details>

---

## Problem 2: Eliminating the Nullable `var result: T? = null` + `!!` Trap

### The Scenario
Because the developer below didn't have a dummy `AlertChannel` object to put in a `var` bucket, they initialized `var channel: AlertChannel? = null` and then used `channel!!` at the end of the method.

### ❌ Imperative Starter Code (Refactor This!)
```kotlin
enum class Severity { LOW, MEDIUM, HIGH, CRITICAL }

sealed interface AlertChannel {
    data class PagerDuty(val escalationTeam: String) : AlertChannel
    data class Slack(val channelName: String) : AlertChannel
    data object AuditLogOnly : AlertChannel
}

fun resolveAlertChannelImperative(
    severity: Severity,
    isNightShift: Boolean,
): AlertChannel {
    var channel: AlertChannel? = null // <-- Nullable `var` bucket!

    if (severity == Severity.CRITICAL) {
        channel = AlertChannel.PagerDuty("icu-oncall")
    } else if (severity == Severity.HIGH) {
        if (isNightShift) {
            channel = AlertChannel.PagerDuty("night-float-oncall")
        } else {
            channel = AlertChannel.Slack("#ward-alerts")
        }
    } else if (severity == Severity.MEDIUM) {
        channel = AlertChannel.Slack("#ward-notifications")
    } else {
        channel = AlertChannel.AuditLogOnly
    }

    return channel!! // <-- Double-bang `!!` needed only because of the `var` bucket!
}
```

### 🎯 Your Task & Constraints
Refactor `resolveAlertChannel` into a **single-expression function** (`fun resolveAlertChannel(...): AlertChannel = when (severity) { ... }`) that:
- Matches exhaustively on `Severity` (`CRITICAL`, `HIGH`, `MEDIUM`, `LOW`) with **no `else` branch**!
- Uses **zero `var`**, **zero `?`**, and **zero `!!`**.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ExpressionProblem2NullableBucketTest {
    @Test
    fun `routes CRITICAL alerts to ICU PagerDuty regardless of shift`() {
        assertEquals(
            AlertChannel.PagerDuty("icu-oncall"),
            resolveAlertChannel(Severity.CRITICAL, isNightShift = false),
        )
        assertEquals(
            AlertChannel.PagerDuty("icu-oncall"),
            resolveAlertChannel(Severity.CRITICAL, isNightShift = true),
        )
    }

    @Test
    fun `routes HIGH alerts to night PagerDuty at night and Slack during day`() {
        assertEquals(
            AlertChannel.PagerDuty("night-float-oncall"),
            resolveAlertChannel(Severity.HIGH, isNightShift = true),
        )
        assertEquals(
            AlertChannel.Slack("#ward-alerts"),
            resolveAlertChannel(Severity.HIGH, isNightShift = false),
        )
    }

    @Test
    fun `routes MEDIUM to Slack and LOW to AuditLogOnly`() {
        assertEquals(
            AlertChannel.Slack("#ward-notifications"),
            resolveAlertChannel(Severity.MEDIUM, isNightShift = false),
        )
        assertEquals(
            AlertChannel.AuditLogOnly,
            resolveAlertChannel(Severity.LOW, isNightShift = true),
        )
    }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
fun resolveAlertChannel(
    severity: Severity,
    isNightShift: Boolean,
): AlertChannel =
    when (severity) {
        Severity.CRITICAL -> AlertChannel.PagerDuty("icu-oncall")
        Severity.HIGH ->
            if (isNightShift) {
                AlertChannel.PagerDuty("night-float-oncall")
            } else {
                AlertChannel.Slack("#ward-alerts")
            }
        Severity.MEDIUM -> AlertChannel.Slack("#ward-notifications")
        Severity.LOW -> AlertChannel.AuditLogOnly
    }
```
</details>

---

## Problem 3: Replacing Multiple Parallel `var` Buckets with a Single Expression

### The Scenario
One of the worst forms of the `var` bucket anti-pattern is when a function declares **3 separate `var` buckets** at the top of the method and tries to remember to assign all 3 inside every branch!

Look at what happens below when mapping a domain failure to an HTTP response specification:

### ❌ Multi-Bucket Imperative Starter Code (Refactor This!)
```kotlin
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

fun toHttpErrorSpecImperative(failure: SyncFailure): HttpErrorSpec {
    // ❌ 3 separate mutable `var` buckets!
    var statusCode = 500
    var errorCode = "INTERNAL_ERROR"
    var isRetryable = false

    when (failure) {
        is SyncFailure.TokenExpired -> {
            statusCode = 401
            errorCode = "TOKEN_EXPIRED"
            isRetryable = false
        }
        is SyncFailure.RateLimited -> {
            statusCode = 429
            errorCode = "RATE_LIMITED_${failure.retryAfterSeconds}S"
            isRetryable = true
        }
        is SyncFailure.ValidationFailed -> {
            statusCode = 400
            errorCode = "INVALID_${failure.field.uppercase()}"
            isRetryable = false
        }
        is SyncFailure.DownstreamUnavailable -> {
            statusCode = 503
            errorCode = "DOWNSTREAM_UNAVAILABLE"
            isRetryable = true
        }
    }

    return HttpErrorSpec(statusCode, errorCode, isRetryable)
}
```

### 🎯 Your Task & Constraints
Refactor `fun SyncFailure.toHttpErrorSpec(): HttpErrorSpec` into a **single-expression extension function** where each `when` branch directly constructs and returns the `HttpErrorSpec(...)` (zero `var`s!).

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ExpressionProblem3MultiBucketTest {
    @Test
    fun `maps each SyncFailure subtype to its exact immutable HttpErrorSpec`() {
        assertEquals(
            HttpErrorSpec(401, "TOKEN_EXPIRED", isRetryable = false),
            SyncFailure.TokenExpired.toHttpErrorSpec(),
        )
        assertEquals(
            HttpErrorSpec(429, "RATE_LIMITED_30S", isRetryable = true),
            SyncFailure.RateLimited(30).toHttpErrorSpec(),
        )
        assertEquals(
            HttpErrorSpec(400, "INVALID_PATIENT_ID", isRetryable = false),
            SyncFailure.ValidationFailed("patient_id").toHttpErrorSpec(),
        )
        assertEquals(
            HttpErrorSpec(503, "DOWNSTREAM_UNAVAILABLE", isRetryable = true),
            SyncFailure.DownstreamUnavailable.toHttpErrorSpec(),
        )
    }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
fun SyncFailure.toHttpErrorSpec(): HttpErrorSpec =
    when (this) {
        SyncFailure.TokenExpired ->
            HttpErrorSpec(statusCode = 401, errorCode = "TOKEN_EXPIRED", isRetryable = false)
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
            HttpErrorSpec(statusCode = 503, errorCode = "DOWNSTREAM_UNAVAILABLE", isRetryable = true)
    }
```

**Why Lead Engineers Love This:** With `HttpErrorSpec(...)` constructed directly in each branch, it is **impossible** to update `statusCode` while forgetting to set `isRetryable`!
</details>

---

## Problem 4: `try / catch` & `if / else` Expressions for Safe Config Parsing

### The Scenario
An imperative method parses a raw timeout string from an environment variable (e.g., `"1500"` ms), clamps it into the allowed safety range `100L..10_000L`, and falls back to `defaultTimeoutMs = 2000L` if the string is `null`, blank, or non-numeric.

Look at how many mutable `var`s the imperative code uses:

### ❌ Imperative Starter Code (Refactor This!)
```kotlin
fun parseSafeTimeoutMsImperative(
    rawEnvValue: String?,
    defaultTimeoutMs: Long = 2000L,
): Long {
    var timeoutMs = defaultTimeoutMs

    if (rawEnvValue != null && rawEnvValue.isNotBlank()) {
        try {
            timeoutMs = rawEnvValue.trim().toLong()
        } catch (e: NumberFormatException) {
            timeoutMs = defaultTimeoutMs
        }

        if (timeoutMs < 100L) {
            timeoutMs = 100L
        } else if (timeoutMs > 10_000L) {
            timeoutMs = 10_000L
        }
    }

    return timeoutMs
}
```

### 🎯 Your Task & Constraints
Rewrite `parseSafeTimeoutMs` as a **1-to-4 line single-expression function** with:
- **Zero `var`**, **zero `try / catch`**, and **zero `if / else` statements**!
- Use Kotlin's standard library `.trim()`, `.toLongOrNull()`, `.coerceIn(100L..10_000L)`, and Elvis `?: defaultTimeoutMs`.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ExpressionProblem4SafeConfigParseTest {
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
```

<details>
<summary>💡 <b>Koty's Hint</b> (Click to expand)</summary>

In Kotlin's stdlib, `Long.coerceIn(100L, 10_000L)` (or `coerceIn(100L..10_000L)`) replaces the entire `if (x < min) min else if (x > max) max else x` block!
</details>

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
fun parseSafeTimeoutMs(
    rawEnvValue: String?,
    defaultTimeoutMs: Long = 2000L,
): Long =
    rawEnvValue
        ?.trim()
        ?.toLongOrNull()
        ?.coerceIn(100L..10_000L)
        ?: defaultTimeoutMs
```

Look at that: **22 lines of mutable `var`, `try/catch`, and `if/else` became a 5-line pure expression!**
</details>

---

## Problem 5: Eliminating Loop Accumulator `var` Buckets (`sumOf`, `count`, `minOfOrNull`)

### The Scenario
An imperative method iterates over a list of voice transcription segments and mutates **3 separate `var` buckets** inside a `for` loop to compute a quality report.

### ❌ Imperative Starter Code (Refactor This!)
```kotlin
data class AudioSegment(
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

fun buildQualityReportImperative(segments: List<AudioSegment>): TranscriptionQualityReport {
    var count = 0
    var totalDurationMs = 0L
    var minConfidence: Double? = null

    for (seg in segments) {
        if (!seg.isSilence) {
            count += 1
            totalDurationMs += seg.durationMs
            if (minConfidence == null || seg.confidence < minConfidence) {
                minConfidence = seg.confidence
            }
        }
    }

    return TranscriptionQualityReport(
        speechSegmentCount = count,
        totalSpeechDurationMs = totalDurationMs,
        lowestConfidence = minConfidence,
    )
}
```

### 🎯 Your Task & Constraints
Write `fun List<AudioSegment>.toQualityReport(): TranscriptionQualityReport` using:
- `val speechSegments = filterNot { it.isSilence }`
- Pure expression properties (`speechSegments.size`, `speechSegments.sumOf { it.durationMs }`, `speechSegments.minOfOrNull { it.confidence }`).
- **Zero `var`** and **zero `for` loops**.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ExpressionProblem5LoopBucketsTest {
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
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
fun List<AudioSegment>.toQualityReport(): TranscriptionQualityReport =
    filterNot { it.isSilence }
        .let { speechSegments ->
            TranscriptionQualityReport(
                speechSegmentCount = speechSegments.size,
                totalSpeechDurationMs = speechSegments.sumOf { it.durationMs },
                lowestConfidence = speechSegments.minOfOrNull { it.confidence },
            )
        }
```
</details>
