# Cache Invalidation Architecture

## 1. Event-Driven Invalidation Pipeline

Instead of relying solely on TTL expiration, Module 36 implements reactive, event-driven invalidation powered by Module 30's Consumer Inbox framework:

```
[ Domain Mutation ] ──► [ Outbox Event ] ──► [ Dispatcher ]
                                                   │
                                                   ▼
                                [ RecruitmentCacheInvalidationConsumer ]
                                                   │
                                                   ▼
                                [ RecruitmentCacheService.evict... ]
                                                   │
                                                   ▼
                                [ Non-blocking SCAN & UNLINK ]
```

## 2. Invalidation Mapping Table

| Domain Event | Target Cache Invalidation Pattern | Scope |
|---|---|---|
| `APPLICATION_CREATED` / `APPLICATION_SUBMITTED` | `hirr:recruitment:v1:tenant:{id}:*` | Tenant |
| `APPLICATION_STATUS_CHANGED` / `STAGE_CHANGED` | `hirr:recruitment:v1:tenant:{id}:*` & `...*job:{jobId}*` | Tenant & Requisition |
| `APPLICATION_WITHDRAWN` | `hirr:recruitment:v1:tenant:{id}:*` | Tenant |
| `INTERVIEW_CREATED` / `INTERVIEW_COMPLETED` | `hirr:recruitment:v1:tenant:{id}:*` | Tenant |
| `JOB_OFFER_ACCEPTED` / `JOB_OFFER_REJECTED` | `hirr:recruitment:v1:tenant:{id}:*` | Tenant |
| `FINAL_HIRING_CONFIRMED` | `hirr:recruitment:v1:tenant:{id}:*` | Tenant |

## 3. Non-Blocking Invalidation Safety

Blocking commands such as `KEYS hirr:*` are strictly forbidden because they pause the Redis single-threaded event loop. Module 36 uses non-blocking cursor scans (`SCAN` with count 100) paired with asynchronous unlinking (`UNLINK` / `delete`).

