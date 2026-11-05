# HUSP Module 53 — Deprecation and Lifecycle Policy

## 1. Purpose & Scope

The HUSP Deprecation and Lifecycle Policy governs the orderly retirement of obsolete API endpoints, request/response fields, and Kafka event topics without surprising downstream consumers or breaking production workflows.

---

## 2. Deprecation Lifecycle Stages

```
[ ACTIVE ] ---> [ DEPRECATED ] ---> [ RETIRED / REMOVED ]
    |                 |                      |
Production       Notice period          Code removed from
standard         (Telemetrics active)   codebase
```

### Stage 1: ACTIVE
- Standard contract used in production. Fully supported.

### Stage 2: DEPRECATED
- An official deprecation notice is documented in the API release notes.
- The endpoint is annotated with `@Deprecated` in Java controllers.
- An HTTP `Deprecation: true` and `Sunset: <date>` header is returned in responses where appropriate.
- Client calls to deprecated endpoints/fields are logged and monitored via Prometheus metrics (`search.contracts.deprecated.hits`).
- Replacement endpoints/fields must be fully available and tested before an existing contract can enter the DEPRECATED stage.

### Stage 3: RETIRED / REMOVED
- A contract may only transition to RETIRED after:
  1. The minimum deprecation observation window has elapsed.
  2. Telemetry confirms zero active client traffic from internal or external consumers.
  3. Formal sign-off is granted by the API Governance Lead.

---

## 3. Deprecation Governance Checklist

Before removing any field or endpoint, engineers must verify:
- [ ] Replacement contract is implemented, verified, and documented.
- [ ] Frontend code has been migrated and verified in end-to-end tests.
- [ ] No internal service-to-service calls reference the legacy field.
- [ ] Historical Kafka retention window for old event schemas has expired or replay adapters exist.
- [ ] Automated regression tests confirm that removing the field does not break client deserialization.

