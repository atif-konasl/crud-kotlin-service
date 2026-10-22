Great observation! In Kotlin, `let`, `takeIf`, `none`, `map`, and `filter` are all **regular functions that take another function as a parameter**.

The only difference between `{ ... }` and `(...)` is **how you pass that function**:

1. **Curly braces `{ ... }` = You are writing a brand-new mini-function (a Lambda) on the spot.**
2. **Parentheses `(...)` = You are pointing to an existing function by name (using `::`).**

---

### 1. Why `{ ... }` Has No Parentheses (Kotlin's "Trailing Lambda" Rule)

In Kotlin, when the **last parameter** of a function is a lambda `{ ... }`, Kotlin lets you move the `{ ... }` **outside** the parentheses—and if there are no other parameters, you drop the `()` completely!

All three lines below are **100% identical** to the Kotlin compiler:

```kotlin
// 1. The full, explicit way (parentheses + curly braces inside):
token.let({ str -> BearerToken(str) })

// 2. Moving curly braces outside () and dropping empty ():
token.let { str -> BearerToken(str) }

// 3. Using default `it` name inside {}:
token.let { BearerToken(it) }
```
Because `#3` is cleanest when writing custom logic, Kotlin developers almost always drop the `()` when using `{ ... }`.

---

### 2. Why `let(::BearerToken)` Uses Parentheses `()`

When you write `::BearerToken` (or `Char::isWhitespace`), you are **NOT writing curly braces `{ ... }`**. You are passing a **Function Reference** (a pointer to an existing function or constructor) as a normal argument.

Because there are **no curly braces `{}`**, Kotlin requires normal function-call parentheses `()`:

```kotlin
// Passing an existing constructor/function reference -> MUST use ()
?.let(::BearerToken)
it.none(Char::isWhitespace)

// Passing a lambda block -> Uses {} instead of ()
?.let { BearerToken(it) }
it.none { ch -> ch.isWhitespace() }
```

---

### 3. When Do You Use `::` inside `()` vs. `{ ... }`?

Look at Step 5 and Step 6 from your `toBearerTokenOrNull` code—it actually uses **both**!

```kotlin
?.takeIf { it.startsWith(BEARER_PREFIX, ignoreCase = true) } // Uses { ... }
?.takeIf { it.isNotEmpty() && it.none(Char::isWhitespace) }  // Uses BOTH!
?.let(::BearerToken)                                         // Uses (::...)
```

Here is the simple rule for choosing between them:

| Situation | Which Syntax to Use | Example | Why |
| :--- | :--- | :--- | :--- |
| **You are just calling 1 existing function/constructor that takes `it` as its only argument** | **`(::FunctionName)`** | `.let(::BearerToken)`<br>`.none(Char::isWhitespace)`<br>`.map(String::trim)` | `BearerToken(it)` and `it.isWhitespace()` only take `it` and nothing else, so `::` is shorter and cleaner. |
| **You need to pass extra arguments, combine conditions (`&&`), or negate (`!`)** | **`{ ... }`** | `.takeIf { it.startsWith(PREFIX, ignoreCase = true) }`<br>`.takeIf { it.isNotEmpty() && ... }` | `::` cannot pass extra arguments like `PREFIX` or `ignoreCase = true`, and cannot combine two checks with `&&`. So you write a `{ ... }` block! |

---

### 💡 Interview Reassurance
During live coding, **writing `{ BearerToken(it) }` and `{ it.isWhitespace() }` with curly braces `{}` is 100% valid and idiomatic too!**
In fact, IntelliJ/Cursor will even show a tiny lightbulb hint if a `{ ... }` block can be shortened to `(::...)` with `Opt + Enter` ("Convert lambda to reference"). So you never have to stress about memorizing when to use `::`—you can always write `{ ... }` first!