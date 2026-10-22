Think of `toBearerTokenOrNull()` as an **assembly-line filter (pipeline)**.

A raw `Authorization` header string goes in at the top. At each step on the assembly line:
- If the string passes the check or transformation, it moves to the next line.
- If it fails a check, **`takeIf` turns it into `null`**, and every `?.` after that automatically skips the remaining steps and returns `null` at the bottom!

---

### First: What is `@JvmInline value class BearerToken(val value: String)`?
- Normally, if you pass `token: String` around your codebase, you might accidentally pass a username or URL where a token was expected.
- Wrapping it in `BearerToken` gives you **compile-time type safety** (you can only pass a `BearerToken`, not any random `String`).
- `@JvmInline value class` tells the Kotlin compiler: *"At runtime on the JVM, don't allocate an extra wrapper object in memory—just use the underlying `String` directly."* So you get strong types with **zero performance overhead**.

---

### Step-by-Step Trace Through the Pipeline

Let's trace what happens at each line using an example input:
`this = "  bearer   eyJhbGciOiJIUzI1NiJ9.xyz  "`

#### Step 1: `this?.trim()`
- **What it does:** If `this` is `null`, stop and return `null`. Otherwise, strip leading and trailing spaces.
- **Our example becomes:** `"bearer   eyJhbGciOiJIUzI1NiJ9.xyz"`

---

#### Step 2: `?.takeIf { it.startsWith(BEARER_PREFIX, ignoreCase = true) }`
- **What `takeIf` is:** `takeIf` is a Kotlin scope function that acts like a **gatekeeper (filter)** on a single value:
    - If the condition inside `{ ... }` is **`true`**, `takeIf` returns the object itself (`it`) so the chain continues.
    - If the condition inside `{ ... }` is **`false`**, `takeIf` returns **`null`** (which stops the rest of the `?.` chain!).
- **What the condition checks:** Does `"bearer   eyJhbGci..."` start with `"Bearer "` (ignoring uppercase/lowercase, so `"bearer "` and `"BEARER "` also work)?
- **Result:**
    - For `"bearer   eyJhbGci..."` $\rightarrow$ **`true`** $\rightarrow$ passes `"bearer   eyJhbGciOiJIUzI1NiJ9.xyz"` to Step 3.
    - If input was `"Basic dXNlcjpwYXNz"` $\rightarrow$ **`false`** $\rightarrow$ returns **`null`** immediately!

---

#### Step 3: `?.drop(BEARER_PREFIX.length)`
- **What `.drop(n)` does on a `String`:** Removes the first `n` characters from the front of the string.
- Since `BEARER_PREFIX` is `"Bearer "` (7 characters long), `.drop(7)` chops off `"bearer "` from the front.
- **Our example becomes:** `"  eyJhbGciOiJIUzI1NiJ9.xyz"`

---

#### Step 4: `?.trim()`
- **Why a second `.trim()`?** What if the HTTP client sent extra spaces between `"Bearer"` and the token, like `"Bearer    eyJhbG..."`?
- Step 3 dropped `"Bearer "` (the first 7 chars), leaving `"   eyJhbG..."`. This second `.trim()` cleans up any extra spaces before the actual token.
- **Our example becomes:** `"eyJhbGciOiJIUzI1NiJ9.xyz"`

---

#### Step 5: `?.takeIf { it.isNotEmpty() && it.none(Char::isWhitespace) }`
- **Another `takeIf` gatekeeper!** Now that we isolated the token part, we check two rules:
    1. **`it.isNotEmpty()`**: Makes sure the header wasn't just `"Bearer   "` with no actual token after it.
    2. **`it.none(Char::isWhitespace)`**:
        - `.none { ... }` checks that **zero** characters in the string match the condition.
        - `Char::isWhitespace` is a **function reference** (shorthand for `{ ch -> ch.isWhitespace() }`).
        - **Why check this?** A valid JWT or Bearer token never contains spaces, tabs, or newlines in the middle (e.g., `"Bearer abc def"` is malformed!).
- **Result:**
    - For `"eyJhbGciOiJIUzI1NiJ9.xyz"` $\rightarrow$ non-empty and has no spaces $\rightarrow$ **`true`** $\rightarrow$ passes `"eyJhbGciOiJIUzI1NiJ9.xyz"` to Step 6.
    - For `"Bearer abc def"` $\rightarrow$ `it.none(Char::isWhitespace)` is **`false`** $\rightarrow$ `takeIf` returns **`null`**.

---

#### Step 6: `?.let(::BearerToken)`
- **What `?.let` does:** If the string before it is non-null, `.let` transforms that `String` into a new type (`BearerToken`).
- **What `::BearerToken` means:**
    - `::BearerToken` is a **constructor reference**.
    - Writing `?.let(::BearerToken)` is the exact same thing as writing:
      ```kotlin
      ?.let { tokenString -> BearerToken(tokenString) }
      ```
    - Because the lambda only takes one argument and passes it straight into `BearerToken(...)`, Kotlin lets you write `::BearerToken` for a super clean functional finish.

---

### Summary Table: `takeIf` vs. `let`

These two scope functions are the backbone of functional Kotlin pipelines:

| Scope Function | Mental Model | Input $\rightarrow$ Output |
| :--- | :--- | :--- |
| **`x?.takeIf { condition }`** | **Filter / Gatekeeper** | Takes `T`, checks `{ condition }`. Returns `T` if `true`, or `null` if `false`. |
| **`x?.let { transform }`** | **Mapper / Transformer** | Takes non-null `T` and transforms it into a new value `R` (like `String` $\rightarrow$ `BearerToken`). |

---

### Side-by-Side: How All Edge Cases Flow Through

| Input String (`this`) | Where It Stops | Final Output |
| :--- | :--- | :--- |
| `null` | Step 1 (`this?.`) | `null` |
| `"Basic 12345"` | Step 2 (`takeIf` startsWith `"Bearer "`) | `null` |
| `"Bearer    "` | Step 5 (`takeIf` `it.isNotEmpty()`) | `null` |
| `"Bearer tok1 tok2"` | Step 5 (`takeIf` `it.none(Char::isWhitespace)`) | `null` |
| `" Bearer my.jwt.token "` | Passes all 6 steps! | `BearerToken("my.jwt.token")` |