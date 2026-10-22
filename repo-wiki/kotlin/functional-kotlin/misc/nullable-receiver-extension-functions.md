# Why Use a Nullable Receiver Extension Function (`Instant?.isExpiredAt`)?

When you write:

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

you are combining two signature Functional Kotlin idioms:
1. **An Extension Function** (`Instant.isExpiredAt(...)`)
2. **A Nullable Receiver** (`Instant?` with `?`)

Here is why Senior and Lead Kotlin Engineers strongly prefer this pattern.

---

## 1. Why an Extension Function Instead of a Regular Function?

In Java, `java.time.Instant` is a `final` JDK class—you cannot subclass it or add methods to it. That forces Java developers to create static utility classes (`DateUtils`, `TokenHelper`) that read **inside-out**:

```kotlin
// ❌ Java Utility Style (Reads inside-out, hard to chain)
if (DateUtils.isExpiredAt(jwt.expiresAt, now, leeway)) { ... }
```

In Functional Kotlin, an **extension function** lets you attach domain vocabulary directly onto a third-party type like `Instant`:

```kotlin
// ✅ Kotlin Extension Style (Reads left-to-right: Subject -> Verb)
if (jwt.expiresAt.isExpiredAt(now, leeway)) { ... }
```

### Benefits of the Extension Function:
- **Natural Left-to-Right Pipeline:** Data flows from left to right (`jwt` $\rightarrow$ `.expiresAt` $\rightarrow$ `.isExpiredAt(now)`), matching how humans read sentences.
- **Instant IDE Discoverability (`Ctrl+Space`):** As soon as you type `jwt.expiresAt.`, the IDE autocompletes `.isExpiredAt(...)` directly on the timestamp—you never have to remember whether the helper lives in `DateUtils`, `JwtUtils`, or `TimeValidator`.
- **Standard Library Convention:** Almost all of Kotlin's standard library (`String.isBlank()`, `List<T>.filter()`, `Result<T>.fold()`) is built using extension functions rather than static utility classes.

---

## 2. Why a *Nullable* Receiver (`Instant?`) Instead of Non-Null `Instant`?

In every major JWT library—Spring Security's `jwt.expiresAt`, Auth0's `decodedJwt.expiresAtAsInstant`, and JJWT's `claims.expiration`—the expiration timestamp is **nullable (`Instant?`)** because the `"exp"` claim in a JWT payload is optional.

Compare what happens at the call site if you define the extension on a **non-null** `Instant` vs. a **nullable** `Instant?`:

### ❌ Option A: Non-Null Receiver (`fun Instant.isExpiredAt(...)`)
If the receiver is non-null `Instant`, **every single caller** is forced to handle `null` manually with `?.` and an Elvis operator `?:`:

```kotlin
fun Instant.isExpiredAt(
    now: Instant = Instant.now(),
    leeway: Duration = Duration.ZERO,
): Boolean = !now.isBefore(this.plus(leeway))

// Call site 1: Caller has to remember `?.` and `?: true`
val expired1 = jwt.expiresAt?.isExpiredAt(now) ?: true

// 🚨 SECURITY BUG AT CALL SITE 2:
// What if a developer on the team accidentally writes `?: false`?
// Now a token with NO `exp` claim is treated as NEVER EXPIRED!
val expired2 = jwt.expiresAt?.isExpiredAt(now) ?: false
```

### ✅ Option B: Nullable Receiver (`fun Instant?.isExpiredAt(...)`)
When you put the `?` on the receiver type (`Instant?`), `this` inside the function body can be `null`:

```kotlin
fun Instant?.isExpiredAt(
    now: Instant = Instant.now(),
    leeway: Duration = Duration.ZERO,
): Boolean =
    this
        ?.let { expiry -> !now.isBefore(expiry.plus(leeway)) }
        ?: true // <-- Centralized fail-closed security policy!
```

1. **Zero Null-Check Boilerplate at Call Sites:** Callers don't even need `?.` or `?:`—they can call `.isExpiredAt(now)` directly on a nullable `Instant?`:
   ```kotlin
   // Compiles cleanly even though `jwt.expiresAt` is `Instant?`!
   val isExpired: Boolean = jwt.expiresAt.isExpiredAt(now)
   ```
2. **Fail-Closed Security in One Place:** The domain rule *"a missing `exp` claim (`null`) must fail closed and be treated as expired (`true`)"* is enforced once inside `isExpiredAt`, making it impossible for any caller to accidentally invert the fallback.

---

## 3. Built-In Kotlin Stdlib Examples of Nullable Receivers

Kotlin's own standard library uses this exact pattern whenever a `null` value has a natural, safe default behavior:

| Kotlin Stdlib Extension | Receiver Type | What It Returns When Receiver is `null` |
| :--- | :--- | :--- |
| `myString.isNullOrBlank()` | `CharSequence?` | `true` (a `null` string is considered blank) |
| `myString.isNullOrEmpty()` | `CharSequence?` | `true` |
| `myList.orEmpty()` | `List<T>?` | `emptyList()` |
| `myString.orEmpty()` | `String?` | `""` |
| `anyObject.toString()` | `Any?` | `"null"` (never throws `NullPointerException`!) |

---

## 4. When to Use `T?.ext()` vs. `T.ext()`

| Rule of Thumb | Use Nullable Receiver (`fun T?.foo()`) | Use Non-Null Receiver (`fun T.foo()`) |
| :--- | :--- | :--- |
| **Does `null` have a single, obvious domain meaning?** | ✅ **Yes** (e.g., `Instant?.isExpiredAt()` $\rightarrow$ `true` fail-closed; `String?.toBearerTokenOrNull()` $\rightarrow$ `null`) | ❌ **No** (if different callers need to handle `null` differently, keep the receiver non-null `T` so the caller uses `?.`) |
| **Is the upstream property almost always nullable?** | ✅ **Yes** (e.g., `jwt.expiresAt`, `request.getHeader("Authorization")`) | ❌ **No** (when the value is already guaranteed non-null inside your domain model) |
