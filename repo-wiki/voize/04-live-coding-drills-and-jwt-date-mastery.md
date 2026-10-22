# Module 04: Live Coding Drills & JWT / Date Mastery

> **Goal:** Build bulletproof muscle memory for `java.time`, JWT claims extraction, timestamp comparisons, and simulate 5 high-probability live extension scenarios that Lead Engineers at Voize ask candidates to implement.

---

## Table of Contents
1. [Core Fluency: The Modern Java/Kotlin Time (`java.time`) Toolkit](#1-core-fluency-the-modern-javakotlin-time-javatime-toolkit)
2. [Spring Security `Jwt` Object Architecture](#2-spring-security-jwt-object-architecture)
3. [Drill 1 (The Exact Interview Task): JWT Expiration & Validation](#3-drill-1-the-exact-interview-task-jwt-expiration--validation)
4. [Drill 2: Multi-Tenant Claim Extraction & Functional RBAC](#4-drill-2-multi-tenant-claim-extraction--functional-rbac)
5. [Drill 3: In-Memory Token Blacklist / Cache with TTL](#5-drill-3-in-memory-token-blacklist--cache-with-ttl)
6. [Drill 4: Coroutine Batch Rate Limiter & Concurrency Extension](#6-drill-4-coroutine-batch-rate-limiter--concurrency-extension)
7. [Drill 5: Domain State Machine Transition with Exhaustive When](#7-drill-5-domain-state-machine-transition-with-exhaustive-when)
8. [Self-Test Practice Protocol (25-Minute Timers)](#8-self-test-practice-protocol-25-minute-timers)

---

## 1. Core Fluency: The Modern Java/Kotlin Time (`java.time`) Toolkit

Never reach for Cursor, Google, or StackOverflow to compare dates or parse timestamps. Commit these standard operations to muscle memory:

```mermaid
flowchart TD
    subgraph Inputs["Possible Timestamp Inputs"]
        I1["Unix Epoch Seconds: 1729504800 (Long)"]
        I2["Unix Epoch Milliseconds: 1729504800000 (Long)"]
        I3["ISO-8601 String: '2026-10-21T10:00:00Z'"]
        I4["Spring Security Jwt: jwt.expiresAt (Instant?)"]
    end

    subgraph Standard["Universal Domain Representation: java.time.Instant"]
        UTC["Instant (UTC, Nanosecond Precision)"]
    end

    subgraph Operations["Domain Operations & Comparisons"]
        O1["instantA.isAfter(instantB) -> Boolean"]
        O2["instantA.isBefore(instantB) -> Boolean"]
        O3["Duration.between(instantA, instantB)"]
        O4["instant.plus(5, ChronoUnit.MINUTES)"]
    end

    I1 -->|"Instant.ofEpochSecond(sec)"| UTC
    I2 -->|"Instant.ofEpochMilli(ms)"| UTC
    I3 -->|"Instant.parse(isoString)"| UTC
    I4 -->|"jwt.expiresAt"| UTC

    UTC --> O1
    UTC --> O2
    UTC --> O3
    UTC --> O4
```

### 1.1 The Essential `Instant` Cheat Sheet
```kotlin
import java.time.Instant
import java.time.Duration
import java.time.Clock
import java.time.temporal.ChronoUnit

// 1. Current Time (Always use Clock for testability!)
val now: Instant = clock.instant() // Production: Clock.systemUTC()

// 2. Parsing from different formats
val fromSec: Instant = Instant.ofEpochSecond(1729504800L)
val fromMs: Instant = Instant.ofEpochMilli(1729504800000L)
val fromIso: Instant = Instant.parse("2026-10-21T10:00:00Z")

// 3. Comparisons
val isExpired: Boolean = expiry.isBefore(now)
val isValid: Boolean = expiry.isAfter(now)
val isStrictlyEqual: Boolean = expiry == now

// 4. Calculating Deltas (Duration)
val remainingTtl: Duration = Duration.between(now, expiry)
val secondsRemaining: Long = remainingTtl.seconds
val isNegative: Boolean = remainingTtl.isNegative // true if expired

// 5. Time Math
val fiveMinutesLater: Instant = now.plus(5, ChronoUnit.MINUTES)
val thirtySecondsAgo: Instant = now.minusSeconds(30)
```

### 1.2 The Golden Rule of Senior Date Testing: `java.time.Clock`
Never use `Instant.now()` directly inside business logic. If you do, your unit tests become flaky or require ugly mocking. Always inject a `Clock`:

```kotlin
// In Production Spring Configuration:
@Bean
fun clock(): Clock = Clock.systemUTC()

// In Unit Tests:
val fixedInstant = Instant.parse("2026-10-21T12:00:00Z")
val testClock = Clock.fixed(fixedInstant, ZoneOffset.UTC)
```

---

## 2. Spring Security `Jwt` Object Architecture

In Spring Boot 3.5 (`spring-boot-starter-oauth2-resource-server`), the incoming security principal is [`org.springframework.security.oauth2.jwt.Jwt`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/infrastructure/config/SecurityConfig.kt):

```kotlin
// Built-in getters on org.springframework.security.oauth2.jwt.Jwt:
val token: Jwt = ...

val subject: String? = token.subject                     // 'sub' claim
val expiresAt: Instant? = token.expiresAt                // 'exp' claim (Already parsed into Instant!)
val issuedAt: Instant? = token.issuedAt                  // 'iat' claim
val tokenValue: String = token.tokenValue                // Raw Bearer string "eyJ..."
val headers: Map<String, Any> = token.headers            // "alg", "kid", "typ"
val claims: Map<String, Any> = token.claims              // Full payload map
```

> [!IMPORTANT]
> **Why the previous candidate stumbled:**
> If you inspect `token.claims["exp"]` manually from the raw map, Jackson/Nimbus may return a `java.lang.Long` or `java.lang.Integer` (epoch seconds). But `token.expiresAt` directly on the `Jwt` object is **already** an `Instant?`. Knowing this standard library method avoids the need to prompt Cursor and prevents type conversion bugs.

---

## 3. Drill 1 (The Exact Interview Task): JWT Expiration & Validation

### The Prompt:
> *"Extend our service to inspect the incoming JWT token, verify if it has expired relative to current UTC time, calculate the remaining TTL, and return a clean functional status."*

### Functional Solution:
```kotlin
package com.example.demo.domain.security

import org.springframework.security.oauth2.jwt.Jwt
import java.time.Clock
import java.time.Duration
import java.time.Instant

sealed interface TokenExpirationStatus {
    data class Active(
        val expiresAt: Instant,
        val remainingTtl: Duration
    ) : TokenExpirationStatus

    data class Expired(
        val expiredAt: Instant,
        val expiredAgo: Duration
    ) : TokenExpirationStatus

    data object MissingExpirationClaim : TokenExpirationStatus
}

class TokenExpiryInspector(
    private val clock: Clock = Clock.systemUTC(),
    private val clockSkewTolerance: Duration = Duration.ofSeconds(30)
) {
    fun inspect(jwt: Jwt): TokenExpirationStatus {
        val expiresAt = jwt.expiresAt ?: return TokenExpirationStatus.MissingExpirationClaim
        val now = clock.instant()

        // Account for distributed clock skew tolerance
        val effectiveNow = now.minus(clockSkewTolerance)

        return if (expiresAt.isAfter(effectiveNow)) {
            TokenExpirationStatus.Active(
                expiresAt = expiresAt,
                remainingTtl = Duration.between(now, expiresAt)
            )
        } else {
            TokenExpirationStatus.Expired(
                expiredAt = expiresAt,
                expiredAgo = Duration.between(expiresAt, now)
            )
        }
    }
}
```

### Complete Unit Tests:
```kotlin
package com.example.demo.domain.security

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.springframework.security.oauth2.jwt.Jwt
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class TokenExpiryInspectorTest {

    private val fixedNow = Instant.parse("2026-10-21T12:00:00Z")
    private val fixedClock = Clock.fixed(fixedNow, ZoneOffset.UTC)
    private val inspector = TokenExpiryInspector(clock = fixedClock, clockSkewTolerance = Duration.ZERO)

    @Test
    fun `should return Active when token expires in future`() {
        val futureExpiry = fixedNow.plusSeconds(300)
        val jwt = createMockJwt(expiresAt = futureExpiry)

        val status = inspector.inspect(jwt)

        assertTrue(status is TokenExpirationStatus.Active)
        val active = status as TokenExpirationStatus.Active
        assertEquals(futureExpiry, active.expiresAt)
        assertEquals(Duration.ofSeconds(300), active.remainingTtl)
    }

    @Test
    fun `should return Expired when token expiry is in past`() {
        val pastExpiry = fixedNow.minusSeconds(120)
        val jwt = createMockJwt(expiresAt = pastExpiry)

        val status = inspector.inspect(jwt)

        assertTrue(status is TokenExpirationStatus.Expired)
        val expired = status as TokenExpirationStatus.Expired
        assertEquals(pastExpiry, expired.expiredAt)
        assertEquals(Duration.ofSeconds(120), expired.expiredAgo)
    }

    @Test
    fun `should return MissingExpirationClaim when expiresAt is null`() {
        val jwt = createMockJwt(expiresAt = null)

        val status = inspector.inspect(jwt)

        assertEquals(TokenExpirationStatus.MissingExpirationClaim, status)
    }

    private fun createMockJwt(expiresAt: Instant?): Jwt {
        return Jwt.withTokenValue("mock-token")
            .header("alg", "RS256")
            .subject("nurse-user-42")
            .let { builder ->
                if (expiresAt != null) builder.expiresAt(expiresAt) else builder
            }
            .build()
    }
}
```

---

## 4. Drill 2: Multi-Tenant Claim Extraction & Functional RBAC

Voize serves hospitals and care homes. Tokens frequently contain tenant identifiers (`tenant_id`) and care worker roles (`roles: ["NURSE", "ADMIN"]`).

### The Prompt:
> *"Extract tenant metadata from the JWT claims, validate that the tenant is active, and ensure the user possesses the required care-worker role."*

### Functional Solution:
```kotlin
package com.example.demo.domain.security

import org.springframework.security.oauth2.jwt.Jwt

@JvmInline
value class TenantId(val value: String)

enum class UserRole { NURSE, DOCTOR, ADMIN, CARE_ASSISTANT }

data class AuthenticatedCareWorker(
    val userId: String,
    val tenantId: TenantId,
    val roles: Set<UserRole>
)

sealed interface ExtractionResult {
    data class Success(val worker: AuthenticatedCareWorker) : ExtractionResult
    sealed interface Failure : ExtractionResult {
        data class MissingClaim(val claimName: String) : Failure
        data class InvalidRole(val rawRole: String) : Failure
    }
}

fun extractCareWorker(jwt: Jwt): ExtractionResult {
    val sub = jwt.subject ?: return ExtractionResult.Failure.MissingClaim("sub")
    val rawTenant = jwt.claims["tenant_id"] as? String
        ?: return ExtractionResult.Failure.MissingClaim("tenant_id")

    val rawRoles = (jwt.claims["roles"] as? List<*>)?.filterIsInstance<String>()
        ?: return ExtractionResult.Failure.MissingClaim("roles")

    val parsedRoles = mutableSetOf<UserRole>()
    for (roleStr in rawRoles) {
        val role = runCatching { UserRole.valueOf(roleStr.uppercase()) }.getOrNull()
            ?: return ExtractionResult.Failure.InvalidRole(roleStr)
        parsedRoles.add(role)
    }

    return ExtractionResult.Success(
        AuthenticatedCareWorker(
            userId = sub,
            tenantId = TenantId(rawTenant),
            roles = parsedRoles
        )
    )
}
```

---

## 5. Drill 3: In-Memory Token Blacklist / Cache with TTL

In voice apps, when a user logs out or switches shifts, their JWT must be immediately revocable before natural expiry.

### The Prompt:
> *"Build an in-memory token blacklist where revoked tokens are stored with an expiry timestamp and automatically evicted once past their TTL."*

### Functional Thread-Safe Solution:
```kotlin
package com.example.demo.infrastructure.security

import java.time.Clock
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

class InMemoryTokenBlacklist(
    private val clock: Clock = Clock.systemUTC()
) {
    // Stores Token ID -> Expiration Instant
    private val revokedTokens = ConcurrentHashMap<String, Instant>()

    fun revoke(tokenId: String, expiresAt: Instant) {
        val now = clock.instant()
        if (expiresAt.isAfter(now)) {
            revokedTokens[tokenId] = expiresAt
        }
    }

    fun isRevoked(tokenId: String): Boolean {
        val expiresAt = revokedTokens[tokenId] ?: return false
        val now = clock.instant()

        return if (expiresAt.isBefore(now)) {
            // Lazy eviction of expired entries
            revokedTokens.remove(tokenId)
            false
        } else {
            true
        }
    }

    fun evictExpiredEntries() {
        val now = clock.instant()
        revokedTokens.entries.removeIf { (_, expiry) -> expiry.isBefore(now) }
    }

    fun size(): Int = revokedTokens.size
}
```

---

## 6. Drill 4: Coroutine Batch Rate Limiter & Concurrency Extension

Voize connects to external speech-to-text and EHR APIs. If 50 audio recordings finish simultaneously, we must batch-sync without overwhelming downstream services.

### The Prompt:
> *"Extend our batch sync coroutine pipeline with a concurrency throttle and a timeout per item."*

### Implementation using Kotlin Coroutines:
```kotlin
package com.example.demo.application.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

data class AudioSyncItem(val id: String, val audioPayload: ByteArray)
data class SyncResult(val id: String, val status: String)

class VoiceBatchSyncer(
    private val maxParallelism: Int = 4,
    private val itemTimeoutMs: Long = 1500L
) {
    private val semaphore = Semaphore(maxParallelism)

    suspend fun syncBatch(items: List<AudioSyncItem>): List<SyncResult> = coroutineScope {
        items.map { item ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    processWithTimeout(item)
                }
            }
        }.awaitAll()
    }

    private suspend fun processWithTimeout(item: AudioSyncItem): SyncResult {
        val result = withTimeoutOrNull(itemTimeoutMs.milliseconds) {
            // Simulated network call to downstream EHR
            executeSync(item)
        }
        return result ?: SyncResult(id = item.id, status = "TIMEOUT_EXCEEDED")
    }

    private suspend fun executeSync(item: AudioSyncItem): SyncResult {
        // Non-blocking processing
        return SyncResult(id = item.id, status = "SYNCED")
    }
}
```

---

## 7. Drill 5: Domain State Machine Transition with Exhaustive When

### The Prompt:
> *"Extend the Resource domain to model an approval workflow (Draft -> InReview -> Approved -> Published / Rejected) using sealed types."*

### Implementation:
```kotlin
package com.example.demo.domain.model

import java.time.Instant

sealed interface ClinicalNoteState {
    data object Draft : ClinicalNoteState
    data class InReview(val submittedBy: String, val submittedAt: Instant) : ClinicalNoteState
    data class Approved(val approvedBy: String, val approvedAt: Instant) : ClinicalNoteState
    data class Rejected(val rejectedBy: String, val reason: String, val rejectedAt: Instant) : ClinicalNoteState
}

data class ClinicalDocumentation(
    val id: String,
    val patientId: String,
    val transcriptionText: String,
    val state: ClinicalNoteState
) {
    fun submitForReview(workerId: String, now: Instant): Result<ClinicalDocumentation> = when (state) {
        is ClinicalNoteState.Draft -> 
            Result.success(copy(state = ClinicalNoteState.InReview(workerId, now)))
        is ClinicalNoteState.InReview, is ClinicalNoteState.Approved, is ClinicalNoteState.Rejected -> 
            Result.failure(IllegalStateException("Cannot submit note currently in state: $state"))
    }

    fun approve(approverId: String, now: Instant): Result<ClinicalDocumentation> = when (state) {
        is ClinicalNoteState.InReview -> 
            Result.success(copy(state = ClinicalNoteState.Approved(approverId, now)))
        else -> 
            Result.failure(IllegalStateException("Only notes InReview can be approved"))
    }
}
```

---

## 8. Self-Test Practice Protocol (25-Minute Timers)

To guarantee you are 100% prepared for the onsite round:
1. **Set a timer for 25 minutes.**
2. **Open a blank Kotlin file** in `src/test/kotlin/com/example/demo/`.
3. **Implement Drill 1 (JWT Expiry) completely from scratch** without looking at notes, without invoking Cursor, and without Googling.
4. **Run `./gradlew test` and `./gradlew ktlintCheck`.** Verify it compiles on the first try with 0 warnings.
5. Repeat for Drill 2 and Drill 3.
