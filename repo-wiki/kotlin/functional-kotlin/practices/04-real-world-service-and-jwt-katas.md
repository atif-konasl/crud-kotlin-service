# Module 04: Real-World Service, JWT & Coroutine Katas

> **Koty's Focus:** These 4 katas simulate realistic 25-minute live pairing extensions. Turn **OFF** AI autocomplete, set a 25-minute timer per kata, and practice writing both the functional implementation and the boundary unit tests from memory.

---

## Problem 14 (Kata 1): Spring Security `Jwt` Expiration, Leeway & Proactive Refresh

### The Scenario
Your Spring Boot resource server receives an [`org.springframework.security.oauth2.jwt.Jwt`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/infrastructure/config/SecurityConfig.kt). You need to classify the token's lifecycle relative to an injected `now: Instant` into four mutually exclusive states:
1. `MissingExpiration`: The token's `expiresAt` (`exp` claim) is `null`.
2. `Expired(expiredAt, expiredBy)`: Current time `now` is **at or after** `expiresAt + clockSkewLeeway` (`!now.isBefore(effectiveExpiry)`). Note that `expiredBy` is `Duration.between(expiresAt, now)`.
3. `NeedsRefresh(expiresAt, remainingTtl)`: The token is not expired (even after leeway), and `Duration.between(now, expiresAt) <= refreshWindow`.
4. `Valid(expiresAt, remainingTtl)`: The token has strictly more than `refreshWindow` remaining before `expiresAt`.

### 🎯 Your Task & Constraints
- Define `sealed interface JwtLifecycleStatus` with the 4 subtypes above.
- Write `fun Jwt.evaluateLifecycle(now: Instant = Instant.now(), clockSkewLeeway: Duration = Duration.ZERO, refreshWindow: Duration = Duration.ofMinutes(5)): JwtLifecycleStatus`.
- Zero `var`, single-expression `when`, pure `now` parameter.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.security.oauth2.jwt.Jwt
import java.time.Duration
import java.time.Instant

class Problem14JwtLifecycleKataTest {
    private val fixedNow = Instant.parse("2026-10-21T12:00:00Z")

    private fun buildJwt(expiresAt: Instant?): Jwt =
        Jwt.withTokenValue("eyJ.mock.token")
            .header("alg", "RS256")
            .subject("nurse-42")
            .claim("tenant_id", "hospital-berlin")
            .let { builder -> if (expiresAt != null) builder.expiresAt(expiresAt) else builder }
            .build()

    @Test
    fun `returns Valid when remaining TTL exceeds refreshWindow`() {
        val exp = fixedNow.plus(Duration.ofMinutes(15))
        val status = buildJwt(exp).evaluateLifecycle(
            now = fixedNow,
            refreshWindow = Duration.ofMinutes(5),
        )

        assertEquals(
            JwtLifecycleStatus.Valid(expiresAt = exp, remainingTtl = Duration.ofMinutes(15)),
            status,
        )
    }

    @Test
    fun `returns NeedsRefresh when remaining TTL is at or below refreshWindow`() {
        val exp = fixedNow.plus(Duration.ofMinutes(5))
        val status = buildJwt(exp).evaluateLifecycle(
            now = fixedNow,
            refreshWindow = Duration.ofMinutes(5),
        )

        assertEquals(
            JwtLifecycleStatus.NeedsRefresh(expiresAt = exp, remainingTtl = Duration.ofMinutes(5)),
            status,
        )
    }

    @Test
    fun `returns Expired at exact boundary when now equals expiresAt and leeway is zero`() {
        val status = buildJwt(fixedNow).evaluateLifecycle(
            now = fixedNow,
            clockSkewLeeway = Duration.ZERO,
        )

        assertEquals(
            JwtLifecycleStatus.Expired(expiredAt = fixedNow, expiredBy = Duration.ZERO),
            status,
        )
    }

    @Test
    fun `returns NeedsRefresh when token is 10s past exp but within 30s clockSkewLeeway`() {
        val exp = fixedNow.minusSeconds(10)
        val status = buildJwt(exp).evaluateLifecycle(
            now = fixedNow,
            clockSkewLeeway = Duration.ofSeconds(30),
            refreshWindow = Duration.ofMinutes(5),
        )

        assertEquals(
            JwtLifecycleStatus.NeedsRefresh(expiresAt = exp, remainingTtl = Duration.ofSeconds(-10)),
            status,
        )
    }

    @Test
    fun `returns MissingExpiration when exp claim is absent`() {
        val jwtWithoutExp = Jwt.withTokenValue("eyJ.no.exp")
            .header("alg", "RS256")
            .claim("sub", "nurse-42")
            .build()

        assertEquals(JwtLifecycleStatus.MissingExpiration, jwtWithoutExp.evaluateLifecycle(now = fixedNow))
    }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import org.springframework.security.oauth2.jwt.Jwt
import java.time.Duration
import java.time.Instant

sealed interface JwtLifecycleStatus {
    data class Valid(val expiresAt: Instant, val remainingTtl: Duration) : JwtLifecycleStatus
    data class NeedsRefresh(val expiresAt: Instant, val remainingTtl: Duration) : JwtLifecycleStatus
    data class Expired(val expiredAt: Instant, val expiredBy: Duration) : JwtLifecycleStatus
    data object MissingExpiration : JwtLifecycleStatus
}

fun Jwt.evaluateLifecycle(
    now: Instant = Instant.now(),
    clockSkewLeeway: Duration = Duration.ZERO,
    refreshWindow: Duration = Duration.ofMinutes(5),
): JwtLifecycleStatus {
    val exp = expiresAt ?: return JwtLifecycleStatus.MissingExpiration
    val effectiveExpiry = exp.plus(clockSkewLeeway)
    val remaining = Duration.between(now, exp)

    return when {
        !now.isBefore(effectiveExpiry) ->
            JwtLifecycleStatus.Expired(
                expiredAt = exp,
                expiredBy = Duration.between(exp, now),
            )
        remaining <= refreshWindow ->
            JwtLifecycleStatus.NeedsRefresh(
                expiresAt = exp,
                remainingTtl = remaining,
            )
        else ->
            JwtLifecycleStatus.Valid(
                expiresAt = exp,
                remainingTtl = remaining,
            )
    }
}
```
</details>

---

## Problem 15 (Kata 2): 100% Pure Multi-Tenant RBAC Claim Extractor (Zero `for` Loops!)

### The Scenario
You need to extract a `CareWorkerPrincipal` from a Spring Security `Jwt` containing:
- `sub` (non-blank user ID)
- `tenant_id` (non-blank string wrapped in `@JvmInline value class TenantId`)
- `roles` (a non-empty list of role strings mapped to `enum class CareRole { NURSE, DOCTOR, CARE_ASSISTANT, ADMIN }`)

Wait—in many solutions, people still sneak in a `val parsedRoles = mutableSetOf<CareRole>()` and a `for (roleStr in rawRoles)` loop! Can you write the role extraction **100% functionally** using `.partition` or `.map` without a single mutable collection or `for` loop?

### 🎯 Your Task & Constraints
Given:
```kotlin
@JvmInline
value class TenantId(val value: String)

enum class CareRole { NURSE, DOCTOR, CARE_ASSISTANT, ADMIN }

data class CareWorkerPrincipal(
    val userId: String,
    val tenantId: TenantId,
    val roles: Set<CareRole>,
)

sealed interface PrincipalExtractionResult {
    data class Authorized(val principal: CareWorkerPrincipal) : PrincipalExtractionResult
    sealed interface Denied : PrincipalExtractionResult {
        data class MissingOrBlankClaim(val claimName: String) : Denied
        data class UnrecognizedRoles(val invalidRoles: List<String>) : Denied
        data class InsufficientRole(val required: CareRole, val actual: Set<CareRole>) : Denied
    }
}
```
Write `fun Jwt.extractAuthorizedPrincipal(requiredRole: CareRole? = null): PrincipalExtractionResult`:
- Validate `subject` (`"sub"`), `"tenant_id"`, and `"roles"` (must be a non-empty list of strings).
- Parse all role strings functionally (case-insensitive) and collect **all** unrecognized role strings using `.partition` or `.mapNotNull` (zero `mutableSetOf`, zero `for` loops!).
- If `requiredRole != null` and `requiredRole !in parsedRoles`, return `Denied.InsufficientRole(requiredRole, parsedRoles)`.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.security.oauth2.jwt.Jwt

class Problem15FunctionalRbacExtractorTest {
    private fun jwtWithClaims(
        sub: String? = "user-99",
        tenantId: Any? = "clinic-mitte",
        roles: Any? = listOf("nurse", "ADMIN"),
    ): Jwt =
        Jwt.withTokenValue("token")
            .header("alg", "RS256")
            .apply {
                if (sub != null) subject(sub)
                if (tenantId != null) claim("tenant_id", tenantId)
                if (roles != null) claim("roles", roles)
            }
            .build()

    @Test
    fun `extracts CareWorkerPrincipal and verifies requiredRole when valid`() {
        val result = jwtWithClaims().extractAuthorizedPrincipal(requiredRole = CareRole.NURSE)

        assertEquals(
            PrincipalExtractionResult.Authorized(
                CareWorkerPrincipal(
                    userId = "user-99",
                    tenantId = TenantId("clinic-mitte"),
                    roles = setOf(CareRole.NURSE, CareRole.ADMIN),
                ),
            ),
            result,
        )
    }

    @Test
    fun `collects all unrecognized role strings without mutating lists`() {
        val jwt = jwtWithClaims(roles = listOf("NURSE", "SUPER_HACKER", "GUEST"))

        val result = jwt.extractAuthorizedPrincipal()

        assertEquals(
            PrincipalExtractionResult.Denied.UnrecognizedRoles(listOf("SUPER_HACKER", "GUEST")),
            result,
        )
    }

    @Test
    fun `returns InsufficientRole when requiredRole is absent from parsed roles`() {
        val jwt = jwtWithClaims(roles = listOf("CARE_ASSISTANT"))

        val result = jwt.extractAuthorizedPrincipal(requiredRole = CareRole.DOCTOR)

        assertEquals(
            PrincipalExtractionResult.Denied.InsufficientRole(
                required = CareRole.DOCTOR,
                actual = setOf(CareRole.CARE_ASSISTANT),
            ),
            result,
        )
    }

    @Test
    fun `returns MissingOrBlankClaim when sub, tenant_id, or roles are missing or blank`() {
        assertEquals(
            PrincipalExtractionResult.Denied.MissingOrBlankClaim("sub"),
            jwtWithClaims(sub = "   ").extractAuthorizedPrincipal(),
        )
        assertEquals(
            PrincipalExtractionResult.Denied.MissingOrBlankClaim("tenant_id"),
            jwtWithClaims(tenantId = "").extractAuthorizedPrincipal(),
        )
        assertEquals(
            PrincipalExtractionResult.Denied.MissingOrBlankClaim("roles"),
            jwtWithClaims(roles = emptyList<String>()).extractAuthorizedPrincipal(),
        )
    }
}
```

<details>
<summary>💡 <b>Koty's Hint</b> (Click to expand)</summary>

You can look up enum entries safely without exceptions using `CareRole.entries.associateBy { it.name }`! Then `val (validRaw, invalidRaw) = rawRoles.partition { it.trim().uppercase() in roleByName }` splits valid and invalid role names in one pure expression!
</details>

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import org.springframework.security.oauth2.jwt.Jwt

private val ROLE_BY_NAME: Map<String, CareRole> = CareRole.entries.associateBy { it.name }

fun Jwt.extractAuthorizedPrincipal(requiredRole: CareRole? = null): PrincipalExtractionResult {
    val sub = subject?.trim()?.takeIf { it.isNotEmpty() }
        ?: return PrincipalExtractionResult.Denied.MissingOrBlankClaim("sub")

    val tenant = (claims["tenant_id"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
        ?: return PrincipalExtractionResult.Denied.MissingOrBlankClaim("tenant_id")

    val rawRoles = (claims["roles"] as? List<*>)
        ?.filterIsInstance<String>()
        ?.takeIf { it.isNotEmpty() }
        ?: return PrincipalExtractionResult.Denied.MissingOrBlankClaim("roles")

    val (recognizedRaw, unrecognizedRaw) = rawRoles.partition { it.trim().uppercase() in ROLE_BY_NAME }
    if (unrecognizedRaw.isNotEmpty()) {
        return PrincipalExtractionResult.Denied.UnrecognizedRoles(unrecognizedRaw)
    }

    val parsedRoles = recognizedRaw.mapNotNull { ROLE_BY_NAME[it.trim().uppercase()] }.toSet()

    return if (requiredRole != null && requiredRole !in parsedRoles) {
        PrincipalExtractionResult.Denied.InsufficientRole(required = requiredRole, actual = parsedRoles)
    } else {
        PrincipalExtractionResult.Authorized(
            CareWorkerPrincipal(
                userId = sub,
                tenantId = TenantId(tenant),
                roles = parsedRoles,
            ),
        )
    }
}
```
</details>

---

## Problem 16 (Kata 3): Immutable Sliding-Window Event Deduplicator

### The Scenario
Mobile clients retry uploading voice notes over spotty hospital Wi-Fi using an `idempotencyKey`. You need a **pure, immutable** sliding-window deduplicator (`DeduplicationWindow`) that:
1. Evicts any previously seen keys whose timestamp is at or before `now.minus(ttl)` (i.e. keep only keys where `seenAt.isAfter(now.minus(ttl))`).
2. Checks if `idempotencyKey` is still active in the window:
   - If present, returns `DeduplicationDecision.Duplicate(firstSeenAt, updatedWindow)`.
   - If absent, records `idempotencyKey to now` and returns `DeduplicationDecision.Accepted(updatedWindow)`.

### 🎯 Your Task & Constraints
- `DeduplicationWindow` must be an **immutable** `data class` holding `val ttl: Duration` and `val activeKeys: Map<String, Instant> = emptyMap()`.
- Zero `ConcurrentHashMap` or mutable maps—every call to `evaluate(key: String, now: Instant)` returns a new `DeduplicationDecision` containing the next immutable `DeduplicationWindow`.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class Problem16ImmutableDeduplicatorTest {
    private val t0 = Instant.parse("2026-10-21T10:00:00Z")
    private val ttl = Duration.ofMinutes(10)

    @Test
    fun `accepts new key and rejects duplicate within TTL window`() {
        val window0 = DeduplicationWindow(ttl = ttl)

        val d1 = window0.evaluate(key = "msg-1", now = t0)
        assertTrue(d1 is DeduplicationDecision.Accepted)

        val d2 = d1.window.evaluate(key = "msg-1", now = t0.plus(Duration.ofMinutes(4)))
        assertEquals(
            DeduplicationDecision.Duplicate(
                firstSeenAt = t0,
                window = d1.window,
            ),
            d2,
        )
    }

    @Test
    fun `evicts expired keys at or beyond TTL and accepts re-submission`() {
        val window0 = DeduplicationWindow(ttl = ttl)
        val d1 = window0.evaluate(key = "msg-1", now = t0)
        val d2 = d1.window.evaluate(key = "msg-2", now = t0.plus(Duration.ofMinutes(5)))

        // At t0 + 10m, msg-1 is exactly 10m old (expired!), while msg-2 is 5m old (still active)
        val tAtTtl = t0.plus(ttl)
        val d3 = d2.window.evaluate(key = "msg-1", now = tAtTtl)

        assertTrue(d3 is DeduplicationDecision.Accepted)
        assertEquals(
            mapOf(
                "msg-2" to t0.plus(Duration.ofMinutes(5)),
                "msg-1" to tAtTtl,
            ),
            d3.window.activeKeys,
        )
    }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import java.time.Duration
import java.time.Instant

sealed interface DeduplicationDecision {
    val window: DeduplicationWindow

    data class Accepted(override val window: DeduplicationWindow) : DeduplicationDecision
    data class Duplicate(
        val firstSeenAt: Instant,
        override val window: DeduplicationWindow,
    ) : DeduplicationDecision
}

data class DeduplicationWindow(
    val ttl: Duration = Duration.ofMinutes(10),
    val activeKeys: Map<String, Instant> = emptyMap(),
) {
    fun evaluate(
        key: String,
        now: Instant = Instant.now(),
    ): DeduplicationDecision {
        val cutoff = now.minus(ttl)
        val nonExpired = activeKeys.filterValues { seenAt -> seenAt.isAfter(cutoff) }

        return nonExpired[key]
            ?.let { originalTimestamp ->
                DeduplicationDecision.Duplicate(
                    firstSeenAt = originalTimestamp,
                    window = copy(activeKeys = nonExpired),
                )
            }
            ?: DeduplicationDecision.Accepted(
                window = copy(activeKeys = nonExpired + (key to now)),
            )
    }
}
```
</details>

---

## Problem 17 (Kata 4): Functional Coroutines — Concurrent Bulkhead Fetch with Timeout & Partitioned Report

### The Scenario
Inspired by [`ResourceApplicationService.batchSync`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/application/service/ResourceApplicationService.kt#L95-L162), you want a reusable, purely functional coroutine combinator `executeBatchWithBulkhead` that:
1. Processes `keys: List<K>` concurrently using `coroutineScope` + `async`.
2. Caps concurrency using `Semaphore(maxConcurrency).withPermit { ... }`.
3. Enforces a per-item timeout using `withTimeout(itemTimeout) { fetch(key) }` wrapped in `runCatching`.
4. Folds or partitions all outcomes into an immutable `BatchExecutionReport<K, V>(val succeeded: Map<K, V>, val failed: Map<K, String>)` without aborting the entire batch when individual items time out or throw an exception!

### 🎯 Your Task & Constraints
- Must preserve `CancellationException` if the parent coroutine scope itself is cancelled, while catching `TimeoutCancellationException` and domain exceptions per item. (Note: `withTimeoutOrNull` or catching inside `async` per item handles per-item timeouts cleanly!).
- Zero `mutableMapOf` or `mutableListOf`—use `.awaitAll()` + `.fold(...)` or `.partition(...)`.

### 🧪 Functional Test Cases to Pass
```kotlin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max
import kotlin.time.Duration.Companion.milliseconds

class Problem17FunctionalCoroutineBatchTest {
    @Test
    fun `executes concurrently within semaphore limit and partitions successes from timeouts and errors`() =
        runBlocking {
            val activeNow = AtomicInteger(0)
            val peakConcurrency = AtomicInteger(0)

            val keys = listOf("ok-1", "timeout-2", "boom-3", "ok-4")

            val report = executeBatchWithBulkhead(
                keys = keys,
                maxConcurrency = 2,
                itemTimeout = 100.milliseconds,
            ) { key ->
                val current = activeNow.incrementAndGet()
                peakConcurrency.updateAndGet { prev -> max(prev, current) }
                try {
                    when (key) {
                        "timeout-2" -> {
                            delay(300.milliseconds)
                            "never-reached"
                        }
                        "boom-3" -> {
                            delay(20.milliseconds)
                            error("Downstream 502 Bad Gateway")
                        }
                        else -> {
                            delay(30.milliseconds)
                            "enriched-$key"
                        }
                    }
                } finally {
                    activeNow.decrementAndGet()
                }
            }

            assertTrue(peakConcurrency.get() <= 2, "Peak concurrency ${peakConcurrency.get()} exceeded limit 2")
            assertEquals(
                mapOf("ok-1" to "enriched-ok-1", "ok-4" to "enriched-ok-4"),
                report.succeeded,
            )
            assertEquals(setOf("timeout-2", "boom-3"), report.failed.keys)
            assertEquals("Downstream 502 Bad Gateway", report.failed["boom-3"])
        }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

data class BatchExecutionReport<K, V>(
    val succeeded: Map<K, V> = emptyMap(),
    val failed: Map<K, String> = emptyMap(),
)

suspend fun <K, V> executeBatchWithBulkhead(
    keys: List<K>,
    maxConcurrency: Int = 4,
    itemTimeout: Duration = 500.milliseconds,
    fetch: suspend (K) -> V,
): BatchExecutionReport<K, V> =
    coroutineScope {
        val semaphore = Semaphore(maxConcurrency)

        keys
            .map { key ->
                async {
                    semaphore.withPermit {
                        key to runCatching {
                            withTimeout(itemTimeout) {
                                fetch(key)
                            }
                        }
                    }
                }
            }
            .awaitAll()
            .fold(BatchExecutionReport()) { report, (key, result) ->
                result.fold(
                    onSuccess = { value ->
                        report.copy(succeeded = report.succeeded + (key to value))
                    },
                    onFailure = { ex ->
                        report.copy(failed = report.failed + (key to (ex.message ?: "Execution failed")))
                    },
                )
            }
    }
```
</details>

---

## Problem 18 (Kata 5): Raw Base64URL JWT Decoding & Multi-Format Timestamp Normalization (Zero JWT Library!)

### The Scenario
As highlighted in [`planner_from_gemini4_argon.md`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/planner_from_gemini4_argon.md#L150-L223), the previous candidate stumbled when normalizing timestamps across different formats (`java.util.Date`, epoch seconds `Long` vs. epoch millis `Long`, ISO-8601 strings with offsets) and extracting `exp` from a raw `header.payload.signature` JWT string without a third-party library.

> [!IMPORTANT]
> **Two Classic Traps to Remember Cold:**
> 1. **Base64URL vs Base64:** JWT segments are **Base64URL** encoded (`-` and `_` instead of `+` and `/`). Always use `Base64.getUrlDecoder().decode(segment)`, **never** `Base64.getDecoder()`!
> 2. **RFC 7519 `exp` is Seconds (10 digits), NOT Milliseconds (13 digits):** Always use `Instant.ofEpochSecond(expSeconds)`, **never** `Instant.ofEpochMilli(expSeconds)`!

### 🎯 Your Task & Constraints
1. Write a pure timestamp normalizer `fun normalizeToInstant(rawTimestamp: Any?): Result<Instant>` that handles:
   - `Instant` $\rightarrow$ returns as-is
   - `java.util.Date` $\rightarrow$ `rawTimestamp.toInstant()`
   - `Long` or `Int` (`Number`) $\rightarrow$ if the value is $\ge 100\_000\_000\_000L$ (12+ digits, i.e., epoch milliseconds), convert via `Instant.ofEpochMilli(value)`; otherwise treat as RFC 7519 epoch seconds via `Instant.ofEpochSecond(value)`!
   - `String` $\rightarrow$ handles numeric string, UTC ISO-8601 (`Instant.parse`), or offset ISO-8601 (`OffsetDateTime.parse(str).toInstant()`).
2. Write `fun extractRawJwtExpiry(rawJwt: String, objectMapper: com.fasterxml.jackson.databind.ObjectMapper): Result<Instant>` that:
   - Splits `rawJwt` by `"."` and requires `parts.size == 3`.
   - Decodes `parts[1]` with `Base64.getUrlDecoder()`.
   - Parses the JSON map using Jackson's `objectMapper.readValue(payloadBytes, Map::class.java)` and delegates the `"exp"` value to `normalizeToInstant`.

### 🗣️ Pairing Check-in Script (Say This Out Loud Before Typing)
> *"Got it — so we'll normalize both the JWT `exp` claim and the current timestamp into `java.time.Instant`, inject `now: Instant = Instant.now()` so our boundary tests are deterministic, and use `Base64.getUrlDecoder()` with `Instant.ofEpochSecond()` since RFC 7519 `exp` is in epoch seconds. Sound good if I start with the pure normalizer?"*

### 🧪 Functional Test Cases to Pass
```kotlin
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.Base64
import java.util.Date

class Problem18RawJwtAndTimestampNormalizationTest {
    private val mapper = jacksonObjectMapper()
    private val expectedInstant = Instant.parse("2026-10-21T10:00:00Z") // epochSecond = 1792576800

    @Test
    fun `normalizes Date, epoch seconds, epoch millis, UTC ISO, and Offset ISO to the exact same Instant`() {
        val epochSec: Long = expectedInstant.epochSecond
        val epochMs: Long = expectedInstant.toEpochMilli()
        val legacyDate = Date.from(expectedInstant)
        val isoUtc = "2026-10-21T10:00:00Z"
        val isoOffsetBerlin = "2026-10-21T12:00:00+02:00"

        assertEquals(expectedInstant, normalizeToInstant(expectedInstant).getOrThrow())
        assertEquals(expectedInstant, normalizeToInstant(legacyDate).getOrThrow())
        assertEquals(expectedInstant, normalizeToInstant(epochSec).getOrThrow())
        assertEquals(expectedInstant, normalizeToInstant(epochSec.toInt()).getOrThrow())
        assertEquals(expectedInstant, normalizeToInstant(epochMs).getOrThrow())
        assertEquals(expectedInstant, normalizeToInstant(isoUtc).getOrThrow())
        assertEquals(expectedInstant, normalizeToInstant(isoOffsetBerlin).getOrThrow())
    }

    @Test
    fun `extracts expiry Instant from raw Base64URL JWT string`() {
        val header = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"alg":"HS256"}""".toByteArray())
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"sub":"nurse-1","exp":${expectedInstant.epochSecond}}""".toByteArray())
        val rawJwt = "$header.$payload.signature"

        val result = extractRawJwtExpiry(rawJwt, mapper)

        assertEquals(expectedInstant, result.getOrThrow())
    }

    @Test
    fun `fails cleanly on malformed JWT segments or missing exp claim`() {
        assertTrue(extractRawJwtExpiry("only.two", mapper).isFailure)

        val header = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"alg":"HS256"}""".toByteArray())
        val payloadWithoutExp = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"sub":"nurse-1"}""".toByteArray())
        assertTrue(extractRawJwtExpiry("$header.$payloadWithoutExp.sig", mapper).isFailure)
    }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import com.fasterxml.jackson.databind.ObjectMapper
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Base64
import java.util.Date

private const val EPOCH_MILLIS_THRESHOLD = 100_000_000_000L

fun normalizeToInstant(rawTimestamp: Any?): Result<Instant> =
    runCatching {
        when (rawTimestamp) {
            null -> error("Timestamp claim is missing or null")
            is Instant -> rawTimestamp
            is Date -> rawTimestamp.toInstant()
            is Number -> {
                val value = rawTimestamp.toLong()
                if (value >= EPOCH_MILLIS_THRESHOLD) {
                    Instant.ofEpochMilli(value)
                } else {
                    Instant.ofEpochSecond(value)
                }
            }
            is String -> {
                val trimmed = rawTimestamp.trim()
                trimmed.toLongOrNull()
                    ?.let { num -> normalizeToInstant(num).getOrThrow() }
                    ?: runCatching { Instant.parse(trimmed) }
                        .getOrElse { OffsetDateTime.parse(trimmed).toInstant() }
            }
            else -> error("Unsupported timestamp type: ${rawTimestamp::class.simpleName}")
        }
    }

fun extractRawJwtExpiry(
    rawJwt: String,
    objectMapper: ObjectMapper,
): Result<Instant> =
    runCatching {
        val parts = rawJwt.trim().split(".")
        require(parts.size == 3) { "Malformed JWT: expected 3 segments, got ${parts.size}" }

        val payloadBytes = Base64.getUrlDecoder().decode(parts[1])
        val claims = objectMapper.readValue(payloadBytes, Map::class.java)
        normalizeToInstant(claims["exp"]).getOrThrow()
    }
```
</details>

