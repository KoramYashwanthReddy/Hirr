# Module 65 — Multi-Criteria Query Composition

## 1. Composition Mechanics
Multi-criteria composition allows users to define compound filter expressions combining multiple rules and groups across diverse dimensions.

## 2. Combinator Semantics
- **AND Composition**:
  - Requires all child rules and child groups within the group to match.
  - Compiles to space/AND separated clauses: `(clause1 AND clause2)`.
- **OR Composition**:
  - Requires at least one child rule or child group to match.
  - Compiles to OR separated clauses: `(clause1 OR clause2)`.
- **Negation / Exclusion**:
  - Inverting a rule: compiles to `NOT field:"value"`.
  - Inverting a group: compiles to `NOT (group_expression)`.

## 3. Query Integration with Keyword Search
The composition engine combines the user's primary search text (from Module 61 Boolean search or Module 62 natural language search) with the compiled dynamic filters:
```
(User Keyword Query) AND (Compiled Dynamic Filter Expression)
```
If only dynamic filters are active without a keyword query, the compiled dynamic filter expression executes directly.
If no filters are applied, the query executes as-is or as `*`.

