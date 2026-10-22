# Module 03: The AI-Forward Pairing Playbook

> **Goal:** Leverage Cursor and Claude during live pairing as an elite productivity multiplier, while demonstrating unquestionable mastery of core Kotlin fundamentals and avoiding the "AI Crutch" trap.

---

## Table of Contents
1. [The "AI Crutch" Paradox: Decoding Voize's Expectation](#1-the-ai-crutch-paradox-decoding-voizes-expectation)
2. [The 80/20 Rule: When to Use AI vs. When to Hand-Code](#2-the-8020-rule-when-to-use-ai-vs-when-to-hand-code)
3. [The Pilot-in-Command Mindset: You Direct the AI](#3-the-pilot-in-command-mindset-you-direct-the-ai)
4. [Prompting for Senior Engineers (Live in Front of Leads)](#4-prompting-for-senior-engineers-live-in-front-of-leads)
5. [The Instant AI Code Review Protocol](#5-the-instant-ai-code-review-protocol)
6. [How to Recover Instantly When AI Hallucinates or Errs](#6-how-to-recover-instantly-when-ai-hallucinates-or-errs)
7. [Live Pairing Verbal Scripts with Cursor](#7-live-pairing-verbal-scripts-with-cursor)

---

## 1. The "AI Crutch" Paradox: Decoding Voize's Expectation

Consider the conflicting signals the previous candidate faced:
1. **The Recruiter said:** *"Use Cursor or Claude during the code extension exercise because we are an AI-forward company and not using AI could get you judged."*
2. **The Lead Engineers evaluated:** *"Candidate used AI for a simple task, struggled getting AI generated code to work, can't compare dates without googling/cursor-ing, and extracting JWT expiry is too simple a thing to ask Cursor."*

```mermaid
flowchart TD
    subgraph Trap["The Junior AI Trap (What Got Rejected)"]
        T1["Prompting Cursor for basic standard library syntax: 'how to extract expiry from JWT and compare with now'"]
        T2["Cursor generates code with mismatched types (Long epoch vs Instant vs String)"]
        T3["Candidate stares at compiler error, fumbles trying to fix AI's mistakes"]
        T4["Lead Engineer verdict: 'Lacks fundamental coding fluency and depends on AI as a crutch'"]
    end

    subgraph Senior["The Senior AI Lever (What Wins the Offer)"]
        S1["Writes core domain logic, types, and Instant comparisons by hand with zero hesitation"]
        S2["Uses Cursor (Cmd+K / Composer) to rapidly scaffold comprehensive test suites and mock payloads"]
        S3["Critiques AI output out loud: 'Cursor drafted this test, but let's replace this mutable map with an immutable mapOf'"]
        S4["Lead Engineer verdict: 'High-speed 10x engineer who commands AI with deep architectural rigor'"]
    end

    T1 --> T2 --> T3 --> T4
    S1 --> S2 --> S3 --> S4
```

### The Voize Reality:
Voize is an AI company building voice intelligence for healthcare. They love engineers who embrace modern tooling to move fast. **However:**
* Asking an AI to write a basic `Instant.isAfter()` comparison is like a senior math professor using a calculator to multiply `6 × 7`. It signals an absence of foundational knowledge.
* An AI-Forward Senior Engineer uses AI to **eliminate repetitive boilerplate and speed up testing**, but **owns the core algorithms, type systems, and architectural boundaries**.

---

## 2. The 80/20 Rule: When to Use AI vs. When to Hand-Code

| Category | Hand-Code by Default (100% Manual) | Use Cursor / Claude (High-Speed Leverage) |
| :--- | :--- | :--- |
| **Domain Modeling** | Data classes, sealed interfaces, value classes, pure domain methods. | Scaffolding repetitive DTO field mappings across 15 fields. |
| **Language Fundamentals** | Date/Time comparisons (`Instant`, `Duration`), String operations, Null checks. | Generating complex Regular Expressions with test cases. |
| **Core Architecture** | Port interfaces, Use Case boundaries, Spring Bean definitions. | Generating WireMock JSON stub mappings or OpenAPI schemas. |
| **Testing** | Defining test scenario strategy and edge case assertions. | Generating parameterized test case matrices with 10 variations. |
| **Error Handling** | Result/Either types, custom domain exception hierarchies. | Generating mock HTTP error responses (RFC 7807 JSON payloads). |

---

## 3. The Pilot-in-Command Mindset: You Direct the AI

When you invoke Cursor or Claude in front of two lead engineers, follow the **Pilot-in-Command** protocol:

```mermaid
sequenceDiagram
    participant You as Senior Engineer (Pilot)
    participant Lead as 2 Lead Engineers
    participant AI as Cursor / Claude

    You->>Lead: 1. STATE INTENT: "Now that we have our TokenValidator interface, I'll use Cursor to scaffold 4 edge case tests (expired, future, missing claim, clock skew)."
    You->>AI: 2. PRECISE DIRECTIVE: Cmd+K with explicit context & constraints
    AI-->>You: 3. Code Generation
    You->>Lead: 4. VERBAL REVIEW: "Notice Cursor generated Thread.sleep for clock skew. Let's replace that with our deterministic Clock.fixed() bean."
    You->>Lead: 5. REFACTOR & COMPILE: Hand-edit to perfect functional idiomatic Kotlin
```

---

## 4. Prompting for Senior Engineers (Live in Front of Leads)

Poor prompts make you look junior; senior prompts show mastery of constraints, types, and libraries.

### Anti-Pattern Prompts (Never type these):
* ❌ `"how do i get expiry from jwt in spring boot"` (Reveals lack of knowledge).
* ❌ `"compare current date and token date"` (Too vague, invites hallucinated types).
* ❌ `"fix this error"` (Passive reliance on AI).

### Senior Directives (Professional & Constrained):
* ✅ *Highlighting a data class and typing in Cmd+K:*  
  `"Generate a JUnit 5 test class using MockK for TokenValidator. Include 4 cases: valid token, expired token (Instant minus 5 min), missing exp claim, and invalid signature. Use idiomatic Kotlin."`
* ✅ *Generating WireMock stubs:*  
  `"Generate a WireMock JSON stub mapping for GET /oauth2/jwks with an RSA RS256 key matching key-id 'test-key-1'."`
* ✅ *Scaffolding a DTO:*  
  `"Generate an immutable Kotlin data class TokenInspectionResponse matching RFC 7662 with Jackson snake_case naming annotations."`

---

## 5. The Instant AI Code Review Protocol

Whenever Cursor generates code, **never immediately press 'Accept' and run `./gradlew test`**.  
Instead, scan the diff and critique it out loud for 5 to 10 seconds:

### The 4-Point Review Checklist:
1. **Immutability Check:** Did the AI introduce `var` or `ArrayList`?  
   *Say:* *"Let's convert this `var` to an immutable `val`."*
2. **Type Safety & Nullability Check:** Did the AI use `!!` or nullable types unnecessarily?  
   *Say:* *"Notice it returned `Instant?`. Let's use `checkNotNull` or an explicit `Result` so our domain remains non-nullable."*
3. **Flakiness Check (In Tests):** Did the AI use `Thread.sleep()` or dynamic `Instant.now()` in tests?  
   *Say:* *"We don't want flaky tests dependent on system clock. Let's inject `Clock.fixed()`."*
4. **Functional Idiom Check:** Did the AI write a procedural `for` loop?  
   *Say:* *"Let's transform this loop into a functional `.map` pipeline."*

---

## 6. How to Recover Instantly When AI Hallucinates or Errs

AI tools make mistakes—especially with Spring Security's evolving OAuth2 APIs or Kotlin coroutine contexts. When Cursor generates flawed code:

```mermaid
flowchart TD
    Error["AI generates code with a compilation or logic error"]
    
    subgraph WrongWay["❌ What Fails"]
        W1["Repeatedly prompt AI: 'fix it', 'why doesn't this compile'"]
        W2["Stare at screen in silence for 3 minutes"]
        W3["Blame the AI: 'Cursor is acting weird today'"]
    end
    
    subgraph SeniorWay["✅ What Wins"]
        S1["Immediately read compiler message aloud: 'Type mismatch: Required Instant, Found Long'"]
        S2["Explain the root cause: 'In Nimbus/Spring Jwt, the raw exp claim is epoch seconds, while Instant expects seconds or millis'"]
        S3["Edit the line manually in 5 seconds using Instant.ofEpochSecond()"]
    end

    Error --> WrongWay
    Error --> SeniorWay
```

### Script for AI Errors:
> *"Cursor assumed `claims['exp']` is already an `Instant`, but in the raw claims map it's a numeric Unix timestamp in seconds. Let's fix that directly with `Instant.ofEpochSecond((exp as Number).toLong())`."*

This demonstrates to the lead engineers that **you** are the master of the code, and AI is simply your typist.

---

## 7. Live Pairing Verbal Scripts with Cursor

| Situation | Verbal Script |
| :--- | :--- |
| **Introducing AI into the session:** | *"I'll use Cursor to scaffold our test cases quickly so we can spend our pairing time focusing on the core business logic and architectural boundaries."* |
| **Rejecting an AI suggestion:** | *"Cursor suggested an imperative `forEach` with a mutable list here. I'll reject this part and write a pure declarative `.map` pipeline instead."* |
| **Checking with interviewers:** | *"I've prompted Cursor to generate the WireMock JSON stub for the expired token scenario. Would you like to review the stub structure before I run the test?"* |
| **Transitioning back to manual coding:** | *"Now that the boilerplate test harness is scaffolded, let's hand-craft the domain validation function together."* |
