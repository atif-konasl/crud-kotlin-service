# `java.time` vs. `kotlin.time`: `Instant` & `Duration` Deep Dive

When writing Kotlin on the JVM (especially in a Spring Boot 3.5 + Kotlin 2.2 service like this repository), you will encounter **two** sets of `Instant` and `Duration` types:
- **`java.time.Instant`** and **`java.time.Duration`** (JDK 8+ Standard Library)
- **`kotlin.time.Instant`** and **`kotlin.time.Duration`** (Kotlin Standard Library)

Understanding why both exist, how they differ in memory and syntax, and how to bridge them cleanly is a high-signal topic in a Senior Kotlin interview.

---

## 1. Why `java.time` Was Used in Problem 1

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

There are **3 practical reasons** why `java.time` is the default in a Spring Boot JVM service:

1. **Zero-Friction Compatibility with Spring, JPA, and Jackson:**
   - Your domain model [`Resource.kt`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/domain/model/Resource.kt#L4), JPA entity [`ResourceJpaEntity.kt`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/infrastructure/adapter/out/persistence/ResourceJpaEntity.kt#L6), Jackson JSON serializer, and Spring Security's `Jwt.expiresAt` all return **`java.time.Instant`** natively.
2. **`java.time.Instant.plus(...)` Only Accepts `java.time.Duration`:**
   - Calling `expiry.plus(leeway)` on a `java.time.Instant` expects a `java.time.temporal.TemporalAmount` (such as `java.time.Duration`). Passing a `kotlin.time.Duration` directly to `java.time.Instant.plus(...)` will not compile without converting it first.
3. **`kotlin.time.Instant` Still Requires `@OptIn(ExperimentalTime::class)` in Kotlin 2.2:**
   - **`kotlin.time.Duration`** (`30.seconds`, `5.minutes`) has been **100% stable** since Kotlin 1.6.
   - **`kotlin.time.Instant`** and **`kotlin.time.Clock`**, however, were recently moved into the Kotlin standard library in Kotlin 2.1/2.2 (migrated from `kotlinx-datetime` for Kotlin Multiplatform) and still require `@OptIn(kotlin.time.ExperimentalTime::class)`.

---

## 2. How the Same Code Looks with Pure `kotlin.time`

If a codebase targets **Kotlin Multiplatform (KMP)** (sharing domain logic across Android, iOS, and backend—very common in modern Kotlin teams) or enables `@OptIn(ExperimentalTime::class)`, **`kotlin.time.Instant` + `kotlin.time.Duration`** is even cleaner because it supports **`+`**, **`-`**, and **`>=`** operators directly:

```kotlin
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
fun Instant?.isExpiredAt(
    now: Instant = Clock.System.now(),
    leeway: Duration = 0.seconds, // @JvmInline value class -> zero heap allocation!
): Boolean =
    this
        ?.let { expiry -> now >= expiry + leeway } // Native `+` and `>=` operators!
        ?: true
```

### Side-by-Side Syntax & JVM Comparison

| Feature | `java.time` (`Instant` + `Duration`) | `kotlin.time` (`Instant` + `Duration`) |
| :--- | :--- | :--- |
| **Creating a Duration** | `Duration.ofSeconds(30)` / `Duration.ofMinutes(5)` | `30.seconds` / `5.minutes` / `500.milliseconds` |
| **Zero Duration** | `Duration.ZERO` | `Duration.ZERO` or `0.seconds` |
| **Adding Duration to Instant** | `expiry.plus(leeway)` | `expiry + leeway` |
| **Subtracting Two Instants** | `Duration.between(start, end)` | `end - start` (returns `kotlin.time.Duration`!) |
| **Comparing Two Instants** | `!now.isBefore(expiry)` or `now >= expiry` | `now >= expiry` |
| **JVM Memory of `Duration`** | Regular heap object (24 bytes: `seconds: Long` + `nanos: Int`) | **`@JvmInline value class` wrapping a single primitive `Long` (0 heap overhead!)** |
| **Multiplatform (Android/iOS/JS)** | JVM-only (requires desugaring on older Android, unavailable on iOS) | 100% Multiplatform (`commonMain`) |
| **Coroutines (`delay`, `withTimeout`)** | Not accepted directly | Native (`delay(30.seconds)`, `withTimeout(500.milliseconds)`) |

---

## 3. The "Best of Both Worlds" Hybrid (Spring Boot + `kotlin.time.Duration`)

In a Spring Boot backend where Spring Security (`Jwt.expiresAt`) and PostgreSQL/JPA give you **`java.time.Instant`**, you can still enjoy **`kotlin.time.Duration`** (`30.seconds`) in your function parameters by using Kotlin's built-in bridge functions (`toJavaDuration()`, `toKotlinDuration()`, `toKotlinInstant()`, `toJavaInstant()`):

```kotlin
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

fun Instant?.isExpiredAt(
    now: Instant = Instant.now(),
    leeway: Duration = 0.seconds, // Callers pass `30.seconds` instead of `Duration.ofSeconds(30)`!
): Boolean =
    this
        ?.let { expiry -> now >= expiry.plus(leeway.toJavaDuration()) }
        ?: true
```

### All 4 Built-in Bridge Extensions (in `kotlin.time`)

```kotlin
import kotlin.time.ExperimentalTime
import kotlin.time.toJavaDuration
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinDuration
import kotlin.time.toKotlinInstant

// 1. Duration bridges (Stable since Kotlin 1.6)
val javaDur: java.time.Duration = 30.seconds.toJavaDuration()
val kotlinDur: kotlin.time.Duration = javaDur.toKotlinDuration()

// 2. Instant bridges (Kotlin 2.1+ with @OptIn(ExperimentalTime::class))
@OptIn(ExperimentalTime::class)
val kotlinInst: kotlin.time.Instant = java.time.Instant.now().toKotlinInstant()

@OptIn(ExperimentalTime::class)
val javaInst: java.time.Instant = kotlinInst.toJavaInstant()
```

---

## 4. Decision Matrix: Which Should You Use During Live Pairing?

| Scenario | Recommended Choice | Why |
| :--- | :--- | :--- |
| **Kotlin Coroutines (`delay`, `withTimeout`, `withTimeoutOrNull`)** | **`kotlin.time.Duration`** (`500.milliseconds`, `30.seconds`) | Native to `kotlinx.coroutines` (see [`04-real-world-service-and-jwt-katas.md`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/kotlin/functional-kotlin/practices/04-real-world-service-and-jwt-katas.md#L444-L553)). |
| **Extending a Spring Boot / JPA / Spring Security `Jwt` class** | **`java.time.Instant`** (+ either `java.time.Duration` or `kotlin.time.Duration.toJavaDuration()`) | Matches `Jwt.expiresAt` and JPA entities without conversion boilerplate. |
| **Pure Kotlin / Multiplatform Module** | **`kotlin.time.Instant`** (or `kotlinx.datetime.Instant`) + **`kotlin.time.Duration`** | Multiplatform-safe and lets you write `now >= expiry + 30.seconds` and `val remaining = expiry - now`. |
| **What to Say Out Loud in the Interview** | *"Since Spring Security's `Jwt.expiresAt` and our JPA entities use `java.time.Instant`, I'll keep `java.time.Instant` here—or if you prefer `kotlin.time.Duration` so callers can pass `30.seconds`, we can bridge with `.toJavaDuration()`."* | Shows deep fluency in both the JVM ecosystem and modern Kotlin stdlib! |
