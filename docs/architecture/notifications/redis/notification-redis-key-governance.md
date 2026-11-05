# Module 37: Notification & Delivery Redis Key Governance

## 1. Key Naming Standards
All Redis keys utilized by the Notification & Email Microservice strictly adhere to a hierarchical, colon-delimited namespace:

`hirr:notification:{domain}:{purpose}:{identifier}`

### Canonical Key Registry:

| Domain | Purpose | Key Format Pattern | Value Serialization | TTL | Criticality Class |
|---|---|---|---|---|---|
| **Preferences** | User Preferences | `hirr:notification:pref:tenant:{tenantId}:user:{userId}` | Jackson JSON (`NotificationPreferenceResponse`) | 300s (5m) | Category A |
| **Unread Count** | Unread Badge Count | `hirr:notification:unread:tenant:{tenantId}:user:{userId}` | String / Long integer (`"5"`) | 60s (1m) | Category A |
| **Locking** | Distributed Lease | `hirr:notification:lock:{domain}:{resourceId}` | String token (`UUID@workerId`) | 10s–60s | Category B |
| **Rate Limiter** | Window Counter | `hirr:notification:rate:{scope}:{identifier}` | String / Long count | 60s (window) | Category C |
| **Deduplication**| Event Idempotency | `hirr:notification:dedup:{eventKey}` | String (`"PROCESSED"`) | 86400s (24h) | Category B/C |

---

## 2. Tenant Safety & Collision Prevention
- **Multi-Tenant Keys**: Whenever data belongs to a company/tenant workspace, the tenant identifier is mandatory:
  `hirr:notification:pref:tenant:1001:user:42` vs. `hirr:notification:pref:tenant:1002:user:42`.
- **Delimiter Injection Defense**: The `NotificationRedisKeyService` strips or replaces colons, spaces, newlines, and carriage returns (`:` $\rightarrow$ `_`, ` ` $\rightarrow$ `_`, `\n` $\rightarrow$ `""`) before inserting identifiers into key names.
- **Null Safety**: All key-building methods assert non-null arguments and reject illegal inputs with `IllegalArgumentException`.

---

## 3. Serialization Standards
1. **Key Serializer**: Strictly `StringRedisSerializer` (UTF-8).
2. **Value Serializer**:
   - Complex domain objects use `GenericJackson2JsonRedisSerializer` configured with an ObjectMapper registered with `JavaTimeModule` for ISO-8601 timestamps.
   - Primitive counters and tokens use `StringRedisSerializer` to avoid type serialization overhead.
3. **Java Native Serialization**: **Strictly Prohibited**. `JdkSerializationRedisSerializer` is never used, preventing Java deserialization security vulnerabilities.

