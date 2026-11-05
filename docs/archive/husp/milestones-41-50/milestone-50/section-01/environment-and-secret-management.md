# Hirr Unified Search Platform (HUSP) — Module 50: Environment Configuration and Secret Management

## 1. Supported Runtime Profiles

HUSP configuration adheres to Spring Boot externalized configuration standards with environment-specific profiles:

| Profile | Target Environment | Database URL | OpenSearch Engine | Redis Cache | Logging Level |
|---|---|---|---|---|---|
| **`test`** | Hermetic Unit/Integration Testing | In-memory H2 (`jdbc:h2:mem:search_test_db`) | `OPENSEARCH_ENABLED=false` (Local fallback) | Ephemeral / Mock | `INFO` / `WARN` |
| **`dev`** | Local Developer Machine | Local PostgreSQL (`localhost:5432`) | `http://localhost:9200` | `localhost:6379` | `DEBUG` |
| **`prod`** | Staging & Production Container | Cluster PostgreSQL (`postgres-services:5432`) | `http://opensearch-services:9200` | Cluster Redis | `INFO` / JSON Structured |

---

## 2. Configuration Precedence and Property Mapping

Configuration is resolved strictly according to Spring Boot 17-level property resolution hierarchy:
1. Command-line arguments (`--server.port=...`)
2. `SPRING_APPLICATION_JSON`
3. Environment variables (uppercase with underscores, e.g. `JWT_SECRET`, `SPRING_DATASOURCE_URL`)
4. Profile-specific configuration (`application-prod.yaml`, `application-test.yaml`)
5. Packaged application configuration (`classpath:application.yaml`)

### Key Environment Variables

| Property Name | Environment Variable Override | Production Requirement | Default / Fallback Behavior |
|---|---|---|---|
| `server.port` | `SERVER_PORT` / `SEARCH_SERVICE_PORT` | `8088` | Defaults to `8088` |
| `spring.datasource.url` | `SPRING_DATASOURCE_URL` | Explicit JDBC URL | `jdbc:postgresql://postgres-services:5432/hyrrapp_services` |
| `spring.datasource.username` | `SPRING_DATASOURCE_USERNAME` | Explicit DB user | `postgres` |
| `spring.datasource.password` | `SPRING_DATASOURCE_PASSWORD` / `DB_PASSWORD` | **MANDATORY SECRET** | Fails safely if missing in production |
| `hyrrapp.security.jwt.secret` | `JWT_SECRET` | **MANDATORY SECRET** (>= 256 bits) | Fails gate validation if < 32 characters |
| `hyrrapp.services.internal-service-key` | `HYRRAPP_INTERNAL_SERVICE_KEY` | **MANDATORY SECRET** (>= 32 chars) | Fails gate validation if blank |
| `hyrrapp.search.opensearch.enabled` | `OPENSEARCH_ENABLED` | `true` (Clustered) | Defaults to `false` (local fallback) |
| `hyrrapp.search.opensearch.hosts` | `OPENSEARCH_HOSTS` | Cluster endpoint | `http://localhost:9200` |

---

## 3. Secret Hygiene Safeguards

1. **Zero Hardcoded Secrets in Git**: No credentials, private keys, or passwords may be stored in source code or committed YAML files.
2. **Sanitized Health & Telemetry Responses**: Endpoints such as `/actuator/health` and `/api/v1/search/admin/governance/overview` sanitize host URLs, redact authentication tokens, and never expose passwords or secret keys.
3. **Entropy Validation**: `SearchReleaseGateEvaluator` validates that `jwtSecret` has at least 256 bits of entropy (32+ characters) before approving a release.
4. **No Secret Printing in Logs**: Log formatters and exception handlers strictly mask bearer tokens, passwords, and authorization headers (`[REDACTED]`).

