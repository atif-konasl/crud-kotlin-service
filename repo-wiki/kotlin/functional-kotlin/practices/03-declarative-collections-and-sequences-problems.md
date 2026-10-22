# Module 03: Declarative Collection Pipelines & Sequences

> **Koty's Focus:** Whenever you are tempted to write `val results = mutableListOf()`, `val map = mutableMapOf()`, or `for (i in 0 until list.size - 1)`, stop! Kotlin's standard library provides expressive, bug-free collection combinators (`partition`, `groupBy`, `associateBy`, `zipWithNext`, `fold`, `windowed`, `asSequence`) that transform data declaratively in a single pipeline.

---

## Problem 9: Single-Pass Batch Partitioning (`partition` & `mapNotNull`)

### The Scenario
In [`ResourceApplicationService.batchSync`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/application/service/ResourceApplicationService.kt#L112-L138), external enrichment calls can either succeed or fail. Right now, our service swallows failures by returning `null` and calling `.filterNotNull()`, losing visibility into *which* `referenceId`s failed and why!

An imperative developer tries to fix this with two mutable lists and a `for` loop:
```kotlin
// ❌ IMPERATIVE ANTI-PATTERN
val succeeded = mutableListOf<Resource>()
val failed = mutableMapOf<String, String>()
for (item in outcomes) {
    if (item.result.isSuccess) {
        succeeded.add(item.result.getOrThrow())
    } else {
        failed[item.refId] = item.result.exceptionOrNull()?.message ?: "Unknown error"
    }
}
```

### 🎯 Your Task & Constraints
Given:
```kotlin
import com.example.demo.domain.model.Resource

data class SyncAttempt(
    val referenceId: String,
    val outcome: Result<Resource>,
)

data class PartitionedBatchReport(
    val resourcesToSave: List<Resource>,
    val failuresByRefId: Map<String, String>,
)
```
Write `fun List<SyncAttempt>.toBatchReport(): PartitionedBatchReport` using:
- `.partition { it.outcome.isSuccess }` to split the attempts in a single pass.
- `.mapNotNull { it.outcome.getOrNull() }` for the successes.
- `.associate { attempt -> attempt.referenceId to (attempt.outcome.exceptionOrNull()?.message ?: "Unknown error") }` for the failures.
- **Zero `mutableListOf`**, **zero `mutableMapOf`**, **zero `for` loops**.

### 🧪 Functional Test Cases to Pass
```kotlin
import com.example.demo.domain.model.Resource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class Problem9BatchPartitioningTest {
    @Test
    fun `partitions successful resources and maps failed referenceIds to error messages`() {
        val r1 = Resource(name = "Res 1", description = "Desc 1")
        val r3 = Resource(name = "Res 3", description = "Desc 3")

        val attempts = listOf(
            SyncAttempt("ref-1", Result.success(r1)),
            SyncAttempt("ref-2", Result.failure(RuntimeException("503 Service Unavailable"))),
            SyncAttempt("ref-3", Result.success(r3)),
            SyncAttempt("ref-4", Result.failure(RuntimeException())),
        )

        val report = attempts.toBatchReport()

        assertEquals(listOf(r1, r3), report.resourcesToSave)
        assertEquals(
            mapOf(
                "ref-2" to "503 Service Unavailable",
                "ref-4" to "Unknown error",
            ),
            report.failuresByRefId,
        )
    }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
fun List<SyncAttempt>.toBatchReport(): PartitionedBatchReport {
    val (successes, failures) = partition { it.outcome.isSuccess }

    return PartitionedBatchReport(
        resourcesToSave = successes.mapNotNull { it.outcome.getOrNull() },
        failuresByRefId = failures.associate { attempt ->
            attempt.referenceId to (attempt.outcome.exceptionOrNull()?.message ?: "Unknown error")
        },
    )
}
```
</details>

---

## Problem 10: Grouping, Indexing & Aggregating (`groupBy`, `mapValues`, `associateBy`)

### The Scenario
Given a flat list of voice transcription events across hospital wards, you need to build a ward-level analytics summary showing:
1. Total audio duration recorded per ward (only counting `COMPLETED` recordings).
2. The highest-confidence recording ID in each ward.

### 🎯 Your Task & Constraints
Given:
```kotlin
import java.time.Duration

enum class RecordingState { COMPLETED, FAILED, CANCELLED }

data class VoiceRecording(
    val id: String,
    val wardId: String,
    val state: RecordingState,
    val duration: Duration,
    val confidence: Double,
)

data class WardSummary(
    val wardId: String,
    val completedCount: Int,
    val totalDuration: Duration,
    val bestRecordingId: String,
)
```
Write `fun List<VoiceRecording>.summarizeByWard(): Map<String, WardSummary>` that:
1. Filters only `RecordingState.COMPLETED` recordings.
2. Groups by `wardId`.
3. Transforms each ward's non-empty list into a `WardSummary` using `mapValues`:
   - `totalDuration`: fold or sum the durations (`fold(Duration.ZERO, Duration::plus)`).
   - `bestRecordingId`: find the recording with highest `confidence` (`maxBy { it.confidence }.id`).
4. Uses a single declarative pipeline with **zero mutable collections**.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Duration

class Problem10WardAggregationTest {
    @Test
    fun `aggregates completed recordings per ward and ignores failed or cancelled ones`() {
        val recordings = listOf(
            VoiceRecording("rec-1", "WARD-A", RecordingState.COMPLETED, Duration.ofSeconds(30), 0.88),
            VoiceRecording("rec-2", "WARD-A", RecordingState.COMPLETED, Duration.ofSeconds(45), 0.96),
            VoiceRecording("rec-3", "WARD-A", RecordingState.FAILED, Duration.ofSeconds(120), 0.99),
            VoiceRecording("rec-4", "WARD-B", RecordingState.COMPLETED, Duration.ofSeconds(60), 0.91),
            VoiceRecording("rec-5", "WARD-C", RecordingState.CANCELLED, Duration.ofSeconds(20), 0.50),
        )

        val summary = recordings.summarizeByWard()

        assertEquals(
            mapOf(
                "WARD-A" to WardSummary(
                    wardId = "WARD-A",
                    completedCount = 2,
                    totalDuration = Duration.ofSeconds(75),
                    bestRecordingId = "rec-2",
                ),
                "WARD-B" to WardSummary(
                    wardId = "WARD-B",
                    completedCount = 1,
                    totalDuration = Duration.ofSeconds(60),
                    bestRecordingId = "rec-4",
                ),
            ),
            summary,
        )
    }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import java.time.Duration

fun List<VoiceRecording>.summarizeByWard(): Map<String, WardSummary> =
    filter { it.state == RecordingState.COMPLETED }
        .groupBy { it.wardId }
        .mapValues { (wardId, wardRecordings) ->
            WardSummary(
                wardId = wardId,
                completedCount = wardRecordings.size,
                totalDuration = wardRecordings.fold(Duration.ZERO) { acc, rec -> acc + rec.duration },
                bestRecordingId = wardRecordings.maxBy { it.confidence }.id,
            )
        }
```
</details>

---

## Problem 11: Consecutive Timestamp Deltas with `sortedBy` & `zipWithNext`

### The Scenario
You are analyzing a care worker's shift telemetry events (which may arrive out of chronological order) to detect **idle gaps** whenever the time elapsed between two consecutive events exceeds `idleThreshold`.

An imperative developer writes `for (i in 0 until sorted.size - 1)` with manual array indexing `sorted[i]` and `sorted[i + 1]`.

### 🎯 Your Task & Constraints
Given:
```kotlin
import java.time.Duration
import java.time.Instant

data class ShiftEvent(val eventId: String, val occurredAt: Instant)

data class IdleGap(
    val fromEventId: String,
    val toEventId: String,
    val gapDuration: Duration,
)
```
Write `fun List<ShiftEvent>.findIdleGaps(idleThreshold: Duration): List<IdleGap>` using:
- `.sortedBy { it.occurredAt }`
- `.zipWithNext { prev, next -> ... }`
- `.filter { it.gapDuration > idleThreshold }`
- **Zero index variables (`i`)** and **zero `for` loops**.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class Problem11ZipWithNextIdleGapTest {
    private val baseTime = Instant.parse("2026-10-21T08:00:00Z")

    @Test
    fun `sorts out-of-order events and detects consecutive gaps strictly exceeding threshold`() {
        val events = listOf(
            ShiftEvent("ev-3", baseTime.plus(Duration.ofMinutes(40))),
            ShiftEvent("ev-1", baseTime),
            ShiftEvent("ev-2", baseTime.plus(Duration.ofMinutes(10))), // 10m gap from ev-1
            ShiftEvent("ev-4", baseTime.plus(Duration.ofMinutes(45))), // 5m gap from ev-3
        )

        // Threshold = 15 minutes -> only the gap between ev-2 (08:10) and ev-3 (08:40) is 30m > 15m
        val gaps = events.findIdleGaps(idleThreshold = Duration.ofMinutes(15))

        assertEquals(
            listOf(
                IdleGap(
                    fromEventId = "ev-2",
                    toEventId = "ev-3",
                    gapDuration = Duration.ofMinutes(30),
                ),
            ),
            gaps,
        )
    }

    @Test
    fun `returns empty list when fewer than 2 events exist`() {
        assertTrue(emptyList<ShiftEvent>().findIdleGaps(Duration.ofMinutes(5)).isEmpty())
        assertTrue(listOf(ShiftEvent("ev-1", baseTime)).findIdleGaps(Duration.ofMinutes(5)).isEmpty())
    }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import java.time.Duration

fun List<ShiftEvent>.findIdleGaps(idleThreshold: Duration): List<IdleGap> =
    sortedBy { it.occurredAt }
        .zipWithNext { prev, next ->
            IdleGap(
                fromEventId = prev.eventId,
                toEventId = next.eventId,
                gapDuration = Duration.between(prev.occurredAt, next.occurredAt),
            )
        }
        .filter { it.gapDuration > idleThreshold }
```
</details>

---

## Problem 12: Event-Sourced State Projection with `fold`

### The Scenario
In a medical documentation workflow, a clinical note is reconstructed by replaying an ordered list of immutable domain events (`NoteEvent`).

### 🎯 Your Task & Constraints
Given:
```kotlin
import java.time.Instant

sealed interface NoteEvent {
    val timestamp: Instant

    data class Created(val noteId: String, val initialText: String, override val timestamp: Instant) : NoteEvent
    data class TextAppended(val addition: String, override val timestamp: Instant) : NoteEvent
    data class TagAdded(val tag: String, override val timestamp: Instant) : NoteEvent
    data class TagRemoved(val tag: String, override val timestamp: Instant) : NoteEvent
    data class Redacted(val wordToRedact: String, override val timestamp: Instant) : NoteEvent
}

data class ProjectedNote(
    val noteId: String = "",
    val content: String = "",
    val tags: Set<String> = emptySet(),
    val lastUpdatedAt: Instant = Instant.EPOCH,
)
```
Write `fun List<NoteEvent>.replay(): ProjectedNote` using `.fold(ProjectedNote()) { state, event -> when (event) { ... } }`:
- `Created`: sets `noteId`, `content = initialText`, and `lastUpdatedAt = timestamp`.
- `TextAppended`: concatenates `" " + addition.trim()` to `content` (or just `addition.trim()` if `content` is empty) and updates `lastUpdatedAt`.
- `TagAdded`: adds `event.tag.lowercase()` using immutable set union (`state.tags + event.tag.lowercase()`) and updates `lastUpdatedAt`.
- `TagRemoved`: removes `event.tag.lowercase()` using immutable set subtraction (`state.tags - event.tag.lowercase()`) and updates `lastUpdatedAt`.
- `Redacted`: replaces all case-insensitive occurrences of `wordToRedact` in `content` with `"[REDACTED]"` and updates `lastUpdatedAt`.

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant

class Problem12EventFoldingTest {
    private val t1 = Instant.parse("2026-10-21T09:00:00Z")
    private val t2 = t1.plusSeconds(10)
    private val t3 = t1.plusSeconds(20)
    private val t4 = t1.plusSeconds(30)
    private val t5 = t1.plusSeconds(40)

    @Test
    fun `replays event stream into immutable ProjectedNote using fold`() {
        val events = listOf(
            NoteEvent.Created("note-1", "Patient John Doe arrived", t1),
            NoteEvent.TextAppended("with mild fever.", t2),
            NoteEvent.TagAdded("Urgent", t3),
            NoteEvent.TagAdded("Fever", t3),
            NoteEvent.TagRemoved("URGENT", t4),
            NoteEvent.Redacted("John Doe", t5),
        )

        val projected = events.replay()

        assertEquals(
            ProjectedNote(
                noteId = "note-1",
                content = "Patient [REDACTED] arrived with mild fever.",
                tags = setOf("fever"),
                lastUpdatedAt = t5,
            ),
            projected,
        )
    }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
fun List<NoteEvent>.replay(): ProjectedNote =
    fold(ProjectedNote()) { state, event ->
        when (event) {
            is NoteEvent.Created ->
                state.copy(
                    noteId = event.noteId,
                    content = event.initialText,
                    lastUpdatedAt = event.timestamp,
                )
            is NoteEvent.TextAppended -> {
                val trimmed = event.addition.trim()
                val nextContent = if (state.content.isEmpty()) trimmed else "${state.content} $trimmed"
                state.copy(content = nextContent, lastUpdatedAt = event.timestamp)
            }
            is NoteEvent.TagAdded ->
                state.copy(
                    tags = state.tags + event.tag.lowercase(),
                    lastUpdatedAt = event.timestamp,
                )
            is NoteEvent.TagRemoved ->
                state.copy(
                    tags = state.tags - event.tag.lowercase(),
                    lastUpdatedAt = event.timestamp,
                )
            is NoteEvent.Redacted ->
                state.copy(
                    content = state.content.replace(event.wordToRedact, "[REDACTED]", ignoreCase = true),
                    lastUpdatedAt = event.timestamp,
                )
        }
    }
```
</details>

---

## Problem 13: Lazy Sequences & Sliding Windows (`asSequence`, `windowed`)

### The Scenario
You have a stream of oxygen saturation ($SpO_2$) sensor readings. You want to find the **first** 3-reading sliding window where **all 3 consecutive valid readings** (ignoring noise readings $< 50\%$) drop below $92\%$, and return the timestamp of the 3rd reading that triggered the alarm.

Because the stream can contain 100,000+ readings, eager collection operations (`filter`, `windowed`, `firstOrNull`) would allocate multiple large intermediate lists. Using `.asSequence()` evaluates lazily and stops the moment the first alarm window is found!

### 🎯 Your Task & Constraints
Given:
```kotlin
import java.time.Instant

data class SpO2Sample(val percentage: Int, val recordedAt: Instant)
```
Write `fun List<SpO2Sample>.findFirstHypoxiaAlarmTimestamp(windowSize: Int = 3, threshold: Int = 92): Instant?` using:
- `.asSequence()`
- `.filter { it.percentage in 50..100 }` (strip sensor disconnect noise)
- `.windowed(size = windowSize, step = 1, partialWindows = false)`
- `.firstOrNull { window -> window.all { it.percentage < threshold } }`
- `?.last()?.recordedAt`

### 🧪 Functional Test Cases to Pass
```kotlin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant

class Problem13SlidingWindowSequenceTest {
    private val t0 = Instant.parse("2026-10-21T11:00:00Z")

    @Test
    fun `finds timestamp of the 3rd consecutive valid reading below threshold while ignoring noise`() {
        val samples = listOf(
            SpO2Sample(98, t0),
            SpO2Sample(90, t0.plusSeconds(10)), // #1 below 92
            SpO2Sample(0, t0.plusSeconds(15)),  // sensor noise (< 50), ignored!
            SpO2Sample(89, t0.plusSeconds(20)), // #2 below 92
            SpO2Sample(91, t0.plusSeconds(30)), // #3 below 92 -> triggers alarm at t0 + 30s!
            SpO2Sample(85, t0.plusSeconds(40)),
        )

        val alarmTime = samples.findFirstHypoxiaAlarmTimestamp(windowSize = 3, threshold = 92)

        assertEquals(t0.plusSeconds(30), alarmTime)
    }

    @Test
    fun `returns null when low readings are interrupted by a normal reading`() {
        val samples = listOf(
            SpO2Sample(90, t0.plusSeconds(10)),
            SpO2Sample(89, t0.plusSeconds(20)),
            SpO2Sample(95, t0.plusSeconds(30)), // recovery resets consecutive streak!
            SpO2Sample(88, t0.plusSeconds(40)),
        )

        assertNull(samples.findFirstHypoxiaAlarmTimestamp(windowSize = 3, threshold = 92))
    }
}
```

<details>
<summary>✅ <b>Koty's Functional Solution</b> (Click to expand)</summary>

```kotlin
import java.time.Instant

fun List<SpO2Sample>.findFirstHypoxiaAlarmTimestamp(
    windowSize: Int = 3,
    threshold: Int = 92,
): Instant? =
    asSequence()
        .filter { it.percentage in 50..100 }
        .windowed(size = windowSize, step = 1, partialWindows = false)
        .firstOrNull { window -> window.all { sample -> sample.percentage < threshold } }
        ?.last()
        ?.recordedAt
```
</details>
