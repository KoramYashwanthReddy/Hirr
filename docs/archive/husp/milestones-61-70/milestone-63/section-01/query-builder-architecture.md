# HirrApp Unified Search Platform (HUSP) — Module 63
## Query Builder System Architecture and Component Design

### 1. Architectural Overview
Module 63 introduces an enterprise query composition pipeline designed around strict separation of concerns, deterministic type safety, and deep integration with Module 61's Abstract Syntax Tree (AST) compiler.

```mermaid
flowchart TD
    subgraph Frontend["Frontend Layer (Vanilla Web Components & State)"]
        UI["Query Builder Modal (search.html / search.js)"]
        API_JS["Search API Client (search.api.js)"]
        UI -->|Builds ConditionGroupDto| API_JS
    end

    subgraph API["REST Controller Layer"]
        QBC["QueryBuilderController (/api/v1/search/query-builder)"]
        SQC["SavedQueryController (/api/v1/search/saved-queries)"]
    end

    subgraph Service["Application & Domain Services"]
        REG["QueryBuilderFieldRegistry"]
        COMP["QueryBuilderCompilerAndValidator"]
        BOOL["BooleanSearchService (Module 61)"]
        SQS["DefaultSavedSearchQueryService"]
    end

    subgraph Persistence["Storage & Execution Engine"]
        REPO["SavedSearchQueryRepository"]
        PG[("PostgreSQL (search_saved_queries)")]
        SEARCH["UnifiedSearchService / OpenSearch Engine"]
    end

    API_JS -->|GET /fields| QBC
    API_JS -->|POST /validate & /preview| QBC
    API_JS -->|POST /execute| QBC
    API_JS -->|CRUD /saved-queries| SQC

    QBC --> REG
    QBC --> COMP
    COMP --> REG
    COMP -->|parseToAst()| BOOL
    QBC -->|Delegates Search| SEARCH

    SQC --> SQS
    SQS --> REPO
    REPO --> PG
    SQS --> COMP
    SQS -->|Delegates Execution| SEARCH
```

### 2. Component Breakdown

#### 2.1. `QueryBuilderFieldRegistry`
- **Location**: `com.hyrrapp.search.querybuilder.QueryBuilderFieldRegistry`
- **Role**: Serves as the single source of truth for all searchable attributes across HirrApp domains (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`, `UNIVERSAL`).
- **Characteristics**:
  - In-memory immutable descriptor maps configured per domain.
  - Declares type semantics (`TEXT`, `NUMBER`, `DATE`, `BOOLEAN`, `MULTI_VALUE`, `LOCATION`, `RANGE`).
  - Restricts valid operators per type (e.g. `GREATER_THAN` is forbidden on `TEXT`).
  - Enforces role-based visibility: fields flagged with `requiresRecruiterOrAdmin = true` (such as `salaryExpectation`, `noticePeriod`, `candidateStatus`) are dynamically filtered out for non-recruiter/candidate roles.

#### 2.2. `QueryBuilderCompilerAndValidator`
- **Location**: `com.hyrrapp.search.querybuilder.QueryBuilderCompilerAndValidator`
- **Role**: Validates structural constraints and compiles tree-structured `ConditionGroupDto` models into human-readable strings, Boolean expressions, and Module 61 ASTs.
- **Guardrails**:
  - Max Nesting Depth: $\le 5$ levels.
  - Max Total Conditions: $\le 32$ conditions across all groups.
  - Field type and operator compatibility checks.
  - Value format validation (e.g., numeric checks for `NUMBER` fields, ISO date checks for `DATE` fields).
- **Compilation Pipeline**:
  1. Recursively validates tree against limits and registry rules.
  2. Generates human-readable string for UI display.
  3. Formats an unambiguous Boolean query string using Module 61 syntax rules (e.g., `(skills:"Java" AND experience:>=3)`).
  4. Calls `BooleanSearchService.parseToAst(compiledBooleanQuery)` to verify that Module 61's recursive descent parser parses the query cleanly into a valid `BooleanExpressionNode` AST.

#### 2.3. `SavedSearchQueryService` & `DefaultSavedSearchQueryService`
- **Location**: `com.hyrrapp.search.querybuilder.SavedSearchQueryService`
- **Role**: Manages the persistence lifecycle and execution of saved searches in PostgreSQL.
- **Invariants**:
  - Tenant Isolation: Queries are scoped by `tenantId`.
  - Visibility Scoping: `PRIVATE` expressions are accessible only to the creator (`ownerId`). `SHARED_ORGANIZATION` queries are accessible to any user in the same tenant.
  - Duplication: Allows copying any accessible saved query into a new private query owned by the caller.
  - Execution-Time Security Revalidation: Before executing a saved query, its structured JSON definition is deserialized and passed through `QueryBuilderCompilerAndValidator.validate(...)` using the caller's active user role. If the saved query references privileged fields that the caller lacks rights to access, the query is rejected before execution.

#### 2.4. `SavedSearchQuery` Entity & Repository
- **Entity**: `com.hyrrapp.search.model.SavedSearchQuery`
- **Table**: `search_saved_queries` in PostgreSQL.
- **Repository**: `com.hyrrapp.search.repository.SavedSearchQueryRepository`
- **Features**: Stores query tree as `jsonb` or JSON string, metadata tags, execution counter (`execution_count`), and last executed timestamp (`last_executed_at`).

### 3. Integration with Prior Modules
- **Module 61 (Boolean Query Operators)**: Direct reuse of `BooleanSearchService.parseToAst()` and `BooleanExpressionNode`. The query builder acts as an ergonomic visual frontend for Module 61.
- **Module 62 (Deterministic NLP Parser)**: Both Module 62 and Module 63 generate structured query representations and rely on identical underlying execution pipelines.
- **Module 58 (Search Security & Tenant Isolation)**: Tenant boundaries and RBAC policies are strictly observed.

