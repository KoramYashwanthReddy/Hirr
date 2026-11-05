# HUSP Module 61 — Logging and Observability

## 1. Observability Framework

HUSP adheres to strict privacy and reliability guidelines established in Modules 55 and 56:
- Zero logging of sensitive recruitment data or personal candidate credentials.
- Sanitized query logging for diagnostic traceability.
- Structured metric capture for Boolean query frequency and error rates.

---

## 2. Structured Log Events

| Event Code | Log Level | Description | Payload Attributes |
| :--- | :--- | :--- | :--- |
| `BOOLEAN_QUERY_PARSED` | `DEBUG` | Successful tokenization and parsing | `tokenCount`, `astDepth`, `clauseCount` |
| `BOOLEAN_QUERY_VALIDATION_FAILED` | `WARN` | Syntax or complexity rejection | `violationType`, `characterOffset`, `reason` |
| `BOOLEAN_FIELD_RESTRICTED` | `WARN` | Attempted unauthorized field search | `fieldQualifier`, `principalRole`, `tenantId` |
| `BOOLEAN_QUERY_TRANSLATED` | `DEBUG` | AST converted to OpenSearch DSL | `entityType`, `hasNegation`, `hasDisjunction` |

---

## 3. Micrometer Metrics

The following metrics are exposed via Spring Boot Actuator (`/actuator/prometheus`):

- `husp_boolean_search_requests_total{outcome="success|invalid_syntax|guardrail_exceeded"}`: Counter tracking Boolean search invocations.
- `husp_boolean_search_parse_latency_seconds`: Timer measuring parsing and AST validation duration.
- `husp_boolean_search_nesting_depth`: Distribution summary tracking query complexity distribution across users.

