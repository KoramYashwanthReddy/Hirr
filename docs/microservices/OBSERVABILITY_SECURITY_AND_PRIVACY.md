# Observability Security & Privacy Safeguards

### 1. Forbidden Span Attributes & Sensitive Data Filter
`DefaultTracer` automatically strips the following attributes from spans before export:
* `password`, `passwordHash`
* `accessToken`, `refreshToken`, `authorization`
* `cookie`, `setCookie`
* `cvv`, `creditCard`, `secretKey`, `apiKey`

### 2. High-Cardinality Boundary
High-cardinality values must never be used as metric dimensions or span names:
* **Allowed in Span Tags:** `http.method`, `http.route` (template only, e.g. `/api/v1/jobs/{id}`), `http.status_code`, `service.name`.
* **Forbidden as Tag Dimensions:** Raw email addresses, candidate resume text, full Dynamic Job Form answers, raw session tokens.

### 3. Log Redaction
All request paths and parameters logged by `CorrelationFilter` pass through `SensitiveDataRedactor` to strip potential query parameters containing session IDs or authentication keys.\n