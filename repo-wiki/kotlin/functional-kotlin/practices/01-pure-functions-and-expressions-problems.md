# Module 01: Pure Functions, Deterministic Time & Expressions

> **Koty's Focus:** A function is **pure** only if the same inputs always produce the exact same output with zero hidden side effects. Calling `Instant.now()` inside a method or mutating a `var` across `if/else` branches breaks purity and makes boundary unit testing impossible.

---

## Problem 1: Pure Timestamp & Leeway Boundary Check

### The Scenario
A teammate wrote an imperative helper to check if a session token has expired. Look closely at what's wrong:
1. It calls `Instant.now()` inside the function body (impure! You cannot test the exact millisecond `now == expiresAt`).
2. It uses a mutable `var isExpired = true` and nested `if` statements.
3. It gets confused about whether `now == expiresAt` is expired (per RFC 7519 Section 4.1.4, a token is valid only while `now < effectiveExpiry`; at `now == effectiveExpiry` it is **already expired**).

### ❌ Imperative Starter Code (Refactor This!)
```kotlin
import java.time.Duration
import java.time.Instant

// Refactor this into a pure, single-expression extension function on Instant?
fun isSessionExpiredImperative(expiresAt: Instant?, leewaySeconds: Long): Boolean {
    var expired = true
    if (expiresAt != null) {
        val now = Instant.now()
        val adjustedExpiry = expiresAt.plusSeconds(leewaySeconds)
        if (now.isBefore(adjustedExpiry)) {
            expired = false
        }
    }
    return expired
}
```

### 🎯 Your Task & Constraints
Write an extension function `fun Instant?.isExpiredAt(now: Instant = Instant.now(), leeway: Duration = Duration.ZERO): Boolean` that:
- Uses a single-expression body (`=`).
- Uses zero `var` and zero `if` statements (use null-safe chaining with `?.let` and `?:`).
- Treats a `null` expiration timestamp as expired (`true` — fail-closed).
- Treats `now == expiresAt + leeway` as expired (`true`).

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class Problem1PureExpirationTest {
    private val fixedNow = Instant.parse("2026-10-21T12:00:00Z")

    @Test
    fun `returns false when expiry is strictly after now`() {
        val expiry = fixedNow.plusSeconds(1)
        assertFalse(expiry.isExpiredAt(now = fixedNow))
    }

    @Test
    fun `returns true at the exact boundary when now equals expiry`() {
        val expiry = fixedNow
        assertTrue(expiry.isExpiredAt(now = fixedNow))
    }

    @Test
    fun `returns false when expired by 10s but within 30s clock-skew leeway`() {
        val expiry = fixedNow.minusSeconds(10)
        assertFalse(expiry.isExpiredAt(now = fixedNow, leeway = Duration.ofSeconds(30)))
    }

    @Test
    fun `returns true at exact leeway boundary when now equals expiry plus leeway`() {
        val expiry = fixedNow.minusSeconds(30)
        assertTrue(expiry.isExpiredAt(now = fixedNow, leeway = Duration.ofSeconds(30)))
    }

    @Test
    fun `returns true (fail-closed) when expiry receiver is null`() {
        val nullExpiry: Instant? = null
        assertTrue(nullExpiry.isExpiredAt(now = fixedNow))
    }
}
```

<details>
<summary>💡 <b>Koty's Hint</b> (Click to expand)</summary>

Remember that `Instant.plus(Duration)` returns a new `Instant`, and `!now.isBefore(effectiveExpiry)` (or `now >= effectiveExpiry`) cleanly expresses *"now is at or after the effective expiry"*. Combine `?.let { ... }` with the Elvis operator `?: true`.
</details>

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import java.time.Duration
import java.time.Instant

fun Instant?.isExpiredAt(
    now: Instant = Instant.now(),
    leeway: Duration = Duration.ZERO,
): Boolean =
    this
        ?.let { expiry -> !now.isBefore(expiry.plus(leeway)) }
        ?: true
```

**Why Lead Engineers Love This:**
- **Pure & Deterministic:** `now` defaults to `Instant.now()` in production but accepts `fixedNow` in tests without mocking static clocks.
- **Expression-Oriented:** No mutable state, no nested `if` blocks, and fail-closed behavior (`?: true`) is immediately visible on the last line.
</details>

---

## Problem 2: Null-Safe String Pipeline & `@JvmInline value class`

### The Scenario
Your service receives an HTTP `Authorization` header (e.g., `"  bearer   eyJhbGciOi...  "`). An imperative developer wrote an early-return `if` ladder that returns a raw `String?`.

### ❌ Imperative Starter Code (Refactor This!)
```kotlin
fun extractBearerTokenImperative(header: String?): String? {
    if (header == null) return null
    val trimmed = header.trim()
    if (!trimmed.lowercase().startsWith("bearer ")) return null
    val tokenPart = trimmed.substring(7).trim()
    if (tokenPart.isEmpty() || tokenPart.contains(" ")) return null
    return tokenPart
}
```

### 🎯 Your Task & Constraints
1. Define `@JvmInline value class BearerToken(val value: String)`.
2. Write a pure extension function `fun String?.toBearerTokenOrNull(): BearerToken?` that:
   - Accepts case-insensitive `"Bearer "` prefix (e.g., `"bearer "`, `"BEARER "`).
   - Trims surrounding whitespace around both the header and the extracted token.
   - Rejects empty tokens or tokens containing internal whitespace (`' '`).
   - Uses a single fluent expression chain (`?.trim()`, `?.takeIf`, `?.substringAfter`, `?.let(::BearerToken)`) with **zero `if` statements**.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class Problem2BearerTokenPipelineTest {
    @Test
    fun `extracts valid bearer token and normalizes whitespace`() {
        val header = "   Bearer    eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig   "
        assertEquals(
            BearerToken("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig"),
            header.toBearerTokenOrNull(),
        )
    }

    @Test
    fun `handles case-insensitive bearer prefix`() {
        assertEquals(BearerToken("abc.def.ghi"), "bEaReR abc.def.ghi".toBearerTokenOrNull())
    }

    @Test
    fun `returns null when header is null, blank, or wrong scheme`() {
        assertNull((null as String?).toBearerTokenOrNull())
        assertNull("   ".toBearerTokenOrNull())
        assertNull("Basic dXNlcjpwYXNz".toBearerTokenOrNull())
        assertNull("Bearer".toBearerTokenOrNull())
        assertNull("Bearer    ".toBearerTokenOrNull())
    }

    @Test
    fun `returns null when token contains internal spaces`() {
        assertNull("Bearer token with spaces".toBearerTokenOrNull())
    }
}
```

<details>
<summary>💡 <b>Koty's Hint</b> (Click to expand)</summary>

In Kotlin's standard library:
- `takeIf { predicate }` returns the receiver if `predicate` is true, or `null` otherwise.
- `substring(7)` (or `drop(7)`) after verifying `startsWith("Bearer ", ignoreCase = true)` extracts everything after `"Bearer "`.
- `none { it.isWhitespace() }` checks that no whitespace characters exist inside the token.
</details>

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
@JvmInline
value class BearerToken(val value: String)

private const val BEARER_PREFIX = "Bearer "

fun String?.toBearerTokenOrNull(): BearerToken? =
    this
        ?.trim()
        ?.takeIf { it.startsWith(BEARER_PREFIX, ignoreCase = true) }
        ?.drop(BEARER_PREFIX.length)
        ?.trim()
        ?.takeIf { it.isNotEmpty() && it.none(Char::isWhitespace) }
        ?.let(::BearerToken)
```
</details>

---

## Problem 3: Refactoring `Resource.applyPatch` to Pure Functional Style

### The Scenario
Let's inspect the actual [`Resource.applyPatch`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/domain/model/Resource.kt#L34-L46) method in our repository:

```kotlin
// From src/main/kotlin/com/example/demo/domain/model/Resource.kt
fun applyPatch(
    newName: String?,
    newDescription: String?,
): Resource {
    val updated =
        this.copy(
            name = newName ?: this.name,
            description = newDescription ?: this.description,
            updatedAt = Instant.now(), // <-- Hidden side effect! Updates updatedAt even if nothing changed!
        )
    require(updated.name.isNotBlank()) { "Resource name cannot be blank." }
    return updated
}
```

Notice two subtle flaws:
1. It calls `Instant.now()` directly inside the domain entity, making exact timestamp assertions impossible in unit tests.
2. If both `newName` and `newDescription` are `null` (or identical to the current values), it **still bumps `updatedAt`** even though no fields changed!

### 🎯 Your Task & Constraints
Write a pure function `fun Resource.applyFunctionalPatch(newName: String?, newDescription: String?, now: Instant = Instant.now()): Resource` that:
- Trims `newName` and `newDescription` if they are provided (i.e., `newName?.trim()`).
- Keeps the original `this` instance (including the original `updatedAt` timestamp!) if the resolved `targetName == this.name` and `targetDescription == this.description`.
- Updates `updatedAt = now` **only** when at least one field actually changed.
- Still enforces `require(name.isNotBlank())` via `Resource`'s `init` block when creating a modified copy.

### 🧪 Functional Test Cases to Pass
```kotlin
import com.example.demo.domain.model.Resource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant

class Problem3ResourcePatchTest {
    private val createdTime = Instant.parse("2026-10-21T10:00:00Z")
    private val patchTime = Instant.parse("2026-10-21T12:30:00Z")

    private val baseResource = Resource(
        name = "Vitals Monitor",
        description = "Room 101 monitor",
        createdAt = createdTime,
        updatedAt = createdTime,
    )

    @Test
    fun `updates changed fields and advances updatedAt to injected now`() {
        val patched = baseResource.applyFunctionalPatch(
            newName = "  Updated Monitor  ",
            newDescription = null,
            now = patchTime,
        )

        assertEquals("Updated Monitor", patched.name)
        assertEquals("Room 101 monitor", patched.description)
        assertEquals(createdTime, patched.createdAt)
        assertEquals(patchTime, patched.updatedAt)
    }

    @Test
    fun `returns unchanged resource without bumping updatedAt when patch is no-op`() {
        val noOpNulls = baseResource.applyFunctionalPatch(
            newName = null,
            newDescription = null,
            now = patchTime,
        )
        assertSame(baseResource, noOpNulls)
        assertEquals(createdTime, noOpNulls.updatedAt)

        val noOpSameValues = baseResource.applyFunctionalPatch(
            newName = "  Vitals Monitor ",
            newDescription = "Room 101 monitor",
            now = patchTime,
        )
        assertSame(baseResource, noOpSameValues)
    }

    @Test
    fun `throws IllegalArgumentException when newName is blank`() {
        assertThrows<IllegalArgumentException> {
            baseResource.applyFunctionalPatch(newName = "   ", newDescription = "Valid", now = patchTime)
        }
    }
}
```

<details>
<summary>💡 <b>Koty's Hint</b> (Click to expand)</summary>

Resolve `val resolvedName = newName?.trim() ?: name` and `val resolvedDescription = newDescription?.trim() ?: description`. Note that if `newName` is `"   "`, `resolvedName` becomes `""`, which differs from `this.name`, so `copy(...)` will run and trigger `Resource`'s `init { require(name.isNotBlank()) }`!
</details>

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import com.example.demo.domain.model.Resource
import java.time.Instant

fun Resource.applyFunctionalPatch(
    newName: String?,
    newDescription: String?,
    now: Instant = Instant.now(),
): Resource {
    val targetName = newName?.trim() ?: name
    val targetDescription = newDescription?.trim() ?: description

    return if (targetName == name && targetDescription == description) {
        this
    } else {
        copy(
            name = targetName,
            description = targetDescription,
            updatedAt = now,
        )
    }
}
```
</details>

---

## Problem 4: Scope Functions Mastery (`let`, `also`, `run`, `takeIf`)

### The Scenario
During code review, you spot a method that abuses nested `.let` and mutable variables to normalize a clinical telemetry metric, log when it exceeds an alert threshold, and format a summary.

### ❌ Imperative / Nested-Scope Starter Code (Refactor This!)
```kotlin
data class VitalReading(val patientId: String, val heartRateBpm: Int, val recordedEpochSec: Long)
data class NormalizedVital(val patientId: String, val heartRateBpm: Int, val recordedAt: Instant, val isTachycardia: Boolean)

fun processVitalImperative(
    raw: VitalReading?,
    onHighHeartRateAlert: (NormalizedVital) -> Unit,
): NormalizedVital? {
    if (raw == null) return null
    if (raw.heartRateBpm <= 0 || raw.heartRateBpm > 300) return null
    if (raw.patientId.isBlank()) return null

    val normalized = NormalizedVital(
        patientId = raw.patientId.trim(),
        heartRateBpm = raw.heartRateBpm,
        recordedAt = Instant.ofEpochSecond(raw.recordedEpochSec),
        isTachycardia = raw.heartRateBpm > 100,
    )
    if (normalized.isTachycardia) {
        onHighHeartRateAlert(normalized)
    }
    return normalized
}
```

### 🎯 Your Task & Constraints
Refactor `processVital` into a clean functional pipeline:
- Use `?.takeIf { ... }` to filter out invalid readings (`patientId.isNotBlank()` and `heartRateBpm in 1..300`).
- Use `?.let { ... }` to map the valid `VitalReading` to `NormalizedVital`.
- Use `?.also { ... }` to trigger the side-effect callback `onHighHeartRateAlert` **only** when `it.isTachycardia` is `true`, without altering the return value.
- Single expression (`=`), zero `if/return` statements.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class Problem4ScopeFunctionPipelineTest {
    @Test
    fun `normalizes valid reading and triggers alert side-effect via also when heart rate exceeds 100`() {
        val alerts = mutableListOf<NormalizedVital>()
        val raw = VitalReading(patientId = "  pat-42 ", heartRateBpm = 115, recordedEpochSec = 1729504800L)

        val result = processVital(raw) { alerts.add(it) }

        assertEquals(
            NormalizedVital(
                patientId = "pat-42",
                heartRateBpm = 115,
                recordedAt = Instant.ofEpochSecond(1729504800L),
                isTachycardia = true,
            ),
            result,
        )
        assertEquals(1, alerts.size)
    }

    @Test
    fun `normalizes normal heart rate without triggering alert callback`() {
        var alerted = false
        val raw = VitalReading(patientId = "pat-42", heartRateBpm = 72, recordedEpochSec = 1729504800L)

        val result = processVital(raw) { alerted = true }

        assertEquals(72, result?.heartRateBpm)
        assertTrue(result?.isTachycardia == false)
        assertTrue(!alerted)
    }

    @Test
    fun `returns null when reading is null or out of physiological bounds`() {
        assertNull(processVital(null) {})
        assertNull(processVital(VitalReading("pat-1", 0, 1729504800L)) {})
        assertNull(processVital(VitalReading("pat-1", 301, 1729504800L)) {})
        assertNull(processVital(VitalReading("   ", 80, 1729504800L)) {})
    }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import java.time.Instant

fun processVital(
    raw: VitalReading?,
    onHighHeartRateAlert: (NormalizedVital) -> Unit,
): NormalizedVital? =
    raw
        ?.takeIf { it.patientId.isNotBlank() && it.heartRateBpm in 1..300 }
        ?.let { reading ->
            NormalizedVital(
                patientId = reading.patientId.trim(),
                heartRateBpm = reading.heartRateBpm,
                recordedAt = Instant.ofEpochSecond(reading.recordedEpochSec),
                isTachycardia = reading.heartRateBpm > 100,
            )
        }
        ?.also { normalized ->
            if (normalized.isTachycardia) onHighHeartRateAlert(normalized)
        }
```
</details>
