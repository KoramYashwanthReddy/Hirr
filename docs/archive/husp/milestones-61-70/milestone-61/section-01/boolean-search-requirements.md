# HUSP Module 61 — Boolean Search Requirements

## 1. Executive Summary & Objective

In Hirr Unified Search Platform (HUSP), recruitment professionals and enterprise users require high-precision query construction capabilities beyond unstructured keyword bags. 

Module 61 introduces **Advanced Boolean Search and Query Operators**, providing:
- Logical connective operators (`AND`, `OR`, `NOT`).
- Sub-expression grouping with parentheses `(` and `)`.
- Exact phrase matching with double quotes `"..."`.
- Field-scoped targeting (`field:value`).
- Strict syntax validation and complexity guardrails.
- Deterministic Abstract Syntax Tree (AST) compilation into OpenSearch DSL (`bool.must`, `bool.should`, `bool.must_not`).
- Strict security invariants: User queries can never negate or bypass mandatory tenant isolation or lifecycle soft-deletion boundaries.

---

## 2. Functional Requirements

### FR-01: Core Logical Connectives
- The platform MUST support `AND`, `OR`, and `NOT` operators.
- Operators MUST be case-insensitive (`AND`, `and`, `And` are treated identically).
- Adjacent terms without an explicit connective MUST default to implicit `AND` (e.g., `Java Spring` is interpreted as `Java AND Spring`), guaranteeing 100% backward compatibility for legacy queries.

### FR-02: Grouping and Sub-Expressions
- Queries MUST support arbitrary nested grouping using parentheses `(` and `)`.
- Nested expressions inside parentheses MUST evaluate with highest precedence.
- Unmatched or empty parentheses (`(Java OR )`, `Java AND ()`) MUST be rejected with a 400 Bad Request descriptive validation error.

### FR-03: Exact Phrase Search
- Phrases enclosed in standard double quotes (`"..."`) MUST be preserved as single semantic units and compiled to OpenSearch `match_phrase` queries.
- Technical tokens inside phrases MUST NOT be split.
- Unclosed quotes MUST trigger an explicit validation error explaining the exact offset of the missing quote.

### FR-04: Governed Field-Specific Searching
- Queries MAY contain field qualifiers using the syntax `field:value` or `field:"exact value"`.
- Permitted fields MUST be checked against a strict whitelist per entity domain (`CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`).
- Sensitive or internal fields (e.g. `tenantId`, `deleted`, `passwordHash`, `salary`, `ssn`) MUST NEVER be searchable via field prefixes.
- Role-based field governance MUST restrict candidate-specific fields (e.g., `experience`, `location`, `title`) to authorized roles (`RECRUITER`, `COMPANY_ADMIN`, `SYSTEM_ADMIN`).

### FR-05: Non-Pure-Negation Invariant
- Pure negation queries (e.g., `NOT Android`, `NOT (Python OR Ruby)`) MUST be rejected during validation. OpenSearch execution of pure `must_not` without a positive match root is unsafe and computationally expensive across millions of documents.

---

## 3. Non-Functional Requirements

### NFR-01: Query Complexity Guardrails
- **Max Query Length**: 200 characters.
- **Max Token Count**: 30 lexical tokens.
- **Max Nesting Depth**: 5 levels of parenthesis nesting.
- **Max Disjunctions (`OR` clauses)**: 10 disjunctions per query to prevent combinatorial explosion.
- **Max Negations (`NOT` clauses)**: 5 negations per query.
- **Max Field Predicates**: 10 field qualifiers per query.

### NFR-02: Deterministic Performance & Resource Protection
- Lexical scanning and AST construction MUST execute in sub-millisecond time ($O(N)$ with respect to query length).
- No exponential backtracking or unbounded regular expressions (ReDoS-safe lexer).

### NFR-03: Security & Multi-Tenant Isolation
- The Boolean query logical expression MUST be isolated inside an inner `bool.must` container within the overall query builder.
- Mandatory tenant isolation (`tenant_id.keyword == principal.tenantId`), visibility lifecycle (`visibility != DELETED`), and user facet filters MUST remain in top-level `filter` clauses, ensuring user-supplied `NOT` operators cannot bypass tenant security boundaries.

### NFR-04: Backward Compatibility
- Plain keyword queries lacking Boolean operators (e.g., `Senior Java Developer`) MUST continue to execute with identical relevance scoring and tokenization matching as in Modules 1–60.

