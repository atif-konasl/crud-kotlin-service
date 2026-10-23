# Singletons in Kotlin (`object` & `data object`) and JVM Internals

> **Plain-English Definition:** A **Singleton** is a class that is allowed to have **only ONE instance in memory** for the entire lifetime of your running application. You cannot create a second copy of it.

---

## Table of Contents
1. [The Intuition: Cookie Cutter (`class`) vs. The Moon (`object`)](#1-the-intuition-cookie-cutter-class-vs-the-moon-object)
2. [What Happens in JVM Memory (`==` vs. `===`)](#2-what-happens-in-jvm-memory--vs-)
3. [Under the Hood: How Kotlin Compiles `object` to JVM Bytecode](#3-under-the-hood-how-kotlin-compiles-object-to-jvm-bytecode)
4. [Why `sealed interface` States With No Fields Should Be Singletons](#4-why-sealed-interface-states-with-no-fields-should-be-singletons)
5. [The 3 Flavors of Singletons in Kotlin (`object`, `data object`, `companion object`)](#5-the-3-flavors-of-singletons-in-kotlin-object-data-object-companion-object)
6. [Interview Classic: Kotlin `object` Singleton vs. Spring `@Service` Singleton](#6-interview-classic-kotlin-object-singleton-vs-spring-service-singleton)

---

## 1. The Intuition: Cookie Cutter (`class`) vs. The Moon (`object`)

To understand what a **Singleton** is, compare a normal **`class`** with an **`object`**:

- **A `class` (or `data class`) is a Cookie Cutter (a Blueprint):**
  Every time you call `AlertChannel.Slack("#ward-1")` or `AlertChannel.Slack("#icu")`, the JVM stamps out a **brand-new object** in memory. You can have 5, 100, or 1,000,000 `Slack` objects alive in RAM at the same time.
- **A Singleton (`object` or `data object`) is like Earth's Moon:**
  There is **only ONE of it**. There is no cookie cutter and no constructor `()` for callers to invoke. Every single place in your code that refers to `AlertChannel.AuditLogOnly` is pointing to that **one exact same instance** in memory.

```kotlin
sealed interface AlertChannel {
    // 1. `data class` = Blueprint (can create many instances with parentheses `(...)`)
    data class Slack(val channelName: String) : AlertChannel

    // 2. `data object` = Singleton (ONLY ONE instance exists! No parentheses `()`)
    data object AuditLogOnly : AlertChannel
}
```

---

## 2. What Happens in JVM Memory (`==` vs. `===`)

In Kotlin:
- **`==` (Structural Equality):** Checks if two objects have the *same contents* (calls `.equals()`).
- **`===` (Referential Equality):** Checks if two variables point to the **exact same memory address** on the JVM heap.

Look at the difference in JVM heap memory between a `data class` and a Singleton `data object`:

```mermaid
flowchart LR
    subgraph DataClass["data class Slack (Multiple Heap Allocations)"]
        direction LR
        V1["val s1 = Slack('#icu')"] --> H1["Heap Address 0x1001\nSlack('#icu')"]
        V2["val s2 = Slack('#icu')"] --> H2["Heap Address 0x1002\nSlack('#icu')"]
    end

    subgraph Singleton["data object AuditLogOnly (Singleton — 1 Heap Allocation Ever)"]
        direction LR
        V3["val a1 = AuditLogOnly"] --> H3["Heap Address 0x9000\nAuditLogOnly (THE ONLY ONE)"]
        V4["val a2 = AuditLogOnly"] --> H3
    end
```

```kotlin
// With a `data class`, calling the constructor twice allocates TWO separate objects in RAM:
val s1 = AlertChannel.Slack("#icu") // Allocates at memory address 0x1001
val s2 = AlertChannel.Slack("#icu") // Allocates at memory address 0x1002

println(s1 == s2)  // true  (same contents: "#icu")
println(s1 === s2) // false (two DIFFERENT objects in memory!)

// With a Singleton (`data object`), NO new object is allocated!
val a1 = AlertChannel.AuditLogOnly // Points to memory address 0x9000
val a2 = AlertChannel.AuditLogOnly // Points to the EXACT SAME address 0x9000

println(a1 == a2)  // true
println(a1 === a2) // true! (They are literally the same single object in RAM)
```

---

## 3. Under the Hood: How Kotlin Compiles `object` to JVM Bytecode

In Java, developers used to write 15 lines of boilerplate to create a Singleton (making the constructor `private` and storing a single `public static final INSTANCE`).

In Kotlin, when you write:
```kotlin
data object AuditLogOnly : AlertChannel
```

the Kotlin compiler automatically generates this exact Java bytecode under the hood:

```java
public final class AuditLogOnly implements AlertChannel {
    // 1. The ONE and ONLY instance, created once when the class loads
    public static final AuditLogOnly INSTANCE = new AuditLogOnly();

    // 2. PRIVATE constructor — nobody outside can ever call `new AuditLogOnly()`!
    private AuditLogOnly() {
    }

    @Override
    public String toString() {
        return "AuditLogOnly";
    }
}
```

### Why Is It 100% Thread-Safe Without Locks?
Because `INSTANCE` is a `static final` field initialized in the JVM class initializer (`<clinit>`), the **JVM Specification guarantees** that the class loader initializes `INSTANCE` **atomically and exactly once** before any thread can use the class.

---

## 4. Why `sealed interface` States With No Fields Should Be Singletons

Suppose you are modeling the result of checking a JWT token's expiration:

```kotlin
sealed interface TokenExpirationStatus {
    data class Active(val expiresAt: Instant, val remainingTtl: Duration) : TokenExpirationStatus
    data class Expired(val expiredAt: Instant, val expiredAgo: Duration) : TokenExpirationStatus
    data object MissingExpirationClaim : TokenExpirationStatus
}
```

Ask yourself:
- If 10,000 requests come in without an `exp` claim, does `MissingExpirationClaim` carry any request-specific data? **No!**
- If it were a class, your server would allocate 10,000 identical objects on the heap just to garbage-collect them milliseconds later.
- Because `MissingExpirationClaim` is a **Singleton (`data object`)**, all 10,000 requests return a reference to the **exact same single object (`0x9000`)** with **zero heap allocation and zero garbage collection overhead**!

---

## 5. The 3 Flavors of Singletons in Kotlin (`object`, `data object`, `companion object`)

| Kotlin Keyword | What It Is | When to Use It |
| :--- | :--- | :--- |
| **`data object Foo`** | A Singleton with auto-generated `toString()`, `equals()`, and `hashCode()`. | **Inside `sealed interface` / `sealed class`** for branches that have no properties (e.g., `data object AuditLogOnly`, `data object Draft`). |
| **`object Foo`** | A standalone Singleton namespace. | **Stateless utilities, constants, or no-op implementations** (e.g., `Tracer.NOOP`, `Clock.System`, or custom serializer objects). |
| **`companion object`** | A Singleton attached inside a regular `class` (replaces Java's `static` methods/constants). | **Factory methods and constants** belonging to a class (e.g., `ResourceId.from(rawString)` or `Logger` instances). |

> [!WARNING]
> **Golden Rule of Functional Kotlin Singletons:**
> Never put **mutable state (`var` or `mutableListOf`)** inside an `object` or `data object`! Because the entire application and all threads share that one single instance, mutating a `var` inside a singleton causes global side effects and race conditions across requests.

---

## 6. Interview Classic: Kotlin `object` Singleton vs. Spring `@Service` Singleton

In a Spring Boot + Kotlin interview, Lead Engineers sometimes ask:
> *"Wait—in Spring Boot, [`ResourceApplicationService`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/application/service/ResourceApplicationService.kt#L33) is also called a 'singleton bean.' Why is it a normal `class` with `@Service` instead of a Kotlin `object`?"*

Here is the exact distinction:

| Feature | Kotlin Language Singleton (`object` / `data object`) | Spring IoC Singleton (`@Service class ...`) |
| :--- | :--- | :--- |
| **Who creates the single instance?** | The **JVM ClassLoader** (via `static final INSTANCE`). | The **Spring `ApplicationContext`** container at startup. |
| **Can it take constructor dependencies (DI)?** | ❌ **No!** An `object` cannot have constructor parameters (`object Foo(val repo: Repo)` is illegal). | ✅ **Yes!** Spring injects `ResourceRepositoryPort`, `ExternalClientPort`, `Tracer`, etc. into the constructor. |
| **Can you create a second instance in a unit test?** | ❌ **No**—there is only 1 instance per JVM process. | ✅ **Yes!** Because it's a normal Kotlin `class`, each JUnit test can call `ResourceApplicationService(mockRepo, mockClient)` to create a fresh, isolated instance! |
