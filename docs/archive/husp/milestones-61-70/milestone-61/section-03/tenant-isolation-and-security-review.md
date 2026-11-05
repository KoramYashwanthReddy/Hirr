# HUSP Module 61 — Tenant Isolation and Security Review

## 1. Security Invariant Verification

In multi-tenant enterprise search, a catastrophic vulnerability occurs if user-supplied logical operators (specifically `NOT` or `OR`) can escape query scoping or negate platform-level security filters (e.g., executing `NOT tenant_id:other-tenant` or `Java OR tenant_id:*`).

Module 61 enforces architectural and cryptographic guarantees against these vectors:

---

## 2. Invariant Proofs & Protections

### 2.1 Complete Architectural Separation of Filters vs. Query
In `OpenSearchMultiFieldQueryBuilder`:
```java
BoolQuery.Builder rootBool = new BoolQuery.Builder();

// 1. Mandatory Tenant Isolation (FILTER context — cannot be overridden by user query)
rootBool.filter(Query.of(q -> q.term(t -> t.field("tenant_id.keyword").value(principal.getTenantId()))));

// 2. Mandatory Soft-Deletion Boundary (MUST_NOT context)
rootBool.mustNot(Query.of(q -> q.term(t -> t.field("visibility.keyword").value("DELETED"))));

// 3. User Boolean Logical Expression (MUST context)
Query userExpressionQuery = booleanTranslator.translate(criteria.getBooleanExpression(), entityType);
rootBool.must(userExpressionQuery);
```

#### Mathematical Guarantee:
- A user query expression `(A NOT B)` translated inside `rootBool.must(...)` evaluates strictly within documents that **first** satisfy `filter(tenant_id == principal.tenantId)` and `must_not(visibility == DELETED)`.
- A user negation (`NOT B`) only excludes documents matching `B` from the user's candidate set. It can never expand the search boundary beyond the tenant.

### 2.2 ReDoS (Regular Expression Denial of Service) Immunity
- The tokenizer does not employ complex backtracking regexes.
- Token scanning uses simple sequential character pointer advancement ($O(N)$ with $N \le 200$).

### 2.3 Injection Immunity
- No string concatenation into JSON DSL or Elasticsearch query templates.
- All OpenSearch structures are instantiated via strongly-typed Java Client builders with parameterized `FieldValue`.

### 2.4 RBAC Field Governance
- Fields restricted to recruiters/administrators (e.g. `experience`, `education` on candidates) are verified against the authenticated `SearchPrincipal`.
- General users attempting restricted field predicates receive HTTP 400 Bad Request.

