# Redis R1 cache serialization contract

## Scope

R1 covers the core application's generic Redis serializers only. It does not
activate Redis and does not implement tenant-key isolation (R2), distributed
authorization invalidation (R3), outage recovery (R4), or rollout activation
(R5).

The Spring cache namespace is `hirr:cache:v2:`. A serialization-contract
change therefore results in a cache miss rather than deserialization of a
legacy Spring-cache value. Direct Redis keys intentionally retain their own
existing key contracts.

## Contract inventory

| Contract | Producer / consumer | Serializer | Value contract | Evidence |
| --- | --- | --- | --- | --- |
| `hirr_jobs` | `RedisCacheService`, Spring `Cache` callers | Restricted `GenericJackson2JsonRedisSerializer` | `JobDetailDto`; `PageResponse<JobDetailDto>`; nested lists and `LocalDateTime` | `RedisEnabledIntegrationTest` |
| `job_search_filters` | `JobSearchServiceImpl#getFilterSummary` / Spring cache proxy | Restricted `GenericJackson2JsonRedisSerializer` | `JobSearchFilterSummaryDto` | Explicit type registry and serializer tests |
| `husp:search:prefs:user:<id>` | `SearchPreferencesServiceImpl` | Restricted `GenericJackson2JsonRedisSerializer` | `SearchPreferencesDto` | Explicit type registry |
| String-value operational keys | OTP, locks, rate limits, subscription and entitlement paths | `StringRedisTemplate` | Strings / JSON strings / hashes | Not affected by the generic object serializer |

The only approved application types for generic object deserialization are the
three value contracts above plus `PageResponse`. The mapper permits explicit
JDK collection implementations and required Java time types only; it does not
trust application, `java.util`, or `java.time` packages wholesale.

## Transaction semantics

The Redis cache manager remains transaction-aware. `Cache.put` and `evict`
inside a Spring transaction are deferred until commit; rollback does not
publish a pending value. `putIfAbsent` remains an immediate operation by the
Spring Cache contract and is not evidence for deferred-write behavior.

## Verification

The R1 tests cover allowed DTO and collection round trips, rejection of
unknown/unapproved/nested types and malformed payloads, real Redis template and
Spring cache operations, ACL rejection, TTL, namespace isolation, and
transaction commit/rollback/eviction behavior. The disposable runner provisions
an authenticated, loopback-only Redis container and removes only that container
after Maven exits.
