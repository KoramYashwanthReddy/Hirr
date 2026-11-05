# Module 30 — Security & Tenant Isolation Report

## 1. Multi-Tenant Boundary Enforcement

HirrApp operates on a strict multi-tenant architecture where data belonging to different enterprise companies is isolated. In messaging consumers:

1. **Zero Unvetted Tenant Trust**:
   - Every recruitment event envelope carries an authoritative `tenantId`.
   - The coordinator extracts `tenantId` and verifies that it is valid and non-blank for tenant-scoped recruitment events.
2. **Repository Boundary Scoping**:
   - Domain operations performed by consumers (e.g., updating job applications or staging pre-hire workflows) verify tenant ownership using `company_id`.
   - Any attempt to mutate entities outside the event's authorized tenant boundary triggers an immediate `SecurityException` and quarantine.

---

## 2. Distributed Tracing & MDC Propagation

To prevent audit loss across asynchronous boundaries, `RecruitmentConsumerCoordinator` sets up SLF4J MDC context prior to executing any consumer logic:
- `MDC.put("traceId", traceId)`
- `MDC.put("correlationId", correlationId)`
- `MDC.put("eventId", eventId)`
- `MDC.put("tenantId", tenantId)`
- `MDC.put("consumerName", consumerName)`

MDC keys are cleared in a mandatory `finally` block to prevent thread pool context leakage.
