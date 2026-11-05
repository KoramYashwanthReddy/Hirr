# Module 65 — Integration with Modules 61 to 64

## 1. Unified Integration Architecture
Module 65 functions as an integrated synthesis across the search query enhancement modules:

| Module | Functional Integration with Module 65 |
| :--- | :--- |
| **Module 61: Boolean Search** | Dynamic filter groups compile into canonical Module 61 Boolean tokens. `BooleanSearchService.parseToAst(...)` validates all compiled expressions before execution. |
| **Module 62: Natural Language** | Extracted entities from deterministic natural language sentences (locations, skills, work modes) seamlessly populate dynamic filter fields. |
| **Module 63: Query Builder** | Reuses `QueryBuilderOperator` and `LogicalCombinator`. Filter trees can be persisted into `search_saved_queries` with `schema_version = 1`. |
| **Module 64: Context-Aware Search** | Dynamic filter selections participate in the active session context (`SearchSessionContext`). Contextual refinements (e.g., "in Hyderabad") modify dynamic filter rules without destroying unrelated query terms. |

## 2. Invariant Verification
The Maven test suite executes all tests across Modules 61, 62, 63, 64, and 65 concurrently, certifying zero regressions and complete architectural unity.

