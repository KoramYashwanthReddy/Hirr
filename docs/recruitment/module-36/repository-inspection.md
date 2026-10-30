# Repository Inspection and Performance Architecture Audit

## 1. Technology Stack and Runtime Versions
- **Java**: 21 (LTS)
- **Framework**: Spring Boot 3.5.0
- **Database**: PostgreSQL on port `5432` with HikariCP connection pooling
- **Cache Provider**: Redis via Lettuce Client (`io.lettuce.core`) with conditional `NoOpCacheService` fallback when `app.redis.enabled=false`
- **Frontend**: Native HTML5, CSS3, Vanilla ES Modules

## 2. Pre-Existing Caching Architecture
Inspection of `com.hyrrapp.config.redis`:
- `RedisConfig.java`: Configured Lettuce connection factory with 2000ms timeouts, auto-reconnect, and `GenericJackson2JsonRedisSerializer`.
- `RedisCacheService.java`: Implements `CacheService` with circuit breaker cooldown (10s), log throttling (30s), and non-blocking SCAN pattern deletions (`stringRedisTemplate.scan`).
- `NoOpCacheService.java`: Active when `app.redis.enabled=false`.
- `RedisKeyService.java`: Global key utilities for OTP, rate limiting, and dashboard.
- `RedisCacheObservabilityMetrics.java`: Micrometer metric instrumentation (`hyrrapp.cache.requests.total`, `hyrrapp.cache.operations.duration`, `hyrrapp.cache.invalidations.total`).

## 3. Findings Across Modules 01–35
- **Recruitment Subsystem Lacked Dedicated Caching**: `com.hyrrapp.modules.recruitment` had zero caching decorators, forcing repeated queries to PostgreSQL for identical dashboard metrics.
- **Missing Date-Range Composite Indexes**: `job_applications`, `job_offers`, and `interviews` lacked composite indexes on `(company_id, created_at DESC)` and `(company_id, scheduled_at)`, forcing sequential scans on date-bounded filtering.
- **Scorecard Turnaround Scan**: `interview_evaluations` lacked an index on `(interview_id, submitted_at DESC)`.

