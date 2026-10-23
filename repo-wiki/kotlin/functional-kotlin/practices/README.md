# Functional Kotlin Practice Lab (with Koty)

Hey there! I'm **Koty**, your Functional Kotlin coach. Welcome to your hands-on practice lab in [`repo-wiki/kotlin/functional-kotlin`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/kotlin/functional-kotlin).

The best way to internalize **Functional Kotlin**—and break free from the "Java-in-Kotlin" imperative mindset—is through **test-driven practice problems**. Every module in this folder gives you:
1. **A realistic domain problem** (often paired with an imperative/mutable anti-pattern to refactor, including real patterns from [`Resource.kt`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/domain/model/Resource.kt) and [`ResourceApplicationService.kt`](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/src/main/kotlin/com/example/demo/application/service/ResourceApplicationService.kt)).
2. **Concrete JUnit 5 Functional Test Cases** that define the exact behavior, edge cases, and purity guarantees your code must satisfy.
3. **Koty's Constraints & Hints** (e.g., *"Zero `var`, zero `for` loops, zero exceptions for expected domain failures"*).
4. **Collapsible Reference Solutions** (`<details>`) so you can code the solution yourself first before comparing with Koty's idiomatic answer.

---

## Curriculum Overview

```mermaid
flowchart LR
    M1["Module 01\nPure Functions, Time & Expressions\n(Problems 1–4)"] --> M2["Module 02\nSealed ADTs & Railway Error Handling\n(Problems 5–8)"]
    M2 --> M3["Module 03\nDeclarative Collection Pipelines\n(Problems 9–13)"]
    M3 --> M4["Module 04\nLive Pairing Katas: JWT, Time & Coroutines\n(Problems 14–18)"]
```

| Module | Topics Covered | Practice Problems | Link |
| :--- | :--- | :---: | :--- |
| **00. What Does "Functional Kotlin" Actually Mean?** | Plain-English breakdown of **Pure Functions** (why `Instant.now()` inside a body breaks boundary unit tests), **Expressions vs. `var` buckets**, **Immutability (`copy()`)**, **Honest Return Types (`sealed interface` vs `throw`)**, and **Declarative Pipelines**. | Foundational Guide | [00-what-does-functional-mean.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/kotlin/functional-kotlin/00-what-does-functional-mean.md) |
| **01. Pure Functions, Deterministic Time & Expressions** | Eliminating hidden `Instant.now()` side effects, single-expression functions (`=`), null-safe chains (`takeIf`, `let`), and `@JvmInline value class` smart constructors. | Problems 1–4 | [01-pure-functions-and-expressions-problems.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/kotlin/functional-kotlin/practices/01-pure-functions-and-expressions-problems.md) |
| **02. Sealed Hierarchies & Railway-Oriented Programming** | Modeling domain outcomes with `sealed interface`, exhaustive `when` without `else`, `kotlin.Result` (`runCatching`, `map`, `fold`), and accumulating validation errors without `mutableListOf`. | Problems 5–8 | [02-sealed-hierarchies-and-railway-error-handling-problems.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/kotlin/functional-kotlin/practices/02-sealed-hierarchies-and-railway-error-handling-problems.md) |
| **03. Declarative Collection Pipelines & Sequences** | Replacing `for` loops and mutable accumulators with `partition`, `groupBy`, `associateBy`, `fold`, `zipWithNext`, `mapNotNull`, and lazy `asSequence()`. | Problems 9–13 | [03-declarative-collections-and-sequences-problems.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/kotlin/functional-kotlin/practices/03-declarative-collections-and-sequences-problems.md) |
| **04. Real-World Service, JWT & Coroutine Katas** | Full 25-minute pairing simulations: Spring `Jwt` expiration & clock-skew evaluator, multi-tenant RBAC claim parser, immutable sliding-window deduplicator, concurrent coroutine batch partitioning, and raw Base64URL JWT + multi-format timestamp normalization. | Problems 14–18 | [04-real-world-service-and-jwt-katas.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/kotlin/functional-kotlin/practices/04-real-world-service-and-jwt-katas.md) |
| **05. Expressions Instead of Mutable `var` Buckets** | Dedicated drills for Pillar 2: fixing the Forgotten Branch bug, eliminating nullable `var x: T? = null` + `!!` buckets, replacing multi-`var` parallel buckets with a single `when` expression, `coerceIn` expression chains, and loop accumulator replacements. | 5 Dedicated Drills | [05-expressions-instead-of-var-buckets-problems.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/kotlin/functional-kotlin/practices/05-expressions-instead-of-var-buckets-problems.md) |

---

## Koty's 5 Golden Rules for Every Problem

Before you write a single line of code, check your solution against these 5 rules (distilled from [01-functional-kotlin-mastery.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/01-functional-kotlin-mastery.md) and [planner_from_gemini4_argon.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/planner_from_gemini4_argon.md)):

1. **Zero `var`:** Every variable binding must be an immutable `val`.
2. **Zero `mutableListOf` / `mutableMapOf` / `for` loops:** Use declarative collection combinators (`map`, `filter`, `partition`, `fold`, `associateBy`, `listOfNotNull`, `zipWithNext`).
3. **Pure & Deterministic Time:** Never call `Instant.now()`, `Date()`, or `System.currentTimeMillis()` hidden inside a function body. Always pass `now: Instant = Instant.now()` (or inject `clock: Clock = Clock.systemUTC()`) so every time boundary (`now == expiry`) is 100% deterministic in tests.
4. **Exceptions Are Only for Bugs/Infrastructure:** Never throw exceptions for expected domain outcomes (expired tokens, invalid input, illegal state transitions). Return a `sealed interface` or `Result<T>`.
5. **Expression-Oriented Body (`=`):** Prefer single-expression functions (`fun foo(): Bar = ...`) with exhaustive `when` branches and no catch-all `else` branch on sealed types.

---

## Live Pairing Habits to Rehearse While Solving Each Problem

As you solve Problems 1–18, practice the exact physical and verbal pairing protocol from [planner_from_gemini4_argon.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/planner_from_gemini4_argon.md):

- **Write Core Logic by Hand, Use Cursor Only for Repetitive Test Cases:** Never prompt AI for `sealed interface` design, `java.time.Instant` math, or 5–10 line functional pipelines. Write the implementation and the 1st unit test by hand; only use AI to generate the remaining boundary test cases (`now == expiry`, `null` claim, malformed token).
- **Use `Cmd+B` & `Ctrl+Space` Instead of AI for API Lookup:** Inspect types (`Jwt`, `Instant`, `Duration`) directly via the compiler in 2 seconds.
- **Speak the "Mirror & Confirm" Bridge Out Loud Before Typing:**
  - *"I'll pass `now: Instant = Instant.now()` as a default parameter here so the function stays pure and we can test exact boundary timestamps in our unit test without mocking static time."*
  - *"I'll model the outcomes as a `sealed interface` and use an exhaustive `when` without an `else` branch so the compiler forces every state to be handled."*

---

## How to Run Your Solutions Locally

1. Create a scratch test file under `src/test/kotlin/com/example/demo/functional/` (for example, `FunctionalPracticeTest.kt`).
2. Copy the **Starter Code** and **JUnit 5 Test Cases** from any problem into that file.
3. Turn **OFF** AI autocomplete so you build real standard-library muscle memory (`Cmd+B` to inspect types, `Ctrl+Space` for completion).
4. Run the test suite and linter from your terminal:
   ```bash
   ./gradlew test --tests "com.example.demo.functional.*" && ./gradlew ktlintCheck
   ```
