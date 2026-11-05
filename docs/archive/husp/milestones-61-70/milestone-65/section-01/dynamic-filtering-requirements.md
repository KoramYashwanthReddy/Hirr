# Module 65 — Dynamic Filtering Requirements Specification

## 1. System Overview & Purpose
The HirrApp Unified Search Platform (HUSP) requires a deterministic, metadata-driven dynamic filtering capability that allows authorized users across domains (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`, `UNIVERSAL`) to discover supported filters dynamically and compose multi-criteria queries.

## 2. Core Functional Requirements
1. **Dynamic Filter Discovery**:
   - Clients must never hardcode field lists or supported comparison operators.
   - The backend metadata registry dynamically publishes authorized filter definitions (`/api/v1/search/filters/definitions`).
2. **Supported Filter Field Types**:
   - `TEXT`: `EQUALS`, `CONTAINS`, `STARTS_WITH`, `EXACT_PHRASE`.
   - `NUMERIC`: `EQUALS`, `GREATER_THAN_OR_EQUAL`, `LESS_THAN_OR_EQUAL`, `BETWEEN`.
   - `DATE`: `EQUALS`, `AFTER`, `BEFORE`, `BETWEEN`.
   - `MULTI_VALUE`: `CONTAINS_ALL`, `CONTAINS_ANY`, `EXCLUDES`.
   - `LOCATION`: `EQUALS`, `CONTAINS`, `STARTS_WITH`, `WITHIN`.
   - `BOOLEAN`: `EQUALS`, `IS_TRUE`, `IS_FALSE`.
   - `ENUM`: `EQUALS`, `CONTAINS_ANY`, `EXCLUDES`.
3. **Multi-Criteria Query Composition**:
   - Multiple filters can be combined using logical combinators `AND` and `OR`.
   - Support for nested filter groups up to depth 5.
   - Support for negation / exclusion filters at both rule and group level.
4. **Integration with Canonical Architecture**:
   - Complies with Module 61 Boolean AST syntax.
   - Extends Module 62 natural language search.
   - Persists filter trees in Module 63 saved queries.
   - Interoperates with Module 64 session search context.
   - Seamlessly integrates with Module 22 facet counts.

## 3. Strict Scope & Security Constraints
- **ZERO AI/LLM components**: All filtering, rule compilation, and translation are 100% deterministic.
- **Tenant Isolation**: Mandatory tenant filtering on all multi-tenant documents.
- **Role-Based Access Control**: Sensitive fields (`salaryMin`, `salaryMax`, `salaryExpectation`, `noticePeriod`, `candidateStatus`) are masked and restricted to authorized recruiters and administrators.

