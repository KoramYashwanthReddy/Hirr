# HUSP Module 64 — Prerequisite and Architectural Audit
## Context-Aware Search Query Understanding and Interpretation

### 1. Executive Summary

As required by **Module 64 — Context-Aware Search Query Understanding and Interpretation**, this audit evaluates the HirrApp Unified Search Platform (HUSP) codebase across Modules 1–63 to identify reusable search services, query state models, abstract syntax tree (AST) implementations, persistence structures, security invariants, and frontend components prior to implementing Module 64.

The objective of Module 64 is to establish a deterministic, production-grade context interpretation engine that understands search queries using relevant, authorized context (domain, active filters, previous search queries, refinement instructions, session context, explicit user preferences, and active role/tenant permissions).

Crucially, Module 64 operates as an additive capability atop:
- **Module 61 (Advanced Boolean Search and Query Operators)**: AST query node models, query tokenizer, parser, and OpenSearch translator.
- **Module 62 (Deterministic Natural-Language Query Parsing)**: Entity dictionaries, intent detection, and structured query interpretation DTOs.
- **Module 63 (Advanced Search Query Builder and Saved Query Expressions)**: Typed condition models (`ConditionGroupDto`, `ConditionRuleDto`), comparison operators (`QueryBuilderOperator`), and field registries (`QueryBuilderFieldRegistry`).
- **Module 35 (Search State, History, and Interaction Management)**: Client-side authoritative state (`SearchStateManager`), history recording, and debounced executions.
- **Module 37 & 58 (Central Search Authorization, Security Audit & Tenant Isolation)**: Multi-tenant boundary enforcement, JWT security principal extraction, and runtime RBAC.

---

### 2. Inventory of Existing Contextual & Search Components

#### 2.1. Search Query Representation and Boolean AST (Module 61)
- **`com.hyrrapp.search.booleanquery.*`**:
  - `BooleanExpressionNode`, `AndNode`, `OrNode`, `NotNode`, `TermNode`, `PhraseNode`, `RangeQueryNode`, `ExistsQueryNode`: Fully typed AST node hierarchy.
  - `BooleanQueryParser`: Parses text into syntax trees while strictly enforcing nesting depth ($\le 5$) and clause counts ($\le 32$).
  - `BooleanSearchService.parseToAst(rawQuery)`: Exposes direct AST generation.
  - `OpenSearchBooleanQueryTranslator`: Converts AST nodes directly into OpenSearch `QueryBuilder` filters with highlight and scoring preservation.

#### 2.2. Deterministic Query Interpretation & Extraction (Module 62)
- **`com.hyrrapp.search.naturallanguage.*`**:
  - `DeterministicNaturalLanguageParser`: Extracts skills, job titles, locations, experience conditions, work modes, and search domains deterministically without probabilistic or AI models.
  - `DeterministicQueryInterpretationDto`: Structured representation of interpreted queries.
  - `NaturalLanguageEntityDictionary`: Canonical vocabulary of technical competencies, locations, and roles.
  - `ExperienceConditionDto` & `ExperienceOperator`: Quantitative experience comparison semantics (`EXACT`, `GREATER_THAN_OR_EQUAL`, `GREATER_THAN`, `LESS_THAN`, `BETWEEN`).

#### 2.3. Structured Query Builder & Saved Expressions (Module 63)
- **`com.hyrrapp.search.querybuilder.*`**:
  - `ConditionGroupDto`, `ConditionRuleDto`: Structured rule hierarchy supporting recursive combinators (`AND`, `OR`), negation (`NOT`), and range bounds.
  - `QueryBuilderFieldRegistry`: Single source of truth for allowed domain attributes (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`, `UNIVERSAL`), enforcing role-based visibility.
  - `QueryBuilderCompilerAndValidator`: Compiles condition trees into human-readable strings, canonical Boolean expressions, and verified Module 61 ASTs.
  - `SavedSearchQuery` & `DefaultSavedSearchQueryService`: PostgreSQL persistence for search expressions with tenant isolation and execution-time permission revalidation.

#### 2.4. Search History, Sessions & Client State (Modules 33, 35)
- **`com.hyrrapp.search.history.DefaultSearchHistoryService`**:
  - Tracks user recent searches in `search_recent_history` and privacy-thresholded popular queries in `search_popular_queries`.
- **`frontend/app/user/search/search-state.js` (`SearchStateManager`)**:
  - Manages client-side query, active domain, filters (location, workMode, company, experience, facets), sort, and pagination.
  - Handles history synchronization and AbortController request cancellation.

#### 2.5. Search Security & Authorization (Modules 37, 58)
- **`com.hyrrapp.search.security.SearchPrincipal`**:
  - Authenticated context containing `userId`, `tenantId`, and `role`.
- **Execution-Time Security Revalidation**:
  - Mandates that historical or session context must never bypass current user permissions. Privileged fields (e.g. candidate salary expectation) must be revalidated against the caller's active role on every refinement or execution.

---

### 3. Gap Analysis for Module 64

| Required Capability | Existing Status in Codebase | Module 64 Architecture Strategy |
| :--- | :--- | :--- |
| **Contextual Refinement Detection** | Partial in NLP parser, but no stateful multi-turn refinement classifier. | Implement `ContextualRefinementClassifier` to detect follow-up operations (`ADD`, `REMOVE`, `EXCLUDE`, `REPLACE`, `NARROW`, `BROADEN`, `FILTER`, `CLEAR_FILTER`, `RESET`, `RESTORE`). |
| **Context Lifecycle & Session Persistence** | `search_recent_history` only records past search strings; no structured multi-turn session state in PostgreSQL. | Create `search_session_contexts` and `search_session_context_snapshots` in PostgreSQL to store structured session context, versioning, and history snapshots. |
| **Query Merging & Conflict Resolution** | Module 61 & 62 combine single-turn inputs; no deterministic merging of follow-up criteria with prior state. | Implement `DeterministicSearchContextMergeEngine` to merge incoming criteria with prior active context, resolve conflicts (e.g., location replacement vs contradiction), and produce unified Module 61 ASTs. |
| **Contextual Query Preview** | Module 63 provides previews for new trees; no differential preview showing changes (retained, added, removed, modified, requiring clarification). | Implement `ContextualPreviewDto` and explanation generator highlighting retained vs mutated conditions. |
| **Frontend Context UI** | Basic search bar and query builder exist; no active context chips bar or follow-up refinement input. | Add Context Chip Bar, active constraints pills with 'x' dismissals, refinement indicator, and context reset trigger in `search.html`, `search.css`, and `search.js`. |

---

### 4. Architectural Boundaries and Non-Negotiable Invariants

1. **Zero AI / Machine Learning / LLMs**: Context interpretation, refinement classification, and merging must remain 100% deterministic, rule-based, and explainable.
2. **Authoritative PostgreSQL Persistence**: Session context must be durably stored in PostgreSQL. Redis may only be used as a transient cache with standard TTL expiration.
3. **Multi-Tenant Isolation**: All session context records and snapshot queries must explicitly bind to `tenant_id` and `user_id`. Cross-tenant context access must fail with `404 Not Found`.
4. **Execution-Time Authorization Revalidation**: Context cannot grant elevated access. When a context is refined or executed, all fields and filters are verified against the caller's current security role.
5. **No Duplicate Parsers**: The merge engine must compile into Module 61 AST expressions and reuse existing OpenSearch translation.

