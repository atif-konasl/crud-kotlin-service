`java.time.Instant` represents a **single, exact point in time on the universal timeline (UTC)**—independent of any city, country, or timezone.

Under the hood, an `Instant` is simply a wrapper around two numbers:
1. **`epochSecond` (`Long`)**: Seconds since `1970-01-01T00:00:00Z` (Unix Epoch).
2. **`nano` (`Int`)**: Nanoseconds within that second (`0` to `999,999,999`).

---

### 1. Why Backend Engineers Use `Instant` for Almost Everything

Imagine a nurse in **Berlin (`+02:00`)** records a voice note at `14:00` local time, and a server in **Dublin (`+00:00` UTC)** checks if the user's JWT token created at `12:00 UTC` has expired.

- If you use **`LocalDateTime`**, it just stores `"2026-10-21 14:00"` with **no timezone**. You have no idea *whose* `14:00` it is (Berlin? Tokyo? UTC?), so comparing two `LocalDateTime` objects from different sources is a massive bug waiting to happen.
- If you use a raw **`Long`**, you don't know by looking at the type whether `1729505000` is in **seconds** (like JWT `exp`) or **milliseconds** (like `System.currentTimeMillis()`).
- If you use **`java.util.Date`**, it is **mutable** (`date.setTime(...)` can silently corrupt your state!).

**`Instant` solves all three problems:**
1. **Always UTC / Universal:** Two `Instant`s can *always* be safely compared (`now >= expiry`), no matter where the server or user is located.
2. **Unit-Safe:** You explicitly construct it with `Instant.ofEpochSecond(...)` or `Instant.ofEpochMilli(...)`, so you never accidentally compare seconds with milliseconds.
3. **100% Immutable:** Every operation like `instant.plusSeconds(30)` returns a **brand-new `Instant`** without mutating the original (which matches Functional Kotlin!).

---

### 2. When to Use `Instant` vs. Other Date/Time Types

| Type | What It Represents | When to Use It |
| :--- | :--- | :--- |
| **`Instant`** | Exact machine timestamp on the UTC timeline (`2026-10-21T14:07:27Z`) | **95% of backend work:** JWT `exp`/`iat`, database `created_at` / `updated_at`, event timestamps, rate limiting, cache TTLs, comparing "which happened first". |
| **`Duration`** | Amount of machine time (`5 minutes`, `30 seconds`, `500 ms`) | Adding/subtracting from an `Instant` (`expiry.plus(Duration.ofSeconds(30))`) or measuring gap between two `Instant`s (`Duration.between(start, end)`). |
| **`ZonedDateTime`** | `Instant` + a human timezone (`2026-10-21T16:07:27+02:00[Europe/Berlin]`) | Only when you need **human calendar rules** in a specific location (e.g., *"Send a notification at 8:00 AM Berlin time, accounting for Daylight Saving Time"*). |
| **`LocalDate`** | Just a calendar date (`2026-10-21`) with no time or zone | Birthdays, shift dates, billing dates. |
| **`LocalDateTime`** | Date + wall-clock time (`2026-10-21T16:07`) with **no timezone** | Almost **never** use this for timestamps or comparisons! |

---

### 3. The 6 `Instant` Operations You'll Use in Live Coding

```kotlin
import java.time.Duration
import java.time.Instant

// 1. Get current UTC timestamp
val now: Instant = Instant.now()

// 2. Create from JWT `exp` (which is in epoch SECONDS)
val fromSeconds: Instant = Instant.ofEpochSecond(1761055200L)

// 3. Create from epoch MILLISECONDS (e.g., JS Date.now() or System.currentTimeMillis())
val fromMillis: Instant = Instant.ofEpochMilli(1761055200000L)

// 4. Create from ISO-8601 UTC string (great for readable unit tests!)
val fromIso: Instant = Instant.parse("2026-10-21T12:00:00Z")

// 5. Convert legacy java.util.Date (from JWT libraries) to Instant
val fromLegacyDate: Instant = legacyDate.toInstant()

// 6. Compare and do math (returns a new Instant / Duration)
val isExpired: Boolean = now >= fromIso
val withGracePeriod: Instant = fromIso.plus(Duration.ofSeconds(30))
val timeLeft: Duration = Duration.between(now, fromIso)
```