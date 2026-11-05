# HirrApp Unified Search Platform (HUSP) — Module 64
## Context-Aware Search Query Understanding and Interpretation Requirements

### 1. Executive Summary & Purpose
The purpose of Module 64 is to establish an enterprise-grade, deterministic context interpretation engine within HUSP that understands search queries in light of active, authorized conversational and session context. Rather than treating each search query as an isolated event, HUSP retains domain, active filters, previous search queries, refinement instructions, session context, explicit user preferences, and role/permission boundaries.

This enables users to iteratively explore candidates, jobs, and companies through natural follow-up phrases (e.g. "With Spring Boot experience", "Exclude Android developers", "Only those with 5 years experience", "Change location to Bengaluru") without retyping the entire query or losing active filters.

### 2. Functional Requirements
* **FR-01: Multi-Turn Contextual Refinement**:
  - The system must detect when an incoming query is a refinement of active context versus a new standalone search.
  - Retains previously matched skills, locations, job titles, and experience conditions when an additive or restrictive follow-up is submitted.
* **FR-02: Deterministic Operations**:
  - Supports 10 deterministic refinement operations: `ADD`, `REMOVE`, `EXCLUDE`, `REPLACE`, `NARROW`, `BROADEN`, `FILTER`, `CLEAR_FILTER`, `RESET`, and `RESTORE`.
* **FR-03: Domain Continuity**:
  - Retains the active search domain (`CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`, `UNIVERSAL`) across conversational follow-ups unless explicitly altered by the user or an unambiguous intent token.
* **FR-04: Conflict Detection & Ambiguity Handling**:
  - Prevents contradictory states (e.g. adding and excluding the same skill, or conflicting experience bounds).
  - Flags ambiguous references (e.g., "Remove that skill" when multiple skills are active) and prompts the user for clarification without mutating persisted database state.
* **FR-05: Context Lifecycle & PostgreSQL Persistence**:
  - Durable persistence in PostgreSQL table `search_session_contexts`.
  - Immutable versioned history snapshots in `search_session_context_snapshots` enabling multi-step `RESTORE` / undo operations.
  - Configurable TTL (default 2 hours) after which inactive sessions expire gracefully.
* **FR-06: Dual Preview & Explanation Generation**:
  - Generates clear, user-facing summaries categorizing conditions as *Retained*, *Added*, *Removed*, *Modified*, or *Requiring Clarification*.
  - Compiles merged state into canonical Module 61 Boolean expressions (`BooleanExpressionNode` ASTs).
* **FR-07: Search REST API & Frontend Integration**:
  - REST endpoints under `/api/v1/search/context`.
  - Frontend Active Context Bar with interactive chip dismissal, undo, and reset triggers.

### 3. Non-Functional Requirements & Guardrails
* **Zero AI / Machine Learning / LLMs**: The interpretation engine must remain 100% deterministic, rule-based, and type-safe. No probabilistic language models or external AI services.
* **Multi-Tenant Isolation**: Every context record binds to `tenant_id` and `user_id`. Cross-tenant or cross-user context leakage is prohibited.
* **Execution-Time Security Revalidation**: Stored context cannot grant access to restricted fields. Permissions are dynamically revalidated against the caller's active role on every execution.
* **Performance SLAs**:
  - Context retrieval and classification: $< 15$ ms.
  - Query merging and Boolean compilation: $< 10$ ms.
  - Full contextual execution: $< 120$ ms (p95).

