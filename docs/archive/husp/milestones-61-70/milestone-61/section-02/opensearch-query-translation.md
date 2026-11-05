# HUSP Module 61 — OpenSearch Query Translation

## 1. Translation Strategy & AST Compilation

The HUSP `OpenSearchBooleanQueryTranslator` implements `BooleanQueryVisitor<Query>` using the modern, strongly-typed OpenSearch Java Client (`org.opensearch.client.opensearch._types.query_dsl.*`).

**Strict Invariant**: Zero raw JSON or string DSL concatenation is performed, completely eliminating injection vulnerabilities.

---

## 2. AST Node to OpenSearch DSL Mapping

### 2.1 TermNode Translation
- **Field-Qualified (`field:value`)**:
  - Mapped target field determined from `BooleanSearchFieldRegistry` (e.g. `skills` or `skills.keyword`).
  - Generates:
    ```java
    Query.of(q -> q.match(m -> m.field(targetField).query(FieldValue.of(term))))
    ```
- **Unqualified Term**:
  - Generates `multi_match` query querying the canonical searchable fields of the entity (e.g. `title^3.0`, `skills^2.5`, `description^1.0`).

### 2.2 PhraseNode Translation
- **Field-Qualified (`field:"phrase"`)**:
  - Generates `match_phrase` query targeting the specific field:
    ```java
    Query.of(q -> q.matchPhrase(mp -> mp.field(targetField).query(phrase)))
    ```
- **Unqualified Phrase**:
  - Generates `multi_match` with `type(MatchQueryType.Phrase)` across searchable fields.

### 2.3 AndNode Translation
- Partitions children into positive expressions and negated expressions:
  - Positive expressions are added to `bool.must(...)`.
  - Negated expressions (unwrapped from `NotNode`) are added to `bool.must_not(...)`.
  ```json
  {
    "bool": {
      "must": [ { "term_query_a" }, { "term_query_b" } ],
      "must_not": [ { "term_query_c" } ]
    }
  }
  ```

### 2.4 OrNode Translation
- Wraps all translated children in `bool.should(...)` with `minimum_should_match("1")`:
  ```json
  {
    "bool": {
      "should": [ { "term_query_a" }, { "term_query_b" } ],
      "minimum_should_match": "1"
    }
  }
  ```

### 2.5 NotNode Translation
- Standalone or nested `NOT` translates to a `bool.must_not`:
  ```json
  {
    "bool": {
      "must_not": [ { "child_query" } ]
    }
  }
  ```

### 2.6 GroupNode Translation
- Unwraps the inner expression and visits it directly, allowing OpenSearch query nesting to naturally mirror parenthesis groupings.

