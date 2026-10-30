# Cache & Redis Security Architecture

## 1. Multi-Tenant Cache Key Namespacing
To prevent cross-tenant data contamination in shared Redis clusters, all cache keys are strictly prefixed with the tenant identifier:

```
recruitment:tenant:{companyId}:jobs:{jobId}
recruitment:tenant:{companyId}:applications:{applicationId}
recruitment:tenant:{companyId}:analytics:funnel
```

---

## 2. Cache Invalidation & Stale Authorization
- When an entity's permissions or tenant associations change, associated cache keys are evicted immediately via `@CacheEvict`.
- Authentication tokens and security permissions are **never** cached in Redis without strict TTLs (maximum 5 minutes) to avoid stale revocation issues.

---

## 3. Serialization & Sensitive Data Masking
- Redis serializers use Jackson with explicit type resolvers.
- Passwords, cryptographic keys, and unmasked candidate credit/tax identifiers are annotated with `@JsonIgnore` to ensure they are never serialized to Redis memory.\n