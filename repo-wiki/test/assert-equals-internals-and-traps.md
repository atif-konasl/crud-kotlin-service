# How `assertEquals` Works Under the Hood, Its Capabilities, and When It Breaks

> **Koty's Note:** `assertEquals(expected, actual)` looks like a magic test comparator, but under the hood it is a thin wrapper around JVM `equals()` and `toString()`. Understanding **how** it executes—and the **7 classic situations where it breaks**—will save you from embarrassing debugging spirals during live pair programming.

---

## Table of Contents
1. [How `assertEquals` Works Inside (Step-by-Step JVM Trace)](#1-how-assertequals-works-inside-step-by-step-jvm-trace)
2. [Why `data class` and `data object` Work So Well With `assertEquals`](#2-why-data-class-and-data-object-work-so-well-with-assertequals)
3. [What Are the Capabilities of `assertEquals`?](#3-what-are-the-capabilities-of-assertequals)
4. [JUnit 5 `Assertions.assertEquals` vs. `kotlin.test.assertEquals`](#4-junit-5-assertionsassertequals-vs-kotlintestassertequals)
5. [When Does `assertEquals` Break? (The 7 Classic Traps & Fixes)](#5-when-does-assertequals-break-the-7-classic-traps--fixes)
6. [Summary Decision Matrix](#6-summary-decision-matrix)

---

## 1. How `assertEquals` Works Inside (Step-by-Step JVM Trace)

When you call JUnit 5's `org.junit.jupiter.api.Assertions.assertEquals(expected, actual)` on two objects, JUnit executes this exact internal logic:

```mermaid
flowchart TD
    Start["assertEquals(expected, actual)"] --> Step1{"1. Are both null, OR do both point\nto the exact same memory address?\n(expected === actual)"}
    Step1 -->|Yes| Pass["✅ TEST PASSES"]
    Step1 -->|No| Step2{"2. Is one null and\nthe other non-null?"}
    Step2 -->|Yes| Fail["❌ THROWS AssertionFailedError\nCalls expected.toString() & actual.toString()"]
    Step2 -->|No| Step3{"3. Does expected.equals(actual)\nreturn true?"}
    Step3 -->|Yes| Pass
    Step3 -->|No| Fail
```

### The Simplified JUnit 5 Source Code
If you `Cmd + Click` (`Cmd + B`) into `Assertions.assertEquals(Object expected, Object actual)` in IntelliJ, here is what happens inside `AssertionUtils.java`:

```kotlin
// Conceptual translation of JUnit 5's internal AssertEquals:
fun assertEquals(expected: Any?, actual: Any?) {
    // Step 1: Fast path — same reference in memory (or both are null)
    if (expected === actual) return

    // Step 2 & 3: Null check + delegates directly to `expected.equals(actual)`!
    val isEqual = expected != null && expected.equals(actual)

    // Step 4: If false, build AssertionFailedError using `.toString()` for the IDE diff viewer
    if (!isEqual) {
        throw org.opentest4j.AssertionFailedError(
            "expected: <$expected> but was: <$actual>",
            expected,
            actual,
        )
    }
}
```

> [!IMPORTANT]
> **The Golden Takeaway:**
> `assertEquals` does **NOT** use reflection to inspect your object's fields! It simply asks your object: **`expected.equals(actual)`**.
> - If your class implements `.equals()` by comparing fields (like a `data class`, `List`, `Map`, `Set`, `String`, `Instant`), `assertEquals` compares the contents.
> - If your class does **not** override `.equals()` (like a plain `class` or a `ByteArray`), `assertEquals` falls back to `java.lang.Object.equals()`, which only checks if both variables point to the **same memory address (`===`)**!

---

## 2. Why `data class` and `data object` Work So Well With `assertEquals`

When you write a Kotlin **`data class`**, the compiler automatically generates two methods that `assertEquals` relies on:
1. **`equals(other: Any?): Boolean`** — compares every property declared in the primary constructor (`val id`, `val name`, `val status`, etc.) one by one.
2. **`toString(): String`** — formats `"Resource(id=..., name=..., status=ACTIVE)"` so when `assertEquals` fails, IntelliJ can pop open a **Click to see difference** window and highlight the exact field that differed!

```kotlin
data class PatientVital(val patientId: String, val bpm: Int)

val expected = PatientVital("pat-1", 80) // Memory address 0x1001
val actual   = PatientVital("pat-1", 80) // Memory address 0x1002

// 1. expected === actual is false (different memory addresses)
// 2. expected.equals(actual) compares ("pat-1" == "pat-1" && 80 == 80) -> returns true!
assertEquals(expected, actual) // ✅ PASSES!
```

---

## 3. What Are the Capabilities of `assertEquals`?

Out of the box, JUnit 5's `assertEquals` provides several overloaded capabilities:

### 3.1 Deep Structural Comparison of Collections & Maps
Because Kotlin's `List`, `Set`, `Map`, `Pair`, and `Triple` all override `.equals()` recursively:
- **`List<T>`:** Checks that both lists have the **same size** and the **same elements in the exact same order** (`listA[i] == listB[i]`).
- **`Set<T>`:** Checks that both sets contain the **same unique elements regardless of order**.
- **`Map<K, V>`:** Checks that both maps have the **same key-value pairs regardless of key insertion order**.
- **Nested Trees:** `assertEquals` can compare a `Map<String, List<WardSummary>>` containing nested `data class`es, `Instant`s, and `sealed interface` instances in **one single line**!

### 3.2 Floating-Point Comparison with Delta Tolerance (`delta`)
For `Double` and `Float`, `assertEquals` has a 3-argument overload that accepts a tolerance (`delta`):
```kotlin
// Passes if |expected - actual| <= 0.0001
assertEquals(0.3, 0.1 + 0.2, 0.0001)
```

### 3.3 Lazy Failure Messages (`() -> String`)
You can pass a trailing lambda as the failure message. The string is **only** constructed if the assertion actually fails:
```kotlin
assertEquals(expectedStatus, actualStatus) {
    "Token validation failed for user=${user.id} at timestamp=$now"
}
```

---

## 4. JUnit 5 `Assertions.assertEquals` vs. `kotlin.test.assertEquals`

In Kotlin projects, there are two popular `assertEquals` imports:
1. `org.junit.jupiter.api.Assertions.assertEquals` (JUnit 5)
2. `kotlin.test.assertEquals` (Kotlin Standard Test Library)

What is the difference? **Compile-time type safety!**
- JUnit 5's signature is `assertEquals(expected: Any?, actual: Any?)`—it accepts *any* two unrelated types (`assertEquals("100", 100)` compiles without warning and fails at runtime!).
- Kotlin's `kotlin.test.assertEquals` has the signature `<T> assertEquals(expected: T, actual: T)`—if you accidentally compare a `String` with an `Int` or a `ResourceId` with a `UUID`, **the Kotlin compiler flags a type error before you even run the test!**

---

## 5. When Does `assertEquals` Break? (The 7 Classic Traps & Fixes)

Here are the **7 real-world scenarios** where `assertEquals(expected, actual)` fails even though the values *look* identical to a human reader:

---

### 🚨 Trap 1: Regular `class` (or JPA `@Entity`) That Doesn't Override `equals()`
If you declare a regular `class` (without the `data` keyword) and don't override `equals()`, it inherits `Object.equals()`, which only checks memory address (`===`):

```kotlin
// ❌ Regular `class` (NOT a `data class`)
class TokenReport(val subject: String, val valid: Boolean)

val expected = TokenReport("nurse-1", true) // Heap 0x1001
val actual   = TokenReport("nurse-1", true) // Heap 0x1002

// ❌ BREAKS! Throws AssertionFailedError:
// expected: com.example.TokenReport@1a2b3c but was: com.example.TokenReport@4d5e6f
assertEquals(expected, actual)
```
**✅ How to Fix:** Use `data class TokenReport(...)` for domain values and DTOs.

---

### 🚨 Trap 2: Arrays (`ByteArray`, `IntArray`, `Array<T>`) — Even Inside a `data class`!
On the JVM, arrays (`ByteArray`, `Array<String>`) **do not override `equals()`**—calling `byteArray1.equals(byteArray2)` only checks if they are the same array in memory!

Even worse: if you put a `ByteArray` inside a **`data class`** (like `AudioSyncItem` in our voice drills!), the compiler's auto-generated `data class.equals()` still calls reference `.equals()` on the array!

```kotlin
data class AudioSyncItem(val id: String, val audioPayload: ByteArray)

val item1 = AudioSyncItem("clip-1", byteArrayOf(1, 2, 3))
val item2 = AudioSyncItem("clip-1", byteArrayOf(1, 2, 3))

// ❌ BREAKS! Even though it's a `data class`, `byteArrayOf(1,2,3) != byteArrayOf(1,2,3)`!
assertEquals(item1, item2)
```
**✅ How to Fix:**
- When comparing two raw arrays in a test, use **`assertArrayEquals(expectedBytes, actualBytes)`** (or `assertTrue(expectedBytes.contentEquals(actualBytes))`).
- Inside a domain `data class`, either use an immutable `List<Byte>` / `io.ktor.utils.io.core.ByteReadPacket` / `okio.ByteString`, or override `equals()` and `hashCode()` using `audioPayload.contentEquals(other.audioPayload)` and `audioPayload.contentHashCode()`.

---

### 🚨 Trap 3: `BigDecimal` Scale Mismatch (`BigDecimal("20.0")` vs. `BigDecimal("20.00")`)
In financial and clinical dosage math, `BigDecimal.equals()` checks **both** the numeric value **and** the decimal scale (`scale()` = number of digits after the decimal point):

```kotlin
val expected = BigDecimal("20.0")  // value = 20, scale = 1
val actual   = BigDecimal("20.00") // value = 20, scale = 2 (e.g. after multiplication or DB read)

// ❌ BREAKS! expected: <20.0> but was: <20.00>
assertEquals(expected, actual)
```
**✅ How to Fix:**
Compare `BigDecimal` values using `compareTo` (which ignores scale) or AssertJ:
```kotlin
// ✅ Passes! compareTo() returns 0 when numerically equal regardless of scale
assertEquals(0, expected.compareTo(actual))

// ✅ Or with AssertJ (included in spring-boot-starter-test):
org.assertj.core.api.Assertions.assertThat(actual).isEqualByComparingTo(expected)
```

---

### 🚨 Trap 4: Floating-Point Binary Rounding (`Double` without `delta`)
In IEEE 754 binary floating-point math, `0.1 + 0.2` evaluates to `0.30000000000000004`:

```kotlin
val score = 0.1 + 0.2

// ❌ BREAKS! expected: <0.3> but was: <0.30000000000000004>
assertEquals(0.3, score)
```
**✅ How to Fix:** Always supply the 3rd parameter (`delta`) when asserting on `Double` or `Float`:
```kotlin
// ✅ Passes!
assertEquals(0.3, score, 1e-6)
```

---

### 🚨 Trap 5: Number Type Mismatch (`Int` vs. `Long`)
In JUnit 5, if a function returns a `Long` (e.g., `duration.seconds` which is `Long`) and you write `120` (an `Int` literal) in `assertEquals`:

```kotlin
val secondsRemaining: Long = Duration.ofMinutes(2).seconds

// ❌ BREAKS at runtime in JUnit 5!
// java.lang.Integer(120).equals(java.lang.Long(120L)) is FALSE!
// expected: java.lang.Integer@<120> but was: java.lang.Long@<120>
org.junit.jupiter.api.Assertions.assertEquals(120, secondsRemaining)
```
**✅ How to Fix:** Match the `L` suffix (`assertEquals(120L, secondsRemaining)`) or use `kotlin.test.assertEquals` so the compiler warns you immediately.

---

### 🚨 Trap 6: Unfrozen `Instant.now()` or `UUID.randomUUID()` Inside a `data class`
Look at [`Resource.kt`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/domain/model/Resource.kt#L14-L22) in this repository:

```kotlin
data class Resource(
    val id: ResourceId = ResourceId(UUID.randomUUID()),
    val name: String,
    val description: String,
    val status: ResourceStatus = ResourceStatus.DRAFT,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
)
```
If your service creates a `Resource(name = "Monitor", description = "ICU")` inside a method, and your unit test creates `val expected = Resource(name = "Monitor", description = "ICU")`, then:
```kotlin
// ❌ BREAKS!
// `expected` and `actual` generated DIFFERENT random UUIDs and DIFFERENT nanosecond timestamps!
assertEquals(expected, actual)
```
**✅ How to Fix:**
1. **Functional Design Fix (Best):** Inject `now: Instant` (or `Clock`) and `idGenerator` so timestamps and IDs are deterministic in tests.
2. **Test Comparison Fix:** Either copy the generated fields (`assertEquals(expected, actual.copy(id = expected.id, createdAt = expected.createdAt, updatedAt = expected.updatedAt))`) or use AssertJ's `assertThat(actual).usingRecursiveComparison().ignoringFields("id", "createdAt", "updatedAt").isEqualTo(expected)`.

---

### 🚨 Trap 7: `OffsetDateTime` / `ZonedDateTime` Across Different Timezones
Two `OffsetDateTime` objects representing the **exact same moment in time** in different timezones are **not** equal according to `.equals()`:

```kotlin
val berlinNoon = OffsetDateTime.parse("2026-10-21T12:00:00+02:00")
val utcTenAm   = OffsetDateTime.parse("2026-10-21T10:00:00Z")

// ❌ BREAKS! OffsetDateTime.equals() requires the timezone offset (+02:00 vs Z) to match too!
assertEquals(utcTenAm, berlinNoon)
```
**✅ How to Fix:** Normalize timestamps to `java.time.Instant` (`.toInstant()`) before comparing:
```kotlin
// ✅ Passes! Both are Instant.parse("2026-10-21T10:00:00Z")
assertEquals(utcTenAm.toInstant(), berlinNoon.toInstant())
```

---

## 6. Summary Decision Matrix

| What You Are Comparing | Safe with `assertEquals(a, b)`? | What to Use Instead if Not |
| :--- | :---: | :--- |
| `String`, `Boolean`, `Instant`, `Duration`, `UUID`, `Enum` | ✅ **Yes** | — |
| Kotlin `data class`, `data object`, `sealed interface` (without arrays) | ✅ **Yes** | — |
| `List<T>`, `Set<T>`, `Map<K, V>` of `data class`es | ✅ **Yes** | — |
| `Double` / `Float` math results | ⚠️ **Needs `delta`** | `assertEquals(expected, actual, 1e-6)` |
| `BigDecimal` (currency, dosages) | ❌ **No** (fails on scale `20.0` vs `20.00`) | `assertEquals(0, expected.compareTo(actual))` or `assertThat(actual).isEqualByComparingTo(expected)` |
| `ByteArray`, `IntArray`, `Array<T>` | ❌ **No** (checks memory address!) | `assertArrayEquals(expected, actual)` |
| Regular `class` / JPA `@Entity` without `equals()` | ❌ **No** (checks memory address!) | Convert to `data class` or use `assertThat(actual).usingRecursiveComparison().isEqualTo(expected)` |
| `OffsetDateTime` / `ZonedDateTime` across zones | ❌ **No** (fails if offsets differ) | `assertEquals(expected.toInstant(), actual.toInstant())` |
