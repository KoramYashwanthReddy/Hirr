# HUSP Module 61 — Search Domain Integration

## 1. Domain Pipeline Integration

Module 61 integrates directly into the canonical HUSP search execution pipeline without introducing duplicate endpoints or replacing the existing search architecture:

```
[ HTTP GET /api/v1/search/unified?q=... ]
                   │
                   ▼
     [ UnifiedSearchController ]
                   │
                   ▼
  [ UnifiedSearchRequestValidator ]
     - Detects Boolean syntax (AND, OR, NOT, quotes, parens, field:)
     - Invokes BooleanSearchService.parseAndValidate(query, entityType, principal)
     - Stores AST in ValidatedSearchCriteria.booleanExpression
                   │
                   ▼
       [ UnifiedSearchService ]
                   │
                   ▼
  [ OpenSearchMultiFieldQueryBuilder ]
     - Inspects criteria.getBooleanExpression()
     - Routes to OpenSearchBooleanQueryTranslator
     - Encapsulates translated Query inside root bool.must(lexicalQuery)
     - Applies mandatory tenant isolation in bool.filter(...)
     - Applies soft-deletion filters in bool.must_not(...)
                   │
                   ▼
       [ OpenSearch Cluster ]
```

---

## 2. Compatibility with Facet Filters and Sort Options

1. **Facet Filters**:
   - Location, Company, Work Mode, and Experience filters selected via the left sidebar in the UI are processed as strict `bool.filter(...)` terms.
   - They operate in conjunction with the Boolean query expression.
   - Example: A Boolean query `(Java OR Kotlin) AND Spring` with facet filter `location: "Bengaluru"` results in:
     ```json
     {
       "bool": {
         "must": [
           { /* Translated Boolean Expression: (Java OR Kotlin) AND Spring */ }
         ],
         "filter": [
           { "term": { "tenant_id.keyword": "tenant-001" } },
           { "term": { "location.keyword": "Bengaluru" } }
         ],
         "must_not": [
           { "term": { "visibility.keyword": "DELETED" } }
         ]
       }
     }
     ```

2. **Sorting & Pagination**:
   - Pagination (`page`, `size`) and Sorting (`relevance`, `recent`, `title`) remain fully operational and apply seamlessly to Boolean query search results.

