# Module 02: Sealed Hierarchies & Railway-Oriented Error Handling

> **Koty's Focus:** In imperative Java, developers throw unchecked exceptions (`throw InvalidResourceStateException(...)`) for expected business rules. In Functional Kotlin, expected domain outcomes are modeled in the **return type** using `sealed interface`, `kotlin.Result<T>`, or `Either<Error, Value>`, so the compiler forces callers to handle every branch exhaustively.

---

## Problem 5: Fixing `Resource.activate()` with Exhaustive `when` & Sealed Outcomes

### The Scenario
Look at [`Resource.activate()`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/domain/model/Resource.kt#L27-L32) in our project today:

```kotlin
// From src/main/kotlin/com/example/demo/domain/model/Resource.kt
fun activate(): Resource {
    if (status == ResourceStatus.ACTIVE) {
        throw InvalidResourceStateException("Cannot activate an archived resource.")
    }
    return this.copy(status = ResourceStatus.ACTIVE, updatedAt = Instant.now())
}
```

Did you spot the **3 problems** in those 6 lines?
1. **Logic bug from missing exhaustive `when`:** The `if` checks `status == ResourceStatus.ACTIVE`, while the error message says `"Cannot activate an archived resource"`—and if the resource is actually `ARCHIVED`, it silently activates it!
2. **Hidden side effect:** It calls `Instant.now()` inside `activate()`.
3. **Exception for expected domain state:** It throws `InvalidResourceStateException` instead of returning an explicit functional result.

### 🎯 Your Task & Constraints
1. Define a `sealed interface ActivationOutcome`:
   - `data class Activated(val resource: Resource) : ActivationOutcome`
   - `data class AlreadyActive(val resource: Resource) : ActivationOutcome`
   - `data class CannotActivateArchived(val resourceId: ResourceId) : ActivationOutcome`
2. Write `fun Resource.activateFunctionally(now: Instant = Instant.now()): ActivationOutcome` using an **exhaustive `when (status)` expression** with **no `else` branch**:
   - `ResourceStatus.DRAFT` $\rightarrow$ returns `Activated(copy(status = ResourceStatus.ACTIVE, updatedAt = now))`
   - `ResourceStatus.ACTIVE` $\rightarrow$ returns `AlreadyActive(this)` (idempotent, does not bump `updatedAt`!)
   - `ResourceStatus.ARCHIVED` $\rightarrow$ returns `CannotActivateArchived(this.id)`

### 🧪 Functional Test Cases to Pass
```kotlin
import com.example.demo.domain.model.Resource
import com.example.demo.domain.model.ResourceStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant

class Problem5ExhaustiveResourceActivationTest {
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

        assertEquals(ActivationOutcome.AlreadyActive(active), outcome)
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
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import com.example.demo.domain.model.Resource
import com.example.demo.domain.model.ResourceId
import com.example.demo.domain.model.ResourceStatus
import java.time.Instant

sealed interface ActivationOutcome {
    data class Activated(val resource: Resource) : ActivationOutcome
    data class AlreadyActive(val resource: Resource) : ActivationOutcome
    data class CannotActivateArchived(val resourceId: ResourceId) : ActivationOutcome
}

fun Resource.activateFunctionally(now: Instant = Instant.now()): ActivationOutcome =
    when (status) {
        ResourceStatus.DRAFT ->
            ActivationOutcome.Activated(copy(status = ResourceStatus.ACTIVE, updatedAt = now))
        ResourceStatus.ACTIVE ->
            ActivationOutcome.AlreadyActive(this)
        ResourceStatus.ARCHIVED ->
            ActivationOutcome.CannotActivateArchived(id)
    }
```

**Why Lead Engineers Love This:**
By matching exhaustively on `ResourceStatus` without `else`, the bug in [`Resource.kt`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/domain/model/Resource.kt#L27-L32) where `ARCHIVED` was accidentally overlooked becomes **impossible to compile**.
</details>

---

## Problem 6: Railway-Oriented Pipeline with `kotlin.Result` (`runCatching`, `mapCatching`, `fold`)

### The Scenario
You need to parse a raw webhook header timestamp (which might be epoch seconds as a string `"1729504800"` or an ISO-8601 string `"2026-10-21T10:00:00Z"`), verify that the event is not older than `maxAge` (replay attack protection), and format a human-readable audit log entry.

### ❌ Imperative `try/catch` Pyramid (Refactor This!)
```kotlin
fun verifyWebhookTimestampImperative(
    rawTimestamp: String,
    now: Instant,
    maxAge: Duration,
): String {
    val parsed: Instant
    try {
        val epochSec = rawTimestamp.trim().toLongOrNull()
        if (epochSec != null) {
            parsed = Instant.ofEpochSecond(epochSec)
        } else {
            parsed = Instant.parse(rawTimestamp.trim())
        }
    } catch (e: Exception) {
        return "REJECTED: Malformed timestamp '$rawTimestamp'"
    }

    val age = Duration.between(parsed, now)
    if (age.isNegative) {
        return "REJECTED: Timestamp is in the future"
    }
    if (age > maxAge) {
        return "REJECTED: Webhook expired (${age.seconds}s old)"
    }
    return "ACCEPTED: age=${age.seconds}s"
}
```

### 🎯 Your Task & Constraints
Write three composable pure functions using `kotlin.Result`:
1. `fun parseFlexibleInstant(raw: String): Result<Instant>` using `runCatching` (supports either epoch seconds `toLongOrNull()?.let(Instant::ofEpochSecond)` or `Instant.parse(trimmed)`).
2. `fun Instant.validateWebhookAge(now: Instant, maxAge: Duration): Result<Duration>` using `runCatching` + `require(...)` to verify `!age.isNegative` (`"Timestamp is in the future"`) and `age <= maxAge` (`"Webhook expired (${age.seconds}s old)"`).
3. `fun verifyWebhookTimestamp(rawTimestamp: String, now: Instant = Instant.now(), maxAge: Duration = Duration.ofMinutes(5)): String` chaining `parseFlexibleInstant(rawTimestamp).mapCatching { ... }.fold(...)` with **zero `try/catch` blocks**.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class Problem6RailwayResultPipelineTest {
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
```

<details>
<summary>💡 <b>Koty's Hint</b> (Click to expand)</summary>

In `kotlin.Result`:
- `Result.mapCatching { value -> ... }` transforms a success value and automatically catches any exception thrown by `require(...)` inside the block, turning it into a failed `Result`!
- Use `recoverCatching` or `.fold(onSuccess = ..., onFailure = ...)` at the end of the pipeline to produce the final `String`.
</details>

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import java.time.Duration
import java.time.Instant

fun parseFlexibleInstant(raw: String): Result<Instant> =
    runCatching {
        val trimmed = raw.trim()
        trimmed.toLongOrNull()
            ?.let(Instant::ofEpochSecond)
            ?: Instant.parse(trimmed)
    }.recoverCatching {
        error("Malformed timestamp '$raw'")
    }

fun Instant.validateWebhookAge(
    now: Instant,
    maxAge: Duration,
): Result<Duration> =
    runCatching {
        val age = Duration.between(this, now)
        require(!age.isNegative) { "Timestamp is in the future" }
        require(age <= maxAge) { "Webhook expired (${age.seconds}s old)" }
        age
    }

fun verifyWebhookTimestamp(
    rawTimestamp: String,
    now: Instant = Instant.now(),
    maxAge: Duration = Duration.ofMinutes(5),
): String =
    parseFlexibleInstant(rawTimestamp)
        .mapCatching { timestamp -> timestamp.validateWebhookAge(now, maxAge).getOrThrow() }
        .fold(
            onSuccess = { age -> "ACCEPTED: age=${age.seconds}s" },
            onFailure = { err -> "REJECTED: ${err.message}" },
        )
```
</details>

---

## Problem 7: Accumulating All Validation Errors Without `mutableListOf`

### The Scenario
When a nurse submits a voice-transcribed medication entry, the backend must validate **all 4 business rules simultaneously** and return **every** validation error found (not fail on the first one!).

An imperative developer reaches for `val errors = mutableListOf<MedicationValidationError>()` and four `if` statements calling `errors.add(...)`.

### 🎯 Your Task & Constraints
Given these domain types:
```kotlin
import java.time.Duration
import java.time.Instant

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
```

Write `fun MedicationOrderDraft.validate(now: Instant = Instant.now(), minConfidence: Double = 0.80, clockSkew: Duration = Duration.ofSeconds(5)): ValidationOutcome<MedicationOrderDraft>` using:
- `listOfNotNull(...)` + `.takeIf { ... }` for each rule:
  1. `patientId.isBlank()` $\rightarrow$ `BlankPatientId`
  2. `medicationName.isBlank()` $\rightarrow$ `BlankMedicationName`
  3. `dosageMg <= 0.0 || dosageMg > 5000.0` $\rightarrow$ `InvalidDosage(dosageMg)`
  4. `confidenceScore < minConfidence || confidenceScore > 1.0` $\rightarrow$ `LowTranscriptionConfidence(confidenceScore, minConfidence)`
  5. `recordedAt.isAfter(now.plus(clockSkew))` $\rightarrow$ `RecordedInFuture(recordedAt, now)`
- **Zero `mutableListOf`** and **zero `var`**.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant

class Problem7ErrorAccumulationValidationTest {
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
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import java.time.Duration
import java.time.Instant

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
            .takeIf { confidenceScore < minConfidence || confidenceScore > 1.0 },
        MedicationValidationError.RecordedInFuture(recordedAt, now)
            .takeIf { recordedAt.isAfter(now.plus(clockSkew)) },
    ).let { errors ->
        if (errors.isEmpty()) {
            ValidationOutcome.Valid(this)
        } else {
            ValidationOutcome.Invalid(errors)
        }
    }
```
</details>

---

## Problem 8: Designing a Typed `DomainResult<E, S>` Monad (`map`, `flatMap`, `fold`)

### The Scenario
`kotlin.Result<T>` always wraps a `Throwable` on the failure track. When Lead Engineers want **typed domain errors** without pulling in an external library like Arrow, they write a 20-line `DomainResult<out E, out S>` sealed hierarchy with `map`, `flatMap`, and `fold`.

### 🎯 Your Task & Constraints
Implement `DomainResult<out E, out S>` with:
- `data class Success<out S>(val value: S) : DomainResult<Nothing, S>`
- `data class Failure<out E>(val error: E) : DomainResult<E, Nothing>`
- `inline fun <T> map(transform: (S) -> T): DomainResult<E, T>`
- `inline fun <E2, T> flatMap(transform: (S) -> DomainResult<E2, T>): DomainResult<E2, T>` where `E : E2` (or using `@UnsafeVariance E`)
- `inline fun <R> fold(onFailure: (E) -> R, onSuccess: (S) -> R): R`

Then use `flatMap` to chain three fallible steps:
1. `parseResourceUuid(raw: String): DomainResult<ResourceError, UUID>`
2. `findResource(id: UUID): DomainResult<ResourceError, Resource>`
3. `ensureDraftStatus(resource: Resource): DomainResult<ResourceError, Resource>`

### 🧪 Functional Test Cases to Pass
```kotlin
import com.example.demo.domain.model.Resource
import com.example.demo.domain.model.ResourceId
import com.example.demo.domain.model.ResourceStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.UUID

sealed interface ResourceError {
    data class InvalidUuid(val raw: String) : ResourceError
    data class NotFound(val id: UUID) : ResourceError
    data class NotInDraft(val id: UUID, val currentStatus: ResourceStatus) : ResourceError
}

class Problem8TypedDomainResultTest {
    private val validUuid = UUID.fromString("11111111-2222-3333-4444-555555555555")
    private val draftResource = Resource(
        id = ResourceId(validUuid),
        name = "Draft Note",
        description = "Initial",
        status = ResourceStatus.DRAFT,
    )
    private val activeResource = draftResource.copy(status = ResourceStatus.ACTIVE)

    private val db = mapOf(validUuid to draftResource)

    @Test
    fun `chains map and flatMap on the happy path`() {
        val outcome = loadEditableResourceName("11111111-2222-3333-4444-555555555555", db)
        assertEquals(DomainResult.Success("DRAFT NOTE"), outcome)
    }

    @Test
    fun `short-circuits at step 1 when UUID is malformed`() {
        val outcome = loadEditableResourceName("not-a-uuid", db)
        assertEquals(DomainResult.Failure(ResourceError.InvalidUuid("not-a-uuid")), outcome)
    }

    @Test
    fun `short-circuits at step 2 when resource is missing from map`() {
        val missingId = "99999999-9999-9999-9999-999999999999"
        val outcome = loadEditableResourceName(missingId, db)
        assertEquals(
            DomainResult.Failure(ResourceError.NotFound(UUID.fromString(missingId))),
            outcome,
        )
    }

    @Test
    fun `short-circuits at step 3 when resource is not in DRAFT status`() {
        val activeDb = mapOf(validUuid to activeResource)
        val outcome = loadEditableResourceName(validUuid.toString(), activeDb)
        assertEquals(
            DomainResult.Failure(ResourceError.NotInDraft(validUuid, ResourceStatus.ACTIVE)),
            outcome,
        )
    }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import com.example.demo.domain.model.Resource
import com.example.demo.domain.model.ResourceStatus
import java.util.UUID

sealed interface DomainResult<out E, out S> {
    data class Success<out S>(val value: S) : DomainResult<Nothing, S>
    data class Failure<out E>(val error: E) : DomainResult<E, Nothing>

    inline fun <T> map(transform: (S) -> T): DomainResult<E, T> =
        when (this) {
            is Success -> Success(transform(value))
            is Failure -> this
        }

    inline fun <T> flatMap(transform: (S) -> DomainResult<@UnsafeVariance E, T>): DomainResult<E, T> =
        when (this) {
            is Success -> transform(value)
            is Failure -> this
        }

    inline fun <R> fold(
        onFailure: (E) -> R,
        onSuccess: (S) -> R,
    ): R =
        when (this) {
            is Success -> onSuccess(value)
            is Failure -> onFailure(error)
        }
}

fun parseResourceUuid(raw: String): DomainResult<ResourceError, UUID> =
    runCatching { UUID.fromString(raw.trim()) }
        .fold(
            onSuccess = { DomainResult.Success(it) },
            onFailure = { DomainResult.Failure(ResourceError.InvalidUuid(raw)) },
        )

fun findResource(
    id: UUID,
    store: Map<UUID, Resource>,
): DomainResult<ResourceError, Resource> =
    store[id]
        ?.let { DomainResult.Success(it) }
        ?: DomainResult.Failure(ResourceError.NotFound(id))

fun ensureDraftStatus(resource: Resource): DomainResult<ResourceError, Resource> =
    if (resource.status == ResourceStatus.DRAFT) {
        DomainResult.Success(resource)
    } else {
        DomainResult.Failure(ResourceError.NotInDraft(resource.id.value, resource.status))
    }

fun loadEditableResourceName(
    rawId: String,
    store: Map<UUID, Resource>,
): DomainResult<ResourceError, String> =
    parseResourceUuid(rawId)
        .flatMap { uuid -> findResource(uuid, store) }
        .flatMap { resource -> ensureDraftStatus(resource) }
        .map { resource -> resource.name.uppercase() }
```
</details>
