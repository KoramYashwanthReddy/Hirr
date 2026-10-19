# Production Hardening & Release Validation Checklist

## Core Application & Security
- [x] Spring profile configured (`prod`)
- [x] Externalized secrets (`JWT_SECRET`, `DB_PASSWORD`, `GOOGLE_CLIENT_SECRET`, `MICROSOFT_CLIENT_SECRET`)
- [x] Actuator health & readiness/liveness probes active (`/actuator/health/liveness`, `/actuator/health/readiness`)
- [x] Public probes separated from administrative diagnostics (`/actuator/**` restricted to `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`)
- [x] Micrometer metrics enabled
- [x] HTTP request correlation tracing (`X-Request-ID`, MDC)
- [x] Security headers & CORS restricted
- [x] Rate limiting configured (100 req/min general, 15 req/min auth)
- [x] HikariCP connection pool tuned (`HIKARI_MAX_POOL_SIZE: 20`, `min-idle: 5`)
- [x] Graceful shutdown configured (`30s` timeout)
- [x] Multi-stage non-root Dockerfile & container memory tuning (`-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0`)
- [x] Container orchestration environment variables configured (`docker-compose.yml`)

## Calendar & Scheduling Readiness (Module 17)
- [x] Calendar subsystem health indicator implemented (`CalendarHealthIndicator`)
- [x] Background reminder scheduler crash recovery verified (`recoverStaleProcessingReminders()`)
- [x] Database migrations verified (`V29_1` through `V37_1`)
- [x] Database DDL schema fully aligned with entity models in `schema.sql`
- [x] Production SQL initialization mode configured to `never` with environment override
- [x] External calendar OAuth credentials externalized and encrypted at rest (`TokenEncryptionService`)
- [x] Optional external providers (Google/Microsoft) do not block core scheduling when unconfigured
- [x] Candidate & recruiter tenant isolation enforced across all calendar and interview endpoints
- [x] Transactional integrity established between `interviews` and `calendar_events`
- [x] Disaster recovery & table-specific backup procedures documented in `docs/backup-recovery.md`