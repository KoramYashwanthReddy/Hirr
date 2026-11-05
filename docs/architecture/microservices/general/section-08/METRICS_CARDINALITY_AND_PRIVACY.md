# METRICS CARDINALITY AND PRIVACY POLICY
## Dimension Bounding, Route Normalization, and Sensitive Data Protection

**Module:** 24 — Metrics, Health & SLO Instrumentation  

---

### 1. The Metric Cardinality Risk
In time-series databases like Prometheus, each unique combination of key-value pairs across metric dimensions creates a distinct time-series. If high-cardinality values (user IDs, emails, dynamic entity IDs, UUIDs, auth tokens) are used as metric tags, the number of series explodes exponentially, consuming gigabytes of memory and crashing monitoring agents.

### 2. Tag Normalization Rules

#### Rule 1: HTTP Route Normalization
All request URIs are normalized by `UriTemplateNormalizer` before being applied as `uri` tags:
* `/api/jobs/10492` $\rightarrow$ `/api/jobs/{id}`
* `/api/users/4a5b-6c7d.../skills` $\rightarrow$ `/api/users/{uuid}/skills`
* `/static/assets/app.v2.css` $\rightarrow$ `/static/**`
* Raw query parameters (`?filter=active&token=secret`) are completely stripped.

#### Rule 2: Strict Metric Dimension Whitelist
The following dimensions are explicitly permitted:
* `method`: Standard HTTP methods (`GET`, `POST`, `PUT`, `DELETE`, `PATCH`).
* `status_class`: Standard HTTP status classes (`2xx`, `3xx`, `4xx`, `5xx`, `other`).
* `outcome`: Coarse outcome classifications (`SUCCESS`, `CLIENT_ERROR`, `SERVER_ERROR`, `UNKNOWN`).
* `topic`: Canonical governed Kafka topic names (e.g. `hyrrapp.jobs.lifecycle.v1`).
* `consumer`: Static consumer group or handler names (e.g. `JobSearchConsumer`).
* `operation`: Fixed operational command names (e.g. `get`, `set`, `delete`).

#### Rule 3: Explicitly Prohibited Metric Dimensions
> [!WARNING]
> Never include the following in metric dimensions:
> * User IDs, Email addresses, Phone numbers, Full names.
> * Database IDs, Job IDs, Application IDs, Resume IDs.
> * Event IDs, Transaction IDs, Causation IDs, Trace IDs.
> * JWT tokens, Passwords, Session cookies, Authorization headers.
> * Raw error messages or dynamic exception stack traces.

### 3. Privacy & Secret Hygiene
Metric descriptions and health contributors redact internal datasource credentials, hostnames, and passwords. Connection strings are completely excluded from health check responses.
