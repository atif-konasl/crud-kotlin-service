**`coerceIn(min, max)`** (also called **"clamping"**) forces a number to stay inside the `[min, max]` boundaries:

1. **If the number is TOO SMALL (`< min`)** $\rightarrow$ it bumps it up to **`min`**.
2. **If the number is TOO BIG (`> max`)** $\rightarrow$ it caps it down to **`max`**.
3. **If the number is ALREADY IN RANGE (`min..max`)** $\rightarrow$ it keeps the **original number unchanged**.

---

### Concrete Example: `x.coerceIn(100L, 10_000L)`

Imagine you are calculating a retry delay in milliseconds, and your rule is:
*"Never wait less than `100ms`, and never wait more than `10,000ms` (10 seconds)."*

| Input `x` | What `x.coerceIn(100L, 10_000L)` Does | Returned Result |
| :--- | :--- | :--- |
| **`25L`** *(too small!)* | Below `100L`, so it gets bumped up to `100L` | **`100L`** |
| **`100L`** *(on the min boundary)* | Inside `[100, 10_000]` | **`100L`** |
| **`2_500L`** *(in the middle)* | Inside `[100, 10_000]` | **`2_500L`** |
| **`10_000L`** *(on the max boundary)* | Inside `[100, 10_000]` | **`10_000L`** |
| **`50_000L`** *(too big!)* | Above `10_000L`, so it gets capped at `10_000L` | **`10_000L`** |

---

### What Imperative Code It Replaces

Without `coerceIn`, people write messy `if / else if` chains or nested `maxOf(min, minOf(max, x))`:

```kotlin
// ❌ Imperative way (6 lines)
val clampedDelay = if (rawDelay < 100L) {
    100L
} else if (rawDelay > 10_000L) {
    10_000L
} else {
    rawDelay
}

// ✅ Functional Kotlin way (1 line!)
val clampedDelay = rawDelay.coerceIn(100L, 10_000L)
// (Or using a range: rawDelay.coerceIn(100L..10_000L))
```

---

### Bonus: Its Two One-Sided Siblings (`coerceAtLeast` & `coerceAtMost`)

Sometimes you only have a **minimum** OR only a **maximum** boundary:

1. **`x.coerceAtLeast(0)`** $\rightarrow$ *"Must be **at least `0`**"* (turns negative numbers into `0`):
   ```kotlin
   (-5).coerceAtLeast(0) // -> 0
   (12).coerceAtLeast(0) // -> 12
   ```
2. **`x.coerceAtMost(100)`** $\rightarrow$ *"Must be **at most `100`**"* (caps anything over `100` down to `100`):
   ```kotlin
   (150).coerceAtMost(100) // -> 100
   (80).coerceAtMost(100)  // -> 80
   ```

*(And bonus fact: `coerceIn` works on **`Instant`** and **`Duration`** too, because they implement `Comparable`! E.g., `timeout.coerceIn(Duration.ofMillis(100), Duration.ofSeconds(10))`.)*