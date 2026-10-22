A **Leeway Boundary Check** (also called **Clock Skew Tolerance** in the JWT specification, RFC 7519 Section 4.1.4) combines two things that Senior/Lead interviewers love to test when comparing timestamps:

1. **Leeway (Grace Period):** Giving a token a few extra seconds (e.g., 30 seconds) past its official `exp` time to account for slight clock drift between different servers.
2. **Boundary Check (`<` vs. `<=`):** Deciding what happens at the **exact millisecond/second** where `now` equals the expiration deadline.

---

### 1. Why Does "Leeway" Exist?
Imagine **Auth Server A** issues a token, and **API Server B** validates it:
- Server A's clock is at `12:00:00`.
- Server B's clock is slightly fast by 3 seconds (`12:00:03`) due to network time drift (clock skew).
- Without **leeway**, a token that just expired 1 second ago according to Server B might actually still be valid on Server A.
- Adding a **leeway** (e.g., `Duration.ofSeconds(30)`) pushes the effective expiration deadline out by 30 seconds:
  $$\text{Effective Expiry} = \text{expiry} + \text{leeway}$$

---

### 2. What is the "Boundary Check"?
The "boundary" is the exact instant when `now == effectiveExpiry`.

According to **RFC 7519 (JWT Spec)**:
> *"The processing of the `exp` claim requires that the current date/time **MUST be before** the expiration date/time listed in the `exp` claim."*

Notice the words **"MUST be before"** (`<`), NOT *"on or before"* (`<=`).
That means:
- If `effectiveExpiry` is `12:05:30`:
    - At `now = 12:05:29` $\rightarrow$ **Valid** (`now < effectiveExpiry`)
    - At `now = 12:05:30` (**the exact boundary**) $\rightarrow$ **Expired!** (`now == effectiveExpiry`)
    - At `now = 12:05:31` $\rightarrow$ **Expired!** (`now > effectiveExpiry`)

---

### 3. Visual Timeline Example
Suppose:
- Token `expiry` = `12:00:00`
- `leeway` = `30 seconds`
- Therefore, `effectiveExpiry` = `12:00:30`

```text
11:59:50          12:00:00 (exp)          12:00:15              12:00:30 (exp + leeway)     12:00:31
---|-------------------|---------------------|-------------------------|-----------------------|--->
   ✅ VALID            ✅ VALID (in leeway)  ✅ VALID (in leeway)      ❌ EXPIRED (Boundary!)  ❌ EXPIRED
```

---

### 4. How to Write It in Clean Functional Kotlin

There are two equivalent ways to write the leeway boundary check with `java.time.Instant`:

#### Way 1: Using `isBefore` (Matches RFC wording directly)
```kotlin
fun isTokenExpired(
    expiry: Instant,
    now: Instant = Instant.now(),
    leeway: Duration = Duration.ZERO
): Boolean {
    val effectiveExpiry = expiry.plus(leeway)
    // Valid only when `now` is strictly before `effectiveExpiry`.
    // So at the boundary (now == effectiveExpiry), isBefore() is false -> returns true (Expired!)
    return !now.isBefore(effectiveExpiry)
}
```

#### Way 2: Using Kotlin Comparison Operators (`>=`)
Because `Instant` implements `Comparable<Instant>`, Kotlin lets you use `>=` directly:
```kotlin
fun isTokenExpired(
    expiry: Instant,
    now: Instant = Instant.now(),
    leeway: Duration = Duration.ZERO
): Boolean =
    now >= expiry.plus(leeway)
```
*(Both `!now.isBefore(expiry.plus(leeway))` and `now >= expiry.plus(leeway)` do the exact same thing!)*

---

### 5. The 3 Unit Tests That Prove You Know Boundary Checks
When you write unit tests during live pairing, testing the **exact boundary** (`now == expiry + leeway`) immediately signals Senior testing discipline:

```kotlin
val expiry = Instant.parse("2026-10-21T12:00:00Z")
val leeway = Duration.ofSeconds(30)

// 1. Just before boundary (12:00:29) -> Still Valid (false)
assertFalse(isTokenExpired(expiry, now = Instant.parse("2026-10-21T12:00:29Z"), leeway = leeway))

// 2. Exact boundary (12:00:30) -> Expired! (true)
assertTrue(isTokenExpired(expiry, now = Instant.parse("2026-10-21T12:00:30Z"), leeway = leeway))

// 3. Past boundary (12:00:31) -> Expired! (true)
assertTrue(isTokenExpired(expiry, now = Instant.parse("2026-10-21T12:00:31Z"), leeway = leeway))
```