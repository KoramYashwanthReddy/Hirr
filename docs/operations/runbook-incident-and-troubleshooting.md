# Incident Response & Troubleshooting Runbook

## Health & Observability Endpoints

- **Spring Boot Actuator & Prometheus:** Configured via `spring-boot-starter-actuator`, `micrometer-registry-prometheus`, `ProductionHealthIndicator`, and `GatewayHealthIndicator`.
- **Correlation Tracing:** `CorrelationFilter` propagates W3C trace/correlation headers into SLF4J MDC for log correlation without logging raw secrets.

## Common Operational Issues

1. **Redis Cache / Rate-Limit Degradation:**
   - Symptom: `RedisRateLimitService` or `RedisCacheService` fails closed in production or logs connection errors.
   - Rollback (non-prod / emergency): Set `REDIS_ENABLED=false` and `MANAGEMENT_HEALTH_REDIS_ENABLED=false` and restart (see `docs/operations/README.md`). Never flush security keys blindly.
2. **Flyway Migration / Schema Validation Failure (`ddl-auto: validate`):**
   - Symptom: Startup fails with schema validation mismatch.
   - Action: Inspect `flyway_schema_history` and `src/main/resources/db/migration/`; verify `V1_*` scripts against the target DB. Never switch production to `ddl-auto: update`.
3. **Isolated Test Verification Without Polluting Port 5432:**
   - PostgreSQL: `pwsh -File scripts/testing/test-postgres-isolated.ps1 -Tests GrantBoundaryPostgresIntegrationTest`
   - Redis: `pwsh -File scripts/testing/test-redis-isolated.ps1`
4. **Outbound Webhook / SSRF Blocking:**
   - Symptom: `OutboundNetworkSecurityService` logs `SSRF blocked destination ...`.
   - Action: Verify the target URL uses HTTPS on an allowed port (`80, 443, 8080, 8443`) and resolves exclusively to public routable IPs.
