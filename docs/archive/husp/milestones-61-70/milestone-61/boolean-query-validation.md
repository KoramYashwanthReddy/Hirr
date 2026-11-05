# HUSP Module 61 — Boolean Query Validation and Guardrails

## 1. Overview of Validation Architecture

Query validation occurs in two discrete stages to protect backend services from resource exhaustion, malformed syntax, and unauthorized field exploration:

1. **Syntactic Validation**: Conducted during tokenization and parsing (lexer errors, unexpected tokens, unbalanced parentheses, unclosed quotes).
2. **Semantic & Complexity Validation**: Conducted on the resulting AST by `BooleanQueryValidator`.

Any violation results in a `BooleanQueryValidationException`, which is mapped to an HTTP 400 Bad Request with field `"query"` and an actionable, user-friendly error message.

---

## 2. Guardrails & Limits

Configured in `BooleanQueryProperties`:

| Guardrail Parameter | Limit | Enforcement Point | Failure Message |
| :--- | :--- | :--- | :--- |
| `maxQueryLength` | 200 chars | Tokenizer pre-check | `Search query exceeds maximum allowed length of 200 characters` |
| `maxTokens` | 30 tokens | Tokenizer output | `Query exceeds maximum allowed tokens limit (30)` |
| `maxNestingDepth` | 5 levels | Validator AST walk | `Query nesting exceeds maximum depth of 5 levels` |
| `maxOrClauses` | 10 clauses | Validator AST walk | `Query exceeds maximum allowed OR disjunctions (10)` |
| `maxNotClauses` | 5 clauses | Validator AST walk | `Query exceeds maximum allowed NOT negations (5)` |
| `maxFieldPredicates`| 10 qualifiers | Validator AST walk | `Query exceeds maximum allowed field qualifiers (10)` |

---

## 3. Semantic Invariant Rules

### 3.1 Pure Negation Prohibition
- If the root of the query is a `NotNode` or if an `AndNode` contains only `NotNode` children (e.g. `NOT Java` or `NOT Java AND NOT Python`), the query is rejected:
  > *"Pure negation queries are not supported. Query must include at least one positive search requirement."*
- Pure negations against distributed Lucene indices require full inverse table scans, leading to severe cluster degradations.

### 3.2 Unknown or Unmapped Field Qualifiers
- If a query specifies a field prefix (e.g. `foo:bar` or `salary:>100000`), the validator checks against `BooleanSearchFieldRegistry`.
- If unmapped:
  > *"Field qualifier 'foo' is not supported for search."*

### 3.3 Restricted Field Authorization
- If a field is restricted (e.g., candidate-specific fields such as `experience` or `title` queried by an unauthorized user):
  > *"Access to field qualifier 'title' is restricted for your role."*

