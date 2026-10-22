In Kotlin, **function parameters are automatically read-only (`val`) by default**, and Kotlin actually **does not allow** you to write `val` or `var` inside a `fun` parameter list.

If you tried to write `val now: Instant` inside `fun isExpiredAt(...)`, the Kotlin compiler would give you a syntax error:
> ❌ `'val' on function parameter is not allowed`

---

### Why People Confuse This: `fun` Parameters vs. `class` Constructor Parameters

The reason you see `val` in parentheses in some places and not others comes down to **functions (`fun`)** vs. **classes (`class` / `data class`)**:

#### 1. Inside a Function (`fun`) $\rightarrow$ NEVER write `val` or `var`
```kotlin
// ✅ Correct: parameters in `fun` are ALWAYS read-only (val) automatically
fun Instant?.isExpiredAt(
    now: Instant = Instant.now(),
    leeway: Duration = Duration.ZERO,
): Boolean
```
- You cannot reassign `now = ...` inside the function body because Kotlin already treats every function parameter as an immutable `val`.

#### 2. Inside a Class Constructor (`class` / `data class`) $\rightarrow$ DO write `val`
```kotlin
// ✅ Correct: in a class header, `val` creates a property (field) on the class
data class JwtExpiryEvaluator(
    val refreshThreshold: Duration = Duration.ofMinutes(5),
    val clockSkewLeeway: Duration = Duration.ZERO,
)
```
- In a `class` or `data class` header, writing `val` tells Kotlin: *"Don't just pass this parameter into the constructor—also save it as an immutable property (`this.refreshThreshold`) on the class so methods can use it later."*

---

### Summary Rule of Thumb
- **`fun myFunction(x: Int)`** $\rightarrow$ **No `val`** (already `val` automatically).
- **`class MyClass(val x: Int)`** $\rightarrow$ **Use `val`** (turns the constructor parameter into a class property).
- **Inside `{ ... }` function body** $\rightarrow$ **Use `val`** when declaring a new local variable (`val effectiveExpiry = ...`).