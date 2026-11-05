# MODULE 03: REDIS CACHING INFRASTRUCTURE CONFIGURATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 03 — Search Infrastructure and Environment Configuration  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Role of Redis in Search Architecture

Redis 7 serves as the **low-latency cache and session coordination tier** for HUSP:
1. **Search Query Result Caching**: Short-lived caching (TTL 300 seconds) of expensive faceted aggregation queries and multi-filter count results.
2. **Typeahead & Autocomplete Prefix Cache**: Ultra-fast retrieval of common suggestion dictionaries and frequent search prefix trees.
3. **User Search Session Context**: Temporary storage of active query filters and pagination cursors.
4. **Rate Limiting & Anti-Scraping**: Sliding-window request throttling on public search endpoints.

---

## 2. Container Configuration & Port Protection

```yaml
  redis-services:
    image: redis:7-alpine
    container_name: hyrrapp-services-redis
    networks:
      - hyrrapp-ms-net
    ports:
      - "127.0.0.1:6380:6379"
    volumes:
      - hyrrapp_services_redisdata:/data
    command: ["redis-server", "--appendonly", "yes", "--maxmemory", "256mb"]
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 10s
      timeout: 5s
      retries: 5
      start_period: 5s
    restart: unless-stopped
```

### Key Operational Settings:
- **Host Port Protection**: Exposed on `127.0.0.1:6380` to protect default host port `6379` from developer conflicts.
- **Memory Ceiling**: Enforces `--maxmemory 256mb` with `volatile-lru` eviction policy to prevent memory exhaustion.
- **Durability**: `--appendonly yes` guarantees persistence of cached indices and metrics across container restarts.

---

## 3. Cache Keyspace Conventions

All search-related Redis keys follow strict hierarchical naming schemas:
- `hyrrapp:search:query:{hash}` (TTL: 300s) — Cached global search responses.
- `hyrrapp:search:facets:{hash}` (TTL: 600s) — Cached facet bucket counts.
- `hyrrapp:search:suggest:{prefix}` (TTL: 1800s) — Typeahead suggestion lists.
- `hyrrapp:search:ratelimit:{ip_or_user}` (TTL: 60s) — Sliding window request counters.

---

## 4. In-Memory Fallback Invariant

If the Redis container is stopped, unreachable, or disabled via `REDIS_ENABLED=false`:
- The application automatically falls back to an in-memory concurrent map cache implementation (`HyrrAppObservabilityHealthIndicator` reports `IN_MEMORY_FALLBACK`).
- Search query execution continues uninterrupted without throwing 500 Internal Server Errors.

