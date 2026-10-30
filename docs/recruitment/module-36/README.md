# Module 36 — Recruitment Caching, Performance & Resource Optimization

## 1. Executive Summary

Module 36 establishes an evidence-based, enterprise-grade caching, performance optimization, and resource resilience architecture across HirrApp's recruitment subsystem. 

Rather than indiscriminately adding `@Cacheable` annotations across all repositories, Module 36 establishes:
- Strict **Cacheability & Risk Matrix** isolating safe-to-cache operational rollups from high-sensitivity personal/compensation data.
- **Tenant-isolated, versioned cache key namespaces** (`hirr:recruitment:v1:tenant:{tenantId}:...`).
- Bounded TTL policies with $\pm 10\%$ jitter to prevent cache stampedes.
- **Event-driven cache invalidation** (`RecruitmentCacheInvalidationConsumer` in the Consumer Inbox) purging stale tenant views upon domain mutations.
- **Circuit-breaker resilience** guaranteeing 0ms fast-fallback to PostgreSQL if Redis is unavailable or unconfigured.
- **Database index optimizations** (Migration `V109_1` / `schema.sql` Section 99) eliminating sequential table scans across `job_applications`, `interviews`, `job_offers`, and `interview_evaluations`.
- **Frontend debouncing & request deduplication** in the Recruiter Workspace.

