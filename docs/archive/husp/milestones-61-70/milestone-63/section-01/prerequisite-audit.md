# HUSP Module 63 — Prerequisite and Architectural Audit

## 1. Executive Summary

As required by **Module 63 — Advanced Search Query Builder and Saved Query Expressions**, this audit evaluates the HirrApp Unified Search Platform (HUSP) codebase across Modules 1–62 to identify reusable search services, query models, abstract syntax tree (AST) implementations, persistence structures, security invariants, and frontend components before beginning implementation.

The goal is to extend existing search capabilities without introducing duplicate search engines, secondary Boolean parsers, or redundant APIs.

---

## 2. Inventory of Reusable Components

### 2.1 Search Query Models and Boolean AST (Module 61)
- **`com.hyrrapp.search.booleanquery.ast.*`**:
  - `BooleanExpressionNode`: Root AST node interface providing `accept(BooleanQueryVisitor)`.
  - `AndNode`, `OrNode`, `NotNode`: Composite logical operator nodes with binary and unary associativity.
  - `PhraseNode`, `TermNode`, `GroupNode`: Leaf and grouping syntax nodes.
- **`com.hyrrapp.search.booleanquery.BooleanSearchFieldRegistry`**:
  - Centralized, role-governed dictionary of canonical fields across `JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`, and `CONTENT` domains.
  - Enforces field-level access control (e.g. candidate fields strictly restricted to recruiters and platform administrators).
- **`com.hyrrapp.search.booleanquery.BooleanSearchService`**:
  - Complete tokenizer and recursive descent parser compiling text into validated `BooleanExpressionNode` ASTs.
  - Enforces depth limits (`maxNestingDepth = 5`) and clause limits (`maxClauses = 32`).
- **`com.hyrrapp.search.booleanquery.OpenSearchBooleanQueryTranslator`**:
  - Translates `BooleanExpressionNode` ASTs directly into OpenSearch `QueryBuilder` structures.
  - Guarantees search highlight compatibility and scoring boost weights.

### 2.2 Natural Language & Structured Query Models (Module 62)
- **`com.hyrrapp.search.naturallanguage.DeterministicNaturalLanguageSearchService`**:
  - Parses conversational prose into `DeterministicQueryInterpretationDto`.
- **`com.hyrrapp.search.naturallanguage.ExperienceOperator` & `ExperienceConditionDto`**:
  - Strongly typed numerical experience comparison operators (`EXACT`, `GREATER_THAN_OR_EQUAL`, `GREATER_THAN`, `LESS_THAN`, `BETWEEN`).

### 2.3 Search Orchestration & Retrieval (Modules 18, 22, 39, 60)
- **`com.hyrrapp.search.service.SearchService` & `SearchServiceImpl`**:
  - Primary execution boundary. Manages multi-domain searches, filters, pagination, and multi-tenant OpenSearch queries.
- **`com.hyrrapp.search.validation.UnifiedSearchRequestValidator`**:
  - Validates criteria, enforces tenant scoping, and attaches Boolean and NLP interpretations.
- **`com.hyrrapp.search.api.ValidatedSearchCriteria`**:
  - Structured container passed from validator to execution layer.

### 2.4 Persistence Conventions (PostgreSQL & Spring Data JPA)
- PostgreSQL is the authoritative system of record for metadata, projections, and history.
- Existing search tables in `services/hyrrapp-search-service/src/main/resources/schema.sql`:
  - `search_recent_history`
  - `search_popular_queries`
  - `search_analytics_events`
  - `search_feedback_records`
  - `search_tombstones`
- Conventions:
  - Standard Jakarta Persistence annotations (`@Entity`, `@Table`, `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)`).
  - Explicit snake_case column names (`user_id`, `tenant_id`, `created_at`, `updated_at`).
  - Strict tenant scoping on all relational tables.
  - JSON serialization for structured configuration payloads stored in text columns.

### 2.5 Security, Authorization & Tenant Isolation (Modules 37, 58)
- **`com.hyrrapp.search.security.SearchPrincipal`**:
  - Represents the authenticated caller with `userId`, `email`, `role`, and `tenantId`.
  - Derived from validated JWT authentication tokens.
- **`com.hyrrapp.search.security.SearchAuthorizationService`**:
  - Role-based authorization rules (`isPlatformAdmin`, `isRecruiterOrAdmin`, `canSearchDomain`).
  - Non-negotiable multi-tenant isolation invariant: every query executed against OpenSearch or PostgreSQL must enforce `tenant_id = principal.getTenantId()`.

### 2.6 Frontend Search Architecture (Modules 34, 35, 36, 38)
- Modern Vanilla JavaScript, HTML5, CSS3 (zero frontend framework overhead).
- Key files:
  - `frontend/app/user/search/search.html`
  - `frontend/app/user/search/search.css`
  - `frontend/app/user/search/search.js`
  - `frontend/app/user/search/search.api.js`
- Design aesthetic: LinkedIn-inspired clean enterprise theme with full accessibility compliance (WAI-ARIA 1.2, WCAG AA contrast, keyboard navigation).

---

## 3. Gap Analysis for Module 63

| Required Module 63 Capability | Existing Status in Repository | Reusability & Required Action |
| :--- | :--- | :--- |
| **Searchable Field Registry** | `BooleanSearchFieldRegistry` covers basic aliases and role gates. | Extend into `QueryBuilderFieldRegistry` to expose explicit `QueryBuilderFieldType`, supported comparison operators, and localized display names. |
| **Condition Builder Model** | None. Conditions were previously parsed from raw text strings. | Create `ConditionRuleDto`, `ConditionGroupDto`, `LogicalCombinator`, and `QueryBuilderOperator`. |
| **Query Builder Compiler** | `BooleanQueryParser` handles text $\rightarrow$ AST. | Create `QueryBuilderCompilerAndValidator` to convert `ConditionGroupDto` $\rightarrow$ human-readable preview, Module 61 Boolean expression, and `BooleanExpressionNode` AST. |
| **Saved Query Persistence** | History exists (`search_recent_history`), but no saved queries. | Create `search_saved_queries` table, `SavedSearchQuery` entity, and `SavedSearchQueryRepository`. |
| **Saved Query Management** | None. | Create `SavedSearchQueryService` with CRUD, duplication, labeling, and re-validation at execution time. |
| **Query Builder APIs** | Endpoints exist for text search and history. | Add dedicated endpoints under `/api/v1/search/query-builder` and `/api/v1/search/saved-queries`. |
| **Visual Query Builder UI** | Search bar and faceted checkboxes exist. | Add visual Query Builder modal/card and Saved Searches manager into `search.html`, `search.css`, and `search.js`. |

---

## 4. Architectural Decisions & Scope Boundaries

1. **Boolean AST Reuse**:
   - The Query Builder will **NOT** create a second AST hierarchy. It compiles condition groups into Module 61 `BooleanExpressionNode` instances (e.g. `AndNode`, `OrNode`, `PhraseNode`, `TermNode`).
2. **PostgreSQL as Sole Authoritative Store**:
   - Saved query expressions will be stored in PostgreSQL in `search_saved_queries`.
   - Redis will **NOT** be used as permanent storage.
3. **Execution-Time Revalidation**:
   - When a saved query is executed, its criteria will be dynamically revalidated against the current caller's role and tenant context. A candidate search query saved by an admin cannot be executed by an unprivileged candidate to bypass RBAC.
4. **Schema Versioning**:
   - `schema_version = 1` will be stamped on all saved queries to facilitate future migrations without silent logic corruption.
5. **No AI / LLMs**:
   - The query builder is 100% deterministic and visual.

