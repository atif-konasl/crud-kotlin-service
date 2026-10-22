Ran command: Clean up scratch files (`rm -rf /Users/atifanowar/.gemini/antigravity/scratch/repo-wiki`)

Got it—I've removed the files and printed the complete **Voize Onsite Pair Programming Prep & Practice Plan** right here.

---

# 1. Forensic Post-Mortem: Why the Previous Candidate Was Rejected

The candidate had strong pre-onsite signals (100% service test coverage, coroutines workflow, CI/CD, solid case study) and still got rejected with **zero downgrade to mid-level**. Here is what actually happened in the room from the 2 Lead Engineers' perspective:

| Rejection Feedback Given | What Likely Happened in the Room | What the 2 Lead Engineers Concluded |
| :--- | :--- | :--- |
| **"My style of Kotlin does not match that of the company's. They wanted it functional."** | Wrote procedural/imperative code (`var`, multi-step mutations, nested `if/else` blocks, throwing exceptions for control flow, calling `Instant.now()` or `Date()` directly inside functions). | *"Writes Java in Kotlin syntax. Will introduce mutable state bugs and require heavy PR rewrites."* |
| **"Used AI for a simple task (extracting JWT expiry, comparing dates) & struggled to get AI code working."** | Took the recruiter's *"use Cursor!"* advice literally for a 3-line stdlib/library task. Cursor likely mixed `java.util.Date`, `Instant`, or epoch `Long` (seconds vs. millis), causing a multi-minute debugging spiral on a basic task. | *"Over-reliant on AI for fundamentals. Doesn't know standard library APIs (`java.time`) or how to inspect types via IDE (`Cmd+B`). Can't verify AI output quickly."* |
| **"Interrupted 2 of the interviewers in 2 different conversations."** | During high-energy pairing, started talking or typing during a half-second pause before the Lead Engineer finished their full thought, or jumped in mid-sentence when confused. | *"High friction in daily pairing. Reacts before listening completely."* |

---

# 2. The Functional Kotlin Playbook (Voize Lead-Engineer Style)

When Senior/Lead Kotlin engineers say **"we write functional Kotlin"**, they look for **5 concrete habits**:

### Habit 1: Pure Functions & Deterministic Time (The Exact Interview Trap!)
An imperative developer calls `Instant.now()` or `Date()` **inside** the function body (making it impure and hard to test at exact boundaries). A functional Kotlin engineer passes `now: Instant = Instant.now()` (or `clock: Clock = Clock.systemUTC()`) as a parameter.

#### ❌ Imperative / Impure Style (Rejected)
```kotlin
class TokenValidator {
    fun isTokenValid(token: DecodedJWT): Boolean {
        var isValid = false
        val expiry = token.expiresAt
        if (expiry != null) {
            val now = Date() // Impure! Hidden side-effect, untestable at exact boundary
            if (expiry.after(now)) {
                isValid = true
            }
        }
        return isValid
    }
}
```

#### ✅ Functional / Pure Kotlin Style (Lead Engineer Approved)
```kotlin
import java.time.Duration
import java.time.Instant

// 1. Extension function on the domain/library type
// 2. Single expression body (=)
// 3. Explicit `now: Instant` parameter (pure & deterministically testable!)
// 4. Null-safe functional chain without `var` or nested `if`s
fun DecodedJWT.isExpired(
    now: Instant = Instant.now(),
    leeway: Duration = Duration.ZERO
): Boolean =
    expiresAtAsInstant
        ?.let { expiry -> !now.minus(leeway).isBefore(expiry) }
        ?: true // Fail closed: missing `exp` claim is treated as expired
```
> **Say this out loud while typing it:**
> *"I'll pass `now: Instant = Instant.now()` as a default parameter here so the function stays pure and we can test exact boundary timestamps in our unit test without mocking static time."*

---

### Habit 2: Expression-Oriented Pipelines & Value Classes
Avoid early-return `if` ladders and raw `String` primitives. Use `@JvmInline value class` and functional chains (`takeIf`, `let`, `map`, `fold`).

#### ❌ Imperative Style
```kotlin
fun parseAuthHeader(header: String?): String? {
    if (header == null || header.isBlank()) return null
    val parts = header.trim().split(" ")
    if (parts.size != 2 || !parts[0].equals("Bearer", ignoreCase = true)) return null
    return parts[1].takeIf { it.isNotBlank() }
}
```

#### ✅ Functional Style
```kotlin
@JvmInline
value class BearerToken(val raw: String)

private const val BEARER_PREFIX = "Bearer "

fun String?.toBearerToken(): BearerToken? =
    this?.trim()
        ?.takeIf { it.startsWith(BEARER_PREFIX, ignoreCase = true) }
        ?.removePrefix(BEARER_PREFIX)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let(::BearerToken)
```

---

### Habit 3: Algebraic Data Types (`sealed interface`) & Functional Error Handling
Never throw custom exceptions for **expected domain outcomes** (like an expired token, missing claim, or validation error). Model outcomes as a `sealed interface` and use `runCatching` + `.fold()`.

```kotlin
sealed interface TokenVerificationResult {
    data class Valid(val principal: UserPrincipal, val expiresAt: Instant) : TokenVerificationResult
    data class Expired(val expiredAt: Instant, val checkedAt: Instant) : TokenVerificationResult
    data class MissingClaim(val claimName: String) : TokenVerificationResult
    data class Malformed(val reason: String) : TokenVerificationResult
}

fun verifyToken(
    rawToken: String,
    now: Instant = Instant.now()
): TokenVerificationResult =
    runCatching { jwtDecoder.decode(rawToken) }
        .fold(
            onFailure = { error ->
                TokenVerificationResult.Malformed(error.message ?: "Invalid JWT format")
            },
            onSuccess = { jwt ->
                val expiry = jwt.expiresAtAsInstant
                    ?: return@fold TokenVerificationResult.MissingClaim("exp")
                val subject = jwt.subject?.takeIf { it.isNotBlank() }
                    ?: return@fold TokenVerificationResult.MissingClaim("sub")

                if (!now.isBefore(expiry)) {
                    TokenVerificationResult.Expired(expiredAt = expiry, checkedAt = now)
                } else {
                    TokenVerificationResult.Valid(
                        principal = UserPrincipal(subject),
                        expiresAt = expiry
                    )
                }
            }
        )
```

---

### Habit 4: Zero `mutableListOf`, Zero `for` Loops
If your fingers start typing `val list = mutableListOf()` or `for (x in list)` during the onsite, stop and replace with a functional combinator:

| Imperative Habit (Avoid) | Functional Kotlin Idiom (Use Instead) |
| :--- | :--- |
| `val list = mutableListOf(); if (cond) list.add(x)` | `listOfNotNull(err1.takeIf { cond1 }, err2.takeIf { cond2 })` |
| `val map = mutableMapOf(); for (...) map[k] = v` | `.associateBy { it.id }`, `.associateWith { ... }`, `.associate { k to v }` |
| Splitting a list into valid/invalid with 2 mutable lists | `val (valid, invalid) = items.partition { it.isValid() }` |
| Mutating a running accumulator (`var total = ...`) | `items.fold(initial) { acc, item -> ... }` or `items.sumOf { ... }` |
| Updating a collection inside an immutable `data class` | `state.copy(items = state.items + newItem)` |
| Adjacent pair comparison with `for (i in 0 until size - 1)` | `items.sorted().zipWithNext { prev, curr -> ... }` |

---

# 3. Zero-AI Muscle Memory Cheatsheet: Date/Time & JWT

> **Why the candidate struggled:** They had to bring the JWT expiry and the current timestamp into the same format and compare them, and got stuck between `Date`, `Long` (seconds vs. millis), and `Instant`.

### Rule #1: Normalize Everything to `java.time.Instant` Immediately
Never compare `LocalDateTime` (no timezone!), `String`, or raw `Long`s. Convert both timestamps to `java.time.Instant` first:

| Source Format | Conversion to `java.time.Instant` | The Trap to Avoid |
| :--- | :--- | :--- |
| **Current Time** | `Instant.now()` (or `clock.instant()`) | Always pass `now: Instant = Instant.now()` as a parameter! |
| **JWT `exp` / `iat` (`Long`)** | `Instant.ofEpochSecond(expSeconds)` | **JWT `exp` (RFC 7519) is ALWAYS in SECONDS (10 digits), NOT milliseconds!** |
| **Epoch Millis (`Long`)** | `Instant.ofEpochMilli(epochMillis)` | `System.currentTimeMillis()` is 13 digits (millis). |
| **`java.util.Date`** (Auth0 / JJWT) | `date.toInstant()` | Legacy JWT getters like `.expiresAt` or `.expiration` return `Date?`. Just call `.toInstant()`! |
| **ISO-8601 UTC (`2026-10-21T10:15:30Z`)** | `Instant.parse(isoString)` | Wrap in `runCatching` in case of malformed input. |
| **ISO with Offset (`+02:00`)** | `OffsetDateTime.parse(str).toInstant()` | Normalizes any offset to UTC `Instant`. |

### Rule #2: Comparing `Instant`s & Durations
`Instant` implements `Comparable<Instant>`, so Kotlin supports both `<` / `>=` operators and `.isBefore()` / `.isAfter()`:

```kotlin
val now: Instant = Instant.now()
val expiry: Instant = Instant.ofEpochSecond(1729505000L)

// Per RFC 7519 Section 4.1.4: current time MUST be strictly before `exp`.
// If now == expiry, the token is ALREADY EXPIRED.
val isValid: Boolean = now.isBefore(expiry)     // or: now < expiry
val isExpired: Boolean = !now.isBefore(expiry)  // or: now >= expiry

// Adding/subtracting time & calculating gap:
val expiryWithLeeway: Instant = expiry.plus(Duration.ofSeconds(30))
val remaining: Duration = Duration.between(now, expiry) // positive if expiry > now
val isExpiringWithin5Min: Boolean = !remaining.isNegative && remaining <= Duration.ofMinutes(5)
```

### Rule #3: Extracting JWT Expiry (All 4 Scenarios)

1. **Auth0 `java-jwt` (`DecodedJWT`)**:
   ```kotlin
   val expiry: Instant? = decodedJwt.expiresAtAsInstant // or decodedJwt.expiresAt?.toInstant()
   ```
2. **`jjwt` (`Claims`)**:
   ```kotlin
   val expiry: Instant? = claims.expiration?.toInstant()
   ```
3. **Spring Security (`Jwt`)**:
   ```kotlin
   val expiry: Instant? = jwt.expiresAt // Already java.time.Instant?
   ```
4. **Raw JWT String (`header.payload.signature`) with Zero JWT Library**:
   ```kotlin
   import java.time.Instant
   import java.util.Base64
   import kotlinx.serialization.json.Json
   import kotlinx.serialization.json.jsonObject
   import kotlinx.serialization.json.jsonPrimitive
   import kotlinx.serialization.json.longOrNull

   private val json = Json { ignoreUnknownKeys = true }

   fun extractJwtExpiry(rawJwt: String): Result<Instant> = runCatching {
       val parts = rawJwt.split(".")
       require(parts.size == 3) { "Malformed JWT: expected 3 segments, got ${parts.size}" }

       // MUST use getUrlDecoder() (Base64URL), NOT getDecoder()!
       val payloadJson = Base64.getUrlDecoder().decode(parts[1]).toString(Charsets.UTF_8)
       val expSeconds = json.parseToJsonElement(payloadJson)
           .jsonObject["exp"]
           ?.jsonPrimitive
           ?.longOrNull
           ?: error("Missing or non-numeric 'exp' claim")

       Instant.ofEpochSecond(expSeconds)
   }
   ```

### Rule #4: Use `Cmd+B` & `Ctrl+Space` Instead of AI for API Lookup
If you don't remember the exact getter name on a library class (`expiresAt` vs `expiration`):
- Type `token.` and press **`Ctrl + Space`**, then type `exp`.
- Or **`Cmd + Click` (`Cmd + B`)** on the type name (e.g., `DecodedJWT`) to inspect the decompiled interface directly in IntelliJ/Cursor in 2 seconds.
- **Why:** Inspecting types via the compiler looks like a Senior Engineer; asking Cursor *"how to get expiry from token"* looks like a Junior Engineer.

---

# 4. Navigating the "Use Cursor" Trap & 2-on-1 Pairing Etiquette

### Part A: How to Satisfy Both the Recruiter ("Use AI!") and the Lead Engineers ("Don't Use AI for Simple Tasks!")

| Task | Use Cursor/Claude? | What to Do |
| :--- | :--- | :--- |
| **Designing `sealed interface`, `data class`, function signatures** | ❌ **NEVER** | Write by hand while discussing the domain model with the engineers. |
| **Date/time math (`Instant`, `Duration`), collection ops (`map`, `filter`, `fold`)** | ❌ **NEVER** | Write by hand. |
| **1–10 line core business logic (JWT expiry check, validation, state transition)** | ❌ **NEVER** | Write by hand in pure functional style. |
| **Generating 4–6 boundary unit test cases AFTER writing the 1st unit test by hand** | ✅ **YES (Sweet Spot!)** | Write the 1st unit test yourself to establish the pure style. Then ask: *"Now that we have the test setup, mind if I prompt Cursor to generate the boundary test cases for `now == expiry`, `missing exp`, and `malformed token`?"* |
| **Generating mock JSON strings or repetitive test fixtures** | ✅ **YES (Sweet Spot!)** | Use AI to save typing on boilerplate strings, then inspect every line. |

**The 15-Second Kill Switch:** If AI ever generates code with a compiler error or imperative `var`s, **never spend 2 minutes debugging AI code**. Hit `Cmd+Z` after 10 seconds and say: *"Cursor made that mutable/overcomplicated — faster to write those 4 lines cleanly ourselves."*

---

### Part B: Anti-Interruption Protocol for Pairing with 2 Lead Engineers

Why did the previous candidate get flagged for interrupting when they thought they were just following along enthusiastically?
Because enthusiastic Lead Engineers often speak in **two-part thoughts with a 1-second pause in the middle**. If you speak or start typing during that pause, they feel cut off.

Follow these **4 physical & verbal rules**:
1. **Hands Off Keyboard When Either Engineer Speaks:** The instant Interviewer 1 or Interviewer 2 starts talking, take your fingers off the keyboard and look at them. Typing while someone talks feels like interrupting even in silence.
2. **The 1.5-Second Pause Rule:** After an engineer finishes speaking, count *"one-one-thousand"* in your head before replying. Often the second Lead Engineer will jump in to add a nuance—let them finish exchanging thoughts first.
3. **The "Mirror & Confirm" Bridge Before Typing:**
    - When aligned: *"Got it — so we normalize both to `Instant`, inject `now` for testability, and treat `now >= expiry` as expired. Sound good if I write that extension function?"*
    - When you didn't understand something (wait until they finish their full paragraph first!): *"Thanks — let me make sure I caught the second part right: do we want missing `exp` claims to fail closed as `Expired`, or return a separate `InvalidToken` state?"*
4. **Work in 90-Second Micro-Dialogues:** Write signature $\rightarrow$ quick check-in $\rightarrow$ write 6-line pure implementation $\rightarrow$ run test.

---

# 5. Practice Katas (Drill These Before Your Onsite)

Turn **OFF** AI autocomplete and code these 4 katas from scratch in your IDE:

### Kata 1: The Exact Reported Task — JWT Expiry, Leeway & Proactive Refresh
**Prompt:** *Given a JWT, extract `exp`, compare with current time (with optional clock-skew leeway), and classify into `Valid`, `NeedsRefresh` (expiring within 5 mins), `Expired`, or `Invalid`.*

```kotlin
sealed interface TokenStatus {
    data class Valid(val expiresAt: Instant, val remaining: Duration) : TokenStatus
    data class NeedsRefresh(val expiresAt: Instant, val remaining: Duration) : TokenStatus
    data class Expired(val expiredAt: Instant, val expiredBy: Duration) : TokenStatus
    data class Invalid(val reason: String) : TokenStatus
}

class JwtExpiryEvaluator(
    private val refreshThreshold: Duration = Duration.ofMinutes(5),
    private val clockSkewLeeway: Duration = Duration.ZERO
) {
    fun evaluate(
        rawJwt: String,
        now: Instant = Instant.now()
    ): TokenStatus =
        extractExpiry(rawJwt).fold(
            onFailure = { err -> TokenStatus.Invalid(err.message ?: "Malformed JWT") },
            onSuccess = { expiresAt -> classify(expiresAt, now) }
        )

    private fun classify(expiresAt: Instant, now: Instant): TokenStatus {
        val effectiveExpiry = expiresAt.plus(clockSkewLeeway)
        val remaining = Duration.between(now, expiresAt)

        return when {
            !now.isBefore(effectiveExpiry) ->
                TokenStatus.Expired(
                    expiredAt = expiresAt,
                    expiredBy = Duration.between(expiresAt, now)
                )
            remaining <= refreshThreshold ->
                TokenStatus.NeedsRefresh(expiresAt = expiresAt, remaining = remaining)
            else ->
                TokenStatus.Valid(expiresAt = expiresAt, remaining = remaining)
        }
    }

    private fun extractExpiry(rawJwt: String): Result<Instant> = runCatching {
        val parts = rawJwt.split(".")
        require(parts.size == 3) { "Expected 3 JWT segments, got ${parts.size}" }
        val payload = Base64.getUrlDecoder().decode(parts[1]).toString(Charsets.UTF_8)
        val expSeconds = Json.parseToJsonElement(payload)
            .jsonObject["exp"]?.jsonPrimitive?.longOrNull
            ?: error("Missing numeric 'exp' claim")
        Instant.ofEpochSecond(expSeconds)
    }
}
```

---

### Kata 2: Functional Validation Pipeline (Accumulating All Errors Without `mutableListOf`)
**Prompt:** *Validate a voice transcription payload (`transcript` non-blank and $\le 5000$ chars, `recordedAt` not in the future beyond 5s skew, `confidence` in `0.0..1.0`) and return **all** errors at once.*

```kotlin
sealed interface ValidationError {
    data object BlankTranscript : ValidationError
    data class TooLong(val length: Int) : ValidationError
    data class TimestampInFuture(val recordedAt: Instant, val now: Instant) : ValidationError
    data class OutOfRangeConfidence(val score: Double) : ValidationError
}

sealed interface ValidationResult<out T> {
    data class Valid<T>(val value: T) : ValidationResult<T>
    data class Invalid(val errors: List<ValidationError>) : ValidationResult<Nothing>
}

fun VoiceNotePayload.validate(
    now: Instant = Instant.now(),
    allowedSkew: Duration = Duration.ofSeconds(5)
): ValidationResult<VoiceNotePayload> =
    listOfNotNull(
        ValidationError.BlankTranscript.takeIf { transcript.isBlank() },
        ValidationError.TooLong(transcript.length).takeIf { transcript.length > 5000 },
        ValidationError.TimestampInFuture(recordedAt, now).takeIf { recordedAt.isAfter(now.plus(allowedSkew)) },
        ValidationError.OutOfRangeConfidence(confidence).takeIf { confidence !in 0.0..1.0 }
    ).let { errors ->
        if (errors.isEmpty()) ValidationResult.Valid(this)
        else ValidationResult.Invalid(errors)
    }
```

---

### Kata 3: Immutable Time-Windowed Deduplicator / Rate Limiter
**Prompt:** *Reject duplicate webhook/voice events with the same `idempotencyKey` within a 10-minute rolling window and evict expired keys—using pure immutable state.*

```kotlin
sealed interface DeduplicationResult {
    data class Accepted(val nextWindow: DeduplicationWindow) : DeduplicationResult
    data class Duplicate(val firstSeenAt: Instant, val nextWindow: DeduplicationWindow) : DeduplicationResult
}

data class DeduplicationWindow(
    val ttl: Duration = Duration.ofMinutes(10),
    private val seenKeys: Map<String, Instant> = emptyMap()
) {
    fun record(key: String, now: Instant = Instant.now()): DeduplicationResult {
        val cutoff = now.minus(ttl)
        val active = seenKeys.filterValues { seenAt -> seenAt.isAfter(cutoff) }

        return active[key]
            ?.let { originalTime ->
                DeduplicationResult.Duplicate(
                    firstSeenAt = originalTime,
                    nextWindow = copy(seenKeys = active)
                )
            }
            ?: DeduplicationResult.Accepted(
                nextWindow = copy(seenKeys = active + (key to now))
            )
    }
}
```

---

### Kata 4: Functional Coroutines — Concurrent Batch Fetch with Partial Failure Partitioning
**Prompt:** *Fetch metadata for a list of IDs concurrently with a 500ms timeout per item; return a report partitioning succeeded and failed items without aborting the whole batch.*

```kotlin
data class BatchReport<K, V>(
    val succeeded: Map<K, V> = emptyMap(),
    val failed: Map<K, Throwable> = emptyMap()
)

suspend fun <K, V> fetchBatchConcurrently(
    keys: List<K>,
    timeout: kotlin.time.Duration = 500.milliseconds,
    fetch: suspend (K) -> V
): BatchReport<K, V> = coroutineScope {
    keys.map { key ->
        async {
            key to runCatching { withTimeout(timeout) { fetch(key) } }
        }
    }.awaitAll()
     .fold(BatchReport()) { acc, (key, result) ->
         result.fold(
             onSuccess = { value -> acc.copy(succeeded = acc.succeeded + (key to value)) },
             onFailure = { error -> acc.copy(failed = acc.failed + (key to error)) }
         )
     }
}
```

---

# 6. Your 4-Step Action Plan Before Walking Into Their Office

1. **Audit Your Case Study Repo Today (45 mins):**
    - Check every file in the project you'll be extending live.
    - Look up the exact JWT / Auth / JSON / Database classes in your `build.gradle.kts` and `Cmd+Click` into them so you already know whether your token class uses `.expiresAtAsInstant`, `.expiresAt.toInstant()`, or raw JSON claims.
    - Spot any `var`s or `Instant.now()` calls in your existing code so if they ask *"how would you improve this?"*, you can immediately point to making time injectable and state immutable.
2. **Do a 30-Minute Cold Drill (AI Off):**
    - Disable Cursor Tab / Copilot and type Katas 1–4 above from memory, including a JUnit test passing a fixed `Instant.parse("2026-10-21T12:00:00Z")`.
3. **Warm Up Your Laptop 20 Mins Before the Interview:**
    - Run `./gradlew test` once so the Gradle daemon is hot and tests execute in `< 1.5s`.
    - Set editor font size to `16pt` so both Lead Engineers can read your screen easily.
4. **Keep the Team Lunch in Mind:**
    - The lunch after the onsite is still part of the culture evaluation. Keep the same **1.5-second pause rule**, ask curious questions about their Kotlin architecture and voice/healthcare domain challenges, and if they ask how the pairing felt, reflect openly and positively on pairing in a functional style.