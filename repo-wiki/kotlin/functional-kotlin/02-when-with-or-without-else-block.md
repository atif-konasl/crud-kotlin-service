## Why Does Your `when` Block Require `else`?

In your function:
```kotlin
fun calculateMedicationDosageMg(...): Int {
    ...
    return when { ... }
}
```
You promised the Kotlin compiler: **"This function will ALWAYS return an `Int`."**
And because you wrote `return when { ... }`, you are using `when` as an **Expression**.

### The Golden Rule of `when` Expressions:
> **Whenever `when` is used as an expression (after `return` or `=`), it MUST be EXHAUSTIVE — meaning it must cover 100% of all possible inputs so it never fails to produce a value.**

Now look at your branches **without** `else`:
1. `weightKg < 20`
2. `weightKg < 40`
3. `isRenalImpaired` (which is `true` only if renal impaired)

**What happens if a patient weighs `70 kg` (`weightKg = 70`) AND `isRenalImpaired = false`?**
- Branch 1 (`70 < 20`) $\rightarrow$ `false`
- Branch 2 (`70 < 40`) $\rightarrow$ `false`
- Branch 3 (`isRenalImpaired`) $\rightarrow$ `false`

Without `else -> 500`, **none of the branches would match**, and `return when { ... }` would have **no `Int` to return!**
So the Kotlin compiler forces you to add `else -> 500` to cover every remaining case (specifically: adults $\ge 40\text{ kg}$ without renal impairment).

---

## Part 3: When Do You Need `else` vs. When Can You Skip `else`?

Here is the complete cheat sheet for when Kotlin requires `else` in a `when` expression:

| Type of `when` Expression | Does It Need `else`? | Why? |
| :--- | :--- | :--- |
| **`when` without `(subject)`** (`when { cond1 -> ... }`) | ✅ **ALWAYS needs `else`** | Arbitrary boolean conditions (`weightKg < 20`, `isRenalImpaired`), so the compiler needs `else` as the fallback when all conditions are `false`. |
| **`when (x)` on `Int`, `String`, `Long`, `Double`** | ✅ **ALWAYS needs `else`** | There are infinite possible `Int`s or `String`s, so you can't list them all without `else`. |
| **`when (x)` on a `Boolean`** | ❌ **NO `else` needed** *(if you cover `true` and `false`)* | A `Boolean` only has 2 possible values (`true` and `false`). |
| **`when (x)` on an `enum class`** | ❌ **NO `else` needed** *(if you cover all enum values)* | The compiler knows every enum entry at compile time. |
| **`when (x)` on a `sealed interface` / `sealed class`** | ❌ **NO `else` needed** *(if you cover all subclasses)* | **This is why Functional Kotlin loves `sealed interface`!** The compiler knows every possible subtype, so you don't need `else`, and if someone adds a new subtype later, the compiler immediately alerts you! |

### Quick Example of `when` WITHOUT `else` (Using `sealed interface`)
```kotlin
sealed interface TokenState {
    data class Valid(val userId: String) : TokenState
    data object Expired : TokenState
}

// Look: NO `else` needed, because the compiler knows `TokenState` ONLY has `Valid` and `Expired`!
fun statusCode(state: TokenState): Int = when (state) {
    is TokenState.Valid -> 200
    is TokenState.Expired -> 401
}
```