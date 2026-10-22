# Voize Onsite Interview: Full Preparation & Practice Plan

> **Target:** Senior Backend Engineer Onsite Pair Programming & Culture Round  
> **Company:** Voize (Berlin, Germany / HealthTech Voice AI)  
> **Panel:** 2 Lead / Principal Engineers  
> **Key Agenda:** Case Study Presentation + Live Architecture Discussion + Live Code Extension Pairing + Team Lunch  

---

## Table of Contents
1. [Executive Summary & The "Post-Mortem of Failure"](#1-executive-summary--the-post-mortem-of-failure)
2. [Decoding Voize: Technical DNA & Engineering Expectations](#2-decoding-voize-technical-dna--engineering-expectations)
3. [The 4 Critical Pillars of the Onsite Round](#3-the-4-critical-pillars-of-the-onsite-round)
4. [Master Roadmap & Daily Practice Schedule](#4-master-roadmap--daily-practice-schedule)
5. [Wiki Structure & Resource Directory](#5-wiki-structure--resource-directory)

---

## 1. Executive Summary & The "Post-Mortem of Failure"

A previous senior candidate reached this final onsite round with a solid background and an impressive showcase project, yet was rejected based on three specific feedback points:

```mermaid
flowchart TD
    subgraph Feedback["Rejection Feedback Analysis"]
        F1["'Kotlin style did not match (They wanted it functional)'"]
        F2["'Used AI for simple task, struggled to get AI code working'"]
        F3["'Interrupted 2 interviewers in 2 different conversations'"]
    end

    subgraph RootCauses["Underlying Root Causes"]
        R1["Java-in-Kotlin Imperative Thinking: Mutable state, imperative loops, throwing exceptions instead of functional modeling (Result / Sealed types)"]
        R2["AI Reliance on Fundamentals: Using Cursor for basic java.time comparison & JWT claims, then fumbling when types mismatched"]
        R3["Pairing Dynamics Failure: Talking over leads during high cognitive load, defensive responses, lack of active listening protocol"]
    end

    F1 --> R1
    F2 --> R2
    F3 --> R3

    subgraph Solutions["Our Winning Game Plan"]
        S1["[01-functional-kotlin-mastery.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/01-functional-kotlin-mastery.md): Master Functional Kotlin, Arrow/Result idioms, immutability, expressions, sealed hierarchies"]
        S2["[03-ai-forward-pairing-playbook.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/03-ai-forward-pairing-playbook.md) & [04-live-coding-drills...](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/04-live-coding-drills-and-jwt-date-mastery.md): 100% fluency in Date/Time, JWT, and senior-level AI augmentation"]
        S3["[02-pairing-etiquette...](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/02-pairing-etiquette-and-interpersonal-mastery.md) & [05-the-lunch...](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/05-the-lunch-and-cultural-conversation-guide.md): 3-Second Rule, Active Listening, collaborative dialog, lunch mastery"]
    end

    R1 --> S1
    R2 --> S2
    R3 --> S3
```

### Why this happens to Senior Engineers
Senior engineers rarely fail technical interviews because they cannot build systems. They fail when their **engineering aesthetic and communication habits** clash with the hiring team's core identity:
1. **The "Java-in-Kotlin" Trap:** Writing Kotlin as if it were Java 17 with `var`, procedural loops, `null` checks, and Spring magic, instead of leveraging Kotlin's modern functional capabilities (pure expressions, immutability, sealed types, extension functions, railway-oriented programming).
2. **The "AI Crutch" Dilemma:** Voize tells candidates to use Cursor or Claude because they are an AI-first voice company. However, watching a Senior candidate prompt an AI for `Instant.now()` comparison or extracting claims from a standard Spring `Jwt` token—and then waiting on the AI or struggling when it outputs incompatible types—destroys confidence in core coding fundamentals.
3. **The "Interruption Trap":** In a high-stakes pairing session with two Lead Engineers, cognitive load spikes. When a candidate rushes to explain themselves before an interviewer finishes formulating an observation, it reads as defensive, arrogant, or difficult to collaborate with.

---

## 2. Decoding Voize: Technical DNA & Engineering Expectations

### About Voize
* **Mission:** Voize builds an AI-driven, digital voice assistant for nursing and healthcare documentation in Europe (particularly Germany). Care workers speak naturally about patient vitals, medications, and observations, and Voize transforms the audio into structured records synced with hospital and nursing management systems.
* **Engineering Values:**
  * **Precision & Reliability:** Healthcare documentation directly impacts patient health and regulatory compliance (GDPR, medical data privacy). Code must be clean, deterministic, and bug-resistant.
  * **Functional Kotlin First:** In modern Kotlin backend and mobile systems, functional programming (immutability, expressions, algebraic data types, railway-oriented error handling) ensures low bug surface area and predictable data flow.
  * **Pragmatic AI Adoption:** Voize leverages state-of-the-art NLP, Whisper/speech models, and LLM extraction. They expect engineers to understand AI workflows and use AI tools efficiently to accelerate work, while maintaining absolute command over the generated code.
  * **Collaborative Humility:** In a room with two Lead/Principal engineers, they aren't looking for a solo hero who types fast while shutting everyone out. They want a **high-EQ peer** whom they would love to bounce architecture ideas with every single day.

---

## 3. The 4 Critical Pillars of the Onsite Round

| Pillar | Focus Area | The Rejection Pitfall | The Winning Standard |
| :--- | :--- | :--- | :--- |
| **1. Functional Kotlin** | Immutability, expressions, sealed interfaces, error modeling (`Result`/`Either`), collections | Writing Java-style imperative code (`for` loops, mutable lists, throwing generic runtime exceptions) | Declarative pipelines, pure functions, exhaustive `when`, explicit typed domain errors, zero mutable state. |
| **2. AI Pairing Mastery** | Cursor / Claude usage during live pairing | Asking AI for basic core standard library logic (e.g. date comparisons, JWT claim parsing) and struggling with AI mistakes | Using AI as an **accelerator** (mock data, complex test fixtures, repetitive scaffolding) while coding core logic by hand with zero hesitation. |
| **3. Pairing & EQ** | Interpersonal interaction with 2 Lead Engineers | Interrupting, being defensive, monologuing, ignoring hints | The **3-Second Rule**, active listening, "Yes, and..." collaboration, thinking out loud without steamrolling. |
| **4. Architectural Extension** | Extending your case study live under time pressure | Panic, haphazard hacking, breaking existing tests | TDD-oriented, calm decomposition, validating contracts, preserving hexagonal boundaries. |

---

## 4. Master Roadmap & Daily Practice Schedule

Follow this structured practice plan to ensure complete preparation across all four pillars:

```mermaid
flowchart LR
    D1["Day 1: Functional Kotlin Foundation"] --> D2["Day 2: Date/Time & JWT Deep Fluency"]
    D2 --> D3["Day 3: Cursor Pairing Workflows"]
    D3 --> D4["Day 4: Mock Live Extension Drills"]
    D4 --> D5["Day 5: Interpersonal & Lunch Rehearsal"]
```

### Day 1: Functional Kotlin Transition
* Read and master [01-functional-kotlin-mastery.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/01-functional-kotlin-mastery.md).
* Refactor existing service methods in this codebase from imperative style to functional pipelines.
* Practice Railway-Oriented Programming using `kotlin.Result` and sealed domain error hierarchies.

### Day 2: Date/Time (`java.time`) & JWT Claim Fluency
* Read [04-live-coding-drills-and-jwt-date-mastery.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/04-live-coding-drills-and-jwt-date-mastery.md).
* Memorize and practice all `java.time` methods: `Instant`, `Duration`, `OffsetDateTime`, `ChronoUnit`, and `Clock`.
* Implement the exact failed extension: Extracting `exp`, `iat`, custom tenant claims from Spring Security `Jwt`, comparing with UTC `Instant.now(clock)`.

### Day 3: Cursor / AI Tooling Live Strategy
* Read [03-ai-forward-pairing-playbook.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/03-ai-forward-pairing-playbook.md).
* Practice Cursor Cmd+K and Composer shortcuts: strictly for scaffolding tests and complex boilerplate.
* Practice vocalizing AI intent out loud before invoking AI, and reviewing AI code critically in front of an audience.

### Day 4: Simulated Live Code Extension (Mock Interview)
* Run the 4 mock live extension drills in [04-live-coding-drills-and-jwt-date-mastery.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/04-live-coding-drills-and-jwt-date-mastery.md).
* Time yourself: 25 minutes per drill. Speak aloud as if two Lead Engineers are watching you.
* Check test coverage, clean commit message, and ensure KtLint passes (`./gradlew ktlintCheck`).

### Day 5: Pairing Etiquette, Lead Engineer Rapport & Lunch Prep
* Read [02-pairing-etiquette-and-interpersonal-mastery.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/02-pairing-etiquette-and-interpersonal-mastery.md) and [05-the-lunch-and-cultural-conversation-guide.md](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/05-the-lunch-and-cultural-conversation-guide.md).
* Rehearse verbalizing the "3-Second Rule" and the "Yes, and..." responses.
* Prepare 6 high-caliber technical questions about Voize's speech pipeline, privacy boundaries, and Kotlin coroutine architecture.

---

## 5. Wiki Structure & Resource Directory

Navigate each dedicated module below:

1. [**01-functional-kotlin-mastery.md**](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/01-functional-kotlin-mastery.md)  
   *Deep guide on Functional Kotlin: Immutability, expressions, scope functions, sealed hierarchies, railway-oriented error handling, and avoiding imperative Java-in-Kotlin antipatterns.*

2. [**02-pairing-etiquette-and-interpersonal-mastery.md**](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/02-pairing-etiquette-and-interpersonal-mastery.md)  
   *Navigating the 2-Lead dynamic: The 3-second rule to prevent interruptions, active listening protocols, driver-navigator balance, handling feedback, and thinking aloud.*

3. [**03-ai-forward-pairing-playbook.md**](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/03-ai-forward-pairing-playbook.md)  
   *How to use Cursor / Claude in front of interviewers: When to use AI vs when to hand-code, vocalizing AI prompts, spotting AI flaws instantly, and avoiding the AI crutch trap.*

4. [**04-live-coding-drills-and-jwt-date-mastery.md**](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/04-live-coding-drills-and-jwt-date-mastery.md)  
   *Hands-on code drills: Comprehensive Java.time / Instant mastery, JWT claims extraction & expiry comparison, and 4 high-probability live extension scenarios with full solutions and tests.*

5. [**05-the-lunch-and-cultural-conversation-guide.md**](file:///Users/atifanowar/Workspace/interview/crud-kotlin-service/repo-wiki/voize/05-the-lunch-and-cultural-conversation-guide.md)  
   *Nailing the post-pairing lunch: Healthcare voice AI context, German healthtech privacy (GDPR/BfArM), smart conversation prompts, technical curiosity, and cultural green flags.*
