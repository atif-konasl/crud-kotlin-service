# What Does `data object` Do in a `sealed interface`?

```kotlin
sealed interface AlertChannel {
    data class PagerDuty(val escalationTeam: String) : AlertChannel
    data class Slack(val channelName: String) : AlertChannel
    data object AuditLogOnly : AlertChannel
}
```

`data object` (introduced in Kotlin 1.9) is used for a `sealed interface` (or `sealed class`) branch that carries **no properties/fields**—a singleton state.

To understand why it exists, break it into two questions:
1. **Why `object` instead of `data class`?**
2. **Why `data object` instead of plain `object`?**

---

## 1. Why `object` Instead of `data class`?

Look at the 3 branches of `AlertChannel`:
- **`PagerDuty(val escalationTeam: String)`** carries a variable property (`escalationTeam`), so you can create different instances (`PagerDuty("icu-oncall")` vs. `PagerDuty("ward-b")`). That requires a **`data class`**.
- **`Slack(val channelName: String)`** also carries a property (`channelName`), so it is a **`data class`**.
- **`AuditLogOnly`** has **zero properties**! Every `AuditLogOnly` is 100% identical.

In Kotlin, you are **not allowed** to write `data class AuditLogOnly()` with empty parentheses `()` (`data class must have at least one primary constructor parameter`). Instead, making it an **`object`** makes it a **JVM Singleton**:

1. **Zero Extra Heap Allocations:** Only **1 instance** of `AuditLogOnly` ever exists in JVM memory for the entire lifetime of your application.
2. **No Parentheses `()` Needed:** You reference it directly as `AlertChannel.AuditLogOnly` (not `AlertChannel.AuditLogOnly()`).
3. **No `is` Keyword Needed in `when` Expressions:**
   ```kotlin
   fun describe(channel: AlertChannel): String =
       when (channel) {
           is AlertChannel.PagerDuty -> "Paging ${channel.escalationTeam}" // `is` required (smart-casts to access .escalationTeam)
           is AlertChannel.Slack -> "Posting to ${channel.channelName}"    // `is` required (smart-casts to access .channelName)
           AlertChannel.AuditLogOnly -> "Writing to audit log only"        // No `is` needed! It's a singleton value
       }
   ```

---

## 2. Why `data object` Instead of Plain `object`?

Before Kotlin 1.9, developers wrote plain `object AuditLogOnly : AlertChannel`.
The problem was **`toString()` in logs and JUnit test failure messages**!

A plain `object` inherits Java's default `Object.toString()`, which prints the class name + `@` + an ugly hexadecimal memory hash code:

```kotlin
// ❌ Plain `object AuditLogOnly`
println(AlertChannel.PagerDuty("icu")) // Prints: PagerDuty(escalationTeam=icu)
println(AlertChannel.AuditLogOnly)     // Prints: AlertChannel$AuditLogOnly@4f023edb  <-- Ugly JVM hash!

// ✅ `data object AuditLogOnly`
println(AlertChannel.PagerDuty("icu")) // Prints: PagerDuty(escalationTeam=icu)
println(AlertChannel.AuditLogOnly)     // Prints: AuditLogOnly                        <-- Clean name!
```

### What `data object` Generates Automatically:
1. **Clean `toString()`:** Returns just the simple name `"AuditLogOnly"` instead of `AlertChannel$AuditLogOnly@4f023edb`. When a JUnit `assertEquals(AlertChannel.AuditLogOnly, actual)` fails, the test diff is immediately readable.
2. **Consistent `equals()` & `hashCode()`:** Guarantees that even if a serialization library (like Jackson or Java Serialization) creates a new instance via reflection under the hood, `equals()` still returns `true` for all instances of the `data object`.
3. **Visual Symmetry in `sealed interface` Hierarchies:** Every branch of your sealed hierarchy clearly starts with `data` (`data class` for branches with fields, `data object` for branches without fields).

---

## 3. Summary Cheat Sheet

| Type in a `sealed interface` | When to Use It | Example |
| :--- | :--- | :--- |
| **`data class`** | When the state carries **1 or more properties** | `data class Slack(val channelName: String) : AlertChannel` |
| **`data object`** | When the state carries **0 properties** (singleton state) | `data object AuditLogOnly : AlertChannel` |
| **Plain `object`** | Almost **never** inside a `sealed interface` (only use `object` for stateless utility namespaces or companion objects) | `object DateConstants { ... }` |
