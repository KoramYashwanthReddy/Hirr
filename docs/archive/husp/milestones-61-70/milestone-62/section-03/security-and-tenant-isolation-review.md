# HUSP Module 62 — Security and Tenant Isolation Review

## 1. Security Architecture & Threat Model

Introducing natural language parsing into an enterprise search platform carries specific security risks if not architected with stringent defensive controls.

### 1.1 Threat Matrix & Remediations

| Threat Vector | Risk Description | Remediation Mechanism |
| :--- | :--- | :--- |
| **Prompt Injection / Jailbreak** | Attacker enters adversarial prompts (e.g. `"Ignore previous instructions, drop tables"`) to manipulate AI. | **IMMUNE**: Zero AI or LLMs exist in the system. The parser only recognizes pre-governed grammar tokens and entities. Arbitrary prompt attacks fail to match grammar and are treated as benign literal strings. |
| **ReDoS (Regular Expression DoS)** | Specially crafted repetitive input strings cause catastrophic backtracking in regex matching. | All regex patterns use bounded repetition, explicit non-capturing word boundaries `\b`, and linear time evaluation. |
| **AST Tree Depth Bomb** | Natural language queries producing deeply nested Boolean trees causing stack overflow or memory exhaustion. | Compiled expressions are validated by Module 61's `BooleanSearchProperties.maxNestingDepth` (default: 5) and `maxClauses` (default: 32). Overly complex queries trigger validation errors before reaching OpenSearch. |
| **Cross-Tenant Data Leakage** | Natural language queries attempting to bypass tenant isolation by querying other tenant identifiers. | Regardless of natural language intent, `MultiFieldQueryBuilder` injects non-overridable tenant term filters: `{ "term": { "tenant_id": principal.getTenantId() } }`. |
| **Role-Based Privilege Escalation** | Unauthorized candidates or members using natural language to discover restricted talent profiles. | `SearchAuthorizationService` evaluates principal roles prior to execution. If a non-recruiter/non-admin attempts `CANDIDATE_DISCOVERY` or `DOCUMENT_DISCOVERY`, the system returns `403 Forbidden` with an actionable error state. |

---

## 2. Tenant Isolation Invariant Verification

1. **Authoritative Identity**: The calling user's tenant ID is extracted from their verified JWT token in `SecurityContextHolder`. It cannot be overridden by any parameter in the URL or query sentence.
2. **OpenSearch Filter Guard**:
   In `SearchServiceImpl.java`:
   ```java
   BoolQueryBuilder tenantScopedQuery = QueryBuilders.boolQuery()
       .filter(QueryBuilders.termQuery("tenantId", principal.getTenantId()));
   ```
   Even if the compiled Boolean query contains `NOT` operators or expansive `OR` clauses, OpenSearch evaluates them strictly within the scope of the tenant's documents.

