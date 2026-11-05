# Module 65 — Dynamic Filter Architecture

## 1. Architectural Model & Layered Design
Module 65 establishes a server-governed dynamic filtering and query composition subsystem layered directly atop the canonical HUSP query processing pipeline:

```
[ Frontend Filter UI / REST API Client ]
                 │
                 ▼
[ DynamicFilterController (/api/v1/search/filters/*) ]
                 │
                 ▼
[ DynamicFilterService / DefaultDynamicFilterService ]
         │                               │
         ▼                               ▼
[ Metadata Registry ]          [ DynamicFilterCompositionEngine ]
(Domain Field Governance &      (Tree Validation, Depth Guardrails,
 Role Masking)                   Dual Preview, Module 61 AST Verification)
                                         │
                                         ▼
                               [ SearchService ]
                               (OpenSearch Execution,
                                Tenant Isolation & RBAC)
```

## 2. Core Components
1. **DynamicFilterMetadataRegistry**:
   - Maintains canonical filter definitions for `JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`.
   - Maps external logical field names to OpenSearch internal mappings.
   - Enforces role-based masking of compensation and applicant pipeline attributes.
2. **DynamicFilterCompositionEngine**:
   - Enforces complexity guardrails: Max depth = 5, Max total rules = 32.
   - Generates human-readable preview strings.
   - Compiles filter trees into canonical Boolean query strings.
   - Verifies AST parseability via `BooleanSearchService.parseToAst(...)`.
   - Combines user keyword queries with compiled filter trees: `(rawQuery) AND (compiledFilter)`.
3. **DefaultDynamicFilterService**:
   - High-level coordinator managing discovery, validation, preview, and execution.
   - Aggregates dynamic facet buckets from the underlying search engine.

