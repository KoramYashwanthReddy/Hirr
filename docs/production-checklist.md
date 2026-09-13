# Production Hardening Checklist

- [x] Spring profile configured (`prod`)
- [x] Externalized secrets (`JWT_SECRET`, `DB_PASSWORD`)
- [x] Actuator health & readiness/liveness probes active
- [x] Micrometer metrics enabled
- [x] HTTP request correlation tracing (`X-Request-ID`, MDC)
- [x] Security headers & CORS restricted
- [x] Rate limiting configured
- [x] HikariCP connection pool tuned
- [x] Graceful shutdown configured (`30s` timeout)
- [x] Multi-stage non-root Dockerfile & `.dockerignore` created
- [x] Comprehensive documentation under `docs/`