# HUSP Module 65 — Prerequisite and Architectural Audit
## Advanced Dynamic Filters and Multi-Criteria Query Composition

### 1. Executive Summary

As required by **Module 65 — Advanced Dynamic Filters and Multi-Criteria Query Composition**, this audit inspects the HirrApp Unified Search Platform (HUSP) codebase across Modules 1–64 to identify existing filtering mechanisms, field definitions, facet aggregations, query models, abstract syntax tree (AST) implementations, security invariants, and frontend components before beginning implementation.

The goal is to extend the existing search filtering architecture and seamlessly integrate with Modules 61–64 without creating duplicate filtering engines, redundant Boolean parsers, or fragmented search state.

---

### 2. Inventory of Existing Filtering and Facet Components

#### 2.1. Server-Side Filter Field Registry and OpenSearch Mappings (Module 22)
- **`com.hyrrapp.search.navigation.SearchFilterFieldRegistry`**:
  - Maintains a server-controlled allowlist of structured filter fields mapped directly to verified OpenSearch index paths (e.g. `attributes.workMode`, `attributes.employmentType`, `attributes.experienceLevel`, `attributes.location`, `attributes.skills`, `attributes.salaryMin`, `attributes.salaryMax`, `attributes.industry`, `attributes.status`).
  - Supported types: `KEYWORD_ENUM`, `STRING`, `INTEGER`, `LONG_ID`, `BOOLEAN`, `DATE_RANGE`.
  - Supported operators in `SearchFilterOperator`: `EQ`, `NEQ`, `IN`, `NIN`, `GT`, `GTE`, `LT`, `LTE`, `BETWEEN`, `EXISTS`, `NOT_EXISTS`.
- **`com.hyrrapp.search.navigation.SearchFacetRegistry`**:
  - Defines canonical aggregation facets across entity types (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`).
  - Provides terms aggregations for `workMode`, `employmentType`, `experienceLevel`, `department`, `location`, `industry`, `documentCategory`.

#### 2.2. Query Builder Field & Operator Registry (Module 63)
- **`com.hyrrapp.search.querybuilder.QueryBuilderFieldRegistry`**:
  - Provides a single source of truth for searchable attributes across `JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`, and `UNIVERSAL`.
  - Enforces role-based masking: privileged fields (such as `salaryExpectation`, `noticePeriod`, `candidateStatus`) require `RECRUITER` or `ADMIN` roles and are stripped from unprivileged callers.
- **`com.hyrrapp.search.querybuilder.QueryBuilderOperator`**:
  - Implements 17 typed operators (`EQUALS`, `NOT_EQUALS`, `CONTAINS`, `NOT_CONTAINS`, `STARTS_WITH`, `GREATER_THAN`, `GREATER_THAN_OR_EQUAL`, `LESS_THAN`, `LESS_THAN_OR_EQUAL`, `BETWEEN`, `IN`, `NOT_IN`, `CONTAINS_ALL`, `CONTAINS_ANY`, `EXCLUDES`, `EXISTS`, `NOT_EXISTS`).
- **`ConditionGroupDto` & `ConditionRuleDto`**:
  - Hierarchical tree structure supporting recursive logical combinators (`AND`, `OR`), condition-level and group-level negation (`NOT`), and range bounds.

#### 2.3. Boolean Search AST & OpenSearch Translation (Module 61)
- **`com.hyrrapp.search.booleanquery.*`**:
  - `BooleanExpressionNode`, `AndNode`, `OrNode`, `NotNode`, `TermNode`, `PhraseNode`, `RangeQueryNode`, `ExistsQueryNode`.
  - `BooleanSearchService.parseToAst(rawQuery)`: Exposes verified syntax tree generation.
  - `OpenSearchBooleanQueryTranslator`: Translates AST nodes into OpenSearch `QueryBuilder` filters with highlight and scoring preservation.

#### 2.4. Natural-Language Entity Extraction & Structured Query Models (Module 62)
- **`com.hyrrapp.search.naturallanguage.*`**:
  - `DeterministicNaturalLanguageParser`: Extracts skills, job titles, locations, experience conditions, work modes, and search domains without probabilistic or AI models.
  - `ExperienceConditionDto` & `ExperienceOperator`: Strongly typed numerical experience ranges (`EXACT`, `GREATER_THAN_OR_EQUAL`, `GREATER_THAN`, `LESS_THAN`, `BETWEEN`).

#### 2.5. Context-Aware Query Interpretation & Multi-Turn Refinements (Module 64)
- **`com.hyrrapp.search.context.*`**:
  - `ContextualRefinementClassifier`: Detects refinement operations (`ADD`, `REMOVE`, `EXCLUDE`, `REPLACE`, `NARROW`, `BROADEN`, `FILTER`, `CLEAR_FILTER`, `RESET`, `RESTORE`).
  - `DeterministicSearchContextMergeEngine`: Merges follow-up filter criteria into active session context without destroying unrelated query conditions.
  - `search_session_contexts` & `search_session_context_snapshots`: Persistent PostgreSQL tables managing session context lifecycle and version rollback.

#### 2.6. Client-Side Search State & Interaction Management (Module 35)
- **`frontend/app/user/search/search-state.js` (`SearchStateManager`)**:
  - Manages client-side query, active domain, filters (location, workMode, company, experience, facets), sort, and pagination.
  - Coordinates URL parameter serialization and popstate browser navigation.

---

### 3. Gap Analysis for Module 65

| Capability Requirement | Existing Status in Codebase | Module 65 Architecture Strategy |
| :--- | :--- | :--- |
| **Dynamic Filter Metadata Discovery** | Hardcoded filters in UI sidebar; metadata endpoint existed for query builder but not tailored for dynamic facet controls. | Implement `/api/v1/search/filters/definitions?domain={domain}` returning field metadata, supported operators, pre-populated enum values, multi-select flags, range support, and role-based permissions. |
| **Multi-Criteria Filter Group Composition** | Query builder supported tree nodes, but sidebar filters were flat key-value pairs. | Introduce `DynamicFilterGroupDto` and `DynamicFilterRuleDto` enabling users to compose multi-criteria AND/OR/NOT filter trees directly from the filtering interface. |
| **Filter Dependencies** | Domain switch cleared filters, but no explicit dependent filter hierarchy. | Add dynamic filter dependency definitions (e.g., Domain -> Category -> Subcategory / Country -> City) that automatically invalidate incompatible child selections. |
| **Live Facet Re-computation with Multi-Criteria** | Facets were computed on base queries, but multi-criteria nested groups need post-filter aggregation recalculation. | Extend facet computation service to execute dynamic compound post-filters while computing accurate bucket counts. |
| **Integration across Modules 61–64** | Modules 61–64 functioned independently in AST, NLP, Query Builder, and Context layers. | Unify multi-criteria filter composition so that Boolean searches (Mod 61), NLP criteria (Mod 62), visual queries (Mod 63), and conversational refinements (Mod 64) all compile into the same canonical filter tree. |
| **Frontend Dynamic Filter Experience** | Basic static sidebar filters. | Build dynamic filter drawer & controls with chip indicators, individual condition dismissal, range inputs, multi-select pills, and AND/OR grouping controls in `search.html`, `search.css`, and `search.js`. |

---

### 4. Architectural Boundaries and Non-Negotiable Invariants

1. **Zero AI / Machine Learning / LLMs**: All filter validation, dependency resolution, and query composition must be 100% deterministic and rule-based.
2. **Backend Authority**: Frontend discovers filters dynamically; clients are strictly forbidden from passing arbitrary OpenSearch field paths or raw Lucene/OpenSearch query DSL.
3. **Multi-Tenant Boundary**: Every filter query and facet aggregation must strictly bind to `tenant_id`. Cross-tenant facet leakage is strictly prevented.
4. **Execution-Time Security Revalidation**: Stored filter configurations (e.g. in saved queries) cannot bypass current user permissions. Privileged fields are revalidated against the caller's active role on every search execution.
5. **No Duplicate Parsers**: Composed filter expressions must translate into canonical Module 61 Boolean AST expressions and OpenSearch `QueryBuilder` filters.

