# HirrApp Unified Search Platform (HUSP) — Module 63
## Boolean Abstract Syntax Tree (AST) Integration Architecture

### 1. Integration Strategy
Rather than maintaining a separate search pipeline for visual query builder queries, Module 63 directly interfaces with Module 61's Boolean Query Parser and AST Engine (`com.hyrrapp.search.booleanquery`).

```mermaid
flowchart LR
    UI[Structured Condition Tree] -->|Compiler| BQ[Canonical Boolean Query String]
    BQ -->|parseToAst()| PARSER[BooleanQueryParser]
    PARSER -->|Generates| AST[BooleanExpressionNode AST]
    AST -->|translateToOpenSearch()| OS[OpenSearch QueryBuilder DSL]
    OS -->|Executes against| CLUSTER[(OpenSearch Cluster)]
```

### 2. The `parseToAst` Bridge
In `BooleanSearchService.java`, Module 63 introduced the formal AST generation method:

```java
/**
 * Module 63 Integration: Exposes AST generation for visual query builder compilation and preview.
 */
public BooleanExpressionNode parseToAst(String rawQuery) {
    if (rawQuery == null || rawQuery.trim().isEmpty()) {
        return null;
    }
    return parser.parse(rawQuery);
}
```

This guarantees:
1. **Single Source of Truth**: The query builder string format is verified against the actual parser that executes queries in production.
2. **Syntax Conformity**: Any edge case in field naming, quote escaping, or operator precedence is parsed identically whether entered manually in the search bar or built visually in the modal.
3. **Zero Divergence**: Result scoring, highlighting, and relevance weights behave consistently across both interfaces.

### 3. Syntax Mapping Matrix

| Query Builder Operator | Target Field Type | Compiled Boolean Token Format | AST Node Class |
| :--- | :--- | :--- | :--- |
| `EQUALS` | `TEXT` / `MULTI_VALUE` | `field:"value"` | `FieldQueryNode` |
| `NOT_EQUALS` | `TEXT` / `NUMBER` | `NOT field:"value"` | `NotQueryNode(FieldQueryNode)` |
| `CONTAINS` | `TEXT` / `MULTI_VALUE` | `field:"value"` | `FieldQueryNode` |
| `NOT_CONTAINS` | `TEXT` / `MULTI_VALUE` | `NOT field:"value"` | `NotQueryNode(FieldQueryNode)` |
| `STARTS_WITH` | `TEXT` / `LOCATION` | `field:"value*"` | `PrefixQueryNode` |
| `GREATER_THAN` | `NUMBER` / `DATE` | `field:>value` | `RangeQueryNode` |
| `GREATER_THAN_OR_EQUAL` | `NUMBER` / `DATE` | `field:>=value` | `RangeQueryNode` |
| `LESS_THAN` | `NUMBER` / `DATE` | `field:<value` | `RangeQueryNode` |
| `LESS_THAN_OR_EQUAL` | `NUMBER` / `DATE` | `field:<=value` | `RangeQueryNode` |
| `BETWEEN` | `NUMBER` / `DATE` | `field:[val1 TO val2]` | `RangeQueryNode` |
| `EXISTS` | Any | `_exists_:field` | `ExistsQueryNode` |
| `NOT_EXISTS` | Any | `NOT _exists_:field` | `NotQueryNode(ExistsQueryNode)` |

### 4. Verification Evidence
During the execution of `AdvancedSearchQueryBuilderTest.testNestedGroupsAndAstIntegration`, a complex multi-condition nested query with mixed combinators and range operators compiled to:
```text
(skills:"Java" AND skills:"Spring Boot") AND experience:>=3
```
This was submitted to `BooleanSearchService.parseToAst(...)` and returned an `AndQueryNode` containing two child nodes: an inner `AndQueryNode` for the skills conditions and a `RangeQueryNode` for experience. The AST was verified as non-null, valid, and immediately translatable to OpenSearch compound `bool` queries.

