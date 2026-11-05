# HUSP Module 61 — Boolean Query Language Specification

## 1. Specification Overview

The HUSP Boolean Query Language provides a formalized grammar for expressing logical recruitment search queries over OpenSearch indices while maintaining strict computational limits, deterministic parsing, and RBAC governance.

---

## 2. Lexical Elements

### 2.1 Terminology & Tokens
- **Keywords / Operators**:
  - `AND`: Conjunction operator.
  - `OR`: Disjunction operator.
  - `NOT`: Negation operator.
- **Grouping Delimiters**:
  - `(`: Open parenthesis (starts sub-expression).
  - `)`: Close parenthesis (ends sub-expression).
- **Phrase Delimiters**:
  - `"`: Standard double quote bounding an exact phrase.
- **Field Qualifier**:
  - `:`: Separates field identifier from value or phrase (e.g., `skill:Java`, `title:"Software Engineer"`).
- **Terms**:
  - Unquoted alphanumeric strings including technical characters (`+`, `#`, `.`, `-`), e.g., `C++`, `C#`, `.NET`, `Node.js`, `Go-lang`.

---

## 3. Query Constructs & Examples

| Construct | Syntax | Example | OpenSearch Semantic |
| :--- | :--- | :--- | :--- |
| **Simple Term** | `word` | `Java` | `multi_match` across default entity fields |
| **Exact Phrase** | `"words..."` | `"Spring Boot"` | `match_phrase` across text fields |
| **Conjunction** | `A AND B` | `Java AND PostgreSQL` | `bool.must([A, B])` |
| **Implicit Conjunction** | `A B` | `Java PostgreSQL` | `bool.must([A, B])` |
| **Disjunction** | `A OR B` | `Kotlin OR Java` | `bool.should([A, B])` (minimum_should_match=1) |
| **Negation** | `A NOT B` | `Java NOT Android` | `bool.must([A]).must_not([B])` |
| **Grouped Subquery** | `(A OR B) AND C` | `(Java OR Kotlin) AND Spring` | Nested `bool.must([should(A, B), must(C)])` |
| **Field Scoped Term** | `field:term` | `skill:Kafka` | `term` or `match` on mapped OpenSearch field |
| **Field Scoped Phrase** | `field:"phrase"` | `title:"Staff Engineer"` | `match_phrase` on mapped OpenSearch field |

---

## 4. Syntax Rules & Prohibited Constructs

1. **Pure Negation Prohibition**:
   - `NOT Java` is illegal because it lacks a positive search root.
   - Every `NOT` clause must accompany at least one positive requirement.
2. **Consecutive Operators**:
   - `Java AND OR Python` is illegal. Binary operators require operands on both sides.
3. **Dangling Operators**:
   - `Java AND` or `OR Python` are illegal.
4. **Empty Sub-expressions**:
   - `Java AND ()` is illegal.
5. **Unclosed Delimiters**:
   - `Java AND "Spring Boot` triggers an unclosed quote exception.
   - `(Java OR Kotlin` triggers an unmatched open parenthesis exception.

