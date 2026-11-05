# HirrApp Unified Search Platform (HUSP) — Module 64
## Context Processing Architecture and Component Pipeline

### 1. Architectural Overview
Module 64 introduces a stateful, deterministic context interpretation pipeline that intercepts incoming search queries, resolves session and tenant boundaries, determines whether the query is a baseline search or a contextual refinement, merges criteria, and delegates execution to the core HUSP search engine.

```mermaid
flowchart TD
    subgraph Client["Frontend Client (Vanilla JS)"]
        UI["Search View (search.html)"]
        ACT_BAR["Active Context Bar (#srch-context-bar)"]
        API_JS["search.api.js"]
        UI -->|Submits Query or Refinement| API_JS
    end

    subgraph API["REST Controller Layer"]
        SCC["SearchContextController (/api/v1/search/context)"]
    end

    subgraph Service["Application & Domain Services"]
        SCS["DefaultSearchContextService"]
        CLASS["ContextualRefinementClassifier"]
        MERGE["DeterministicSearchContextMergeEngine"]
        NLP["DeterministicNaturalLanguageParser (Module 62)"]
        BOOL["BooleanSearchService (Module 61 AST)"]
    end

    subgraph Persistence["PostgreSQL Authoritative Storage"]
        REPO_CTX["SearchSessionContextRepository"]
        REPO_SNAP["SearchSessionContextSnapshotRepository"]
        T_CTX[("search_session_contexts")]
        T_SNAP[("search_session_context_snapshots")]
    end

    subgraph Search["OpenSearch Execution Cluster"]
        SEARCH_SVC["SearchService (MultiFieldQueryBuilder)"]
        CLUSTER[("OpenSearch Indices")]
    end

    API_JS -->|POST /interpret or /execute| SCC
    SCC --> SCS
    SCS -->|1. Fetch Active Context| REPO_CTX
    REPO_CTX --> T_CTX
    SCS -->|2. Classify Refinement Intent| CLASS
    SCS -->|3. Merge Criteria & Resolve Conflicts| MERGE
    MERGE --> NLP
    MERGE --> BOOL
    SCS -->|4. Persist Active Context & Snapshot| REPO_CTX
    SCS -->|4b. Save Versioned Snapshot| REPO_SNAP
    REPO_SNAP --> T_SNAP
    SCS -->|5. Execute Boolean Query| SEARCH_SVC
    SEARCH_SVC --> CLUSTER
```

### 2. Pipeline Execution Steps

1. **Request Ingestion**: Incoming payload arrives at `POST /api/v1/search/context/interpret` or `/execute` with `sessionId`, `query`, and optional `domain`.
2. **Security & Session Resolution**:
   - `SearchPrincipal` supplies verified `userId` and `tenantId` from JWT claims.
   - Client-provided identifiers are never trusted blindly; queries always filter by `tenant_id` and `user_id`.
3. **Active Context Retrieval**:
   - Looks up unexpired session record in `search_session_contexts`.
   - If absent or expired, the incoming query is handled as an `INITIAL_SEARCH`.
4. **Refinement Classification**:
   - `ContextualRefinementClassifier` evaluates linguistic patterns (e.g. `With...`, `Exclude...`, `Change location to...`, `Start a new search`, `Restore previous search`).
   - Resolves ambiguous references (e.g. "remove that skill").
5. **Context Merging & Conflict Resolution**:
   - `DeterministicSearchContextMergeEngine` extracts new criteria via Module 62 dictionary.
   - Applies the classified operation (`ADD`, `REMOVE`, `EXCLUDE`, `REPLACE`, `NARROW`, etc.).
   - Resolves conflicts (e.g., replaces prior location when a new location is specified).
   - Compiles the merged state into canonical Module 61 Boolean tokens.
   - Verifies AST parseability via `BooleanSearchService.parseToAst(compiledBooleanQuery)`.
6. **Persistence & Snapshotting**:
   - Updates `search_session_contexts` with incremented `contextVersion` and refreshed `expiresAt` (2-hour sliding window).
   - Appends an immutable snapshot record to `search_session_context_snapshots` for audit and restoration.
7. **Search Execution**:
   - Passes the compiled Boolean query to `SearchService.searchGlobal(...)` with active filters and returns unified ranked search results.

