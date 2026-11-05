# MODULE 04: REDIS CACHING ENVIRONMENT VALIDATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 04 — Search Development Environment and Dependency Validation  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Redis Configuration & Environment Review

- **Target Engine**: Redis 7 Alpine (`redis:7-alpine`)
- **Container Published Port**: `127.0.0.1:6380:6379`
- **Internal Network**: `hyrrapp-ms-net`
- **Memory Ceiling**: `--maxmemory 256mb` with LRU eviction
- **Durability**: `--appendonly yes`

---

## 2. Port Protection & Non-Interference

The standard Redis port `6379` is protected from developer conflicts:
- Compose binds strictly to `127.0.0.1:6380:6379`.
- Host port scan confirms neither `6379` nor `6380` is occupied on the host.

---

## 3. In-Memory Fallback Validation

In the HirrApp common caching framework (`com.hyrrapp.common.observability.health.HyrrAppObservabilityHealthIndicator`):
- When Redis is offline or not installed, `CacheService` seamlessly routes to an in-memory `ConcurrentHashMap` cache.
- The health contributor reports `IN_MEMORY_FALLBACK` without failing readiness or throwing 500 errors.
- Query execution in `hyrrapp-search-service` runs unaffected.

