# CONTRACT VERSIONING & COMPATIBILITY POLICY

## HirrApp Microservices Migration — Module 06

**Scope:** Schema Evolution, Deprecation, Backward/Forward Compatibility  
**Version Strategy:** Semantic Versioning (SemVer 2.0.0) + URL/Topic Versioning  
**Status:** ENFORCED  

---

## 1. Core Compatibility Invariants

During the HirrApp Strangler Fig migration, microservices are deployed independently. At any moment, services at version $N$ and version $N + 1$ will be active simultaneously. Therefore, the shared contract library enforces strict backward and forward compatibility rules.

---

## 2. Permitted (Backward-Compatible) Changes

The following schema changes may be introduced without incrementing the major contract version:

1. **Additive Optional Fields:** Adding a new optional field with `@JsonInclude(JsonInclude.Include.NON_NULL)`.
2. **Tolerance of Unknown Properties:** All contract DTOs declare `@JsonIgnoreProperties(ignoreUnknown = true)`. When older consumers receive payloads containing newer fields, the unrecognized fields are safely discarded without parsing failure.
3. **Adding New Event Types:** Introducing new distinct event types on existing or new Kafka topics.
4. **Relaxing Constraints:** Expanding string maximum lengths or increasing numeric ranges.

---

## 3. Breaking (Incompatible) Changes

The following changes are classified as breaking and are **STRICTLY PROHIBITED** on existing major versions:

1. **Renaming Existing Fields:** Altering a field name (e.g., `candidateUserId` -> `applicantId`).
2. **Deleting Existing Fields:** Removing an active field consumed by downstream services.
3. **Adding Required Fields:** Adding a mandatory field without a fallback default.
4. **Altering Data Types:** Changing a field from integer to string or object.
5. **Changing Date/Time Formats:** Deviating from standard ISO-8601 UTC representation (`yyyy-MM-dd'T'HH:mm:ss'Z'`).

---

## 4. Multi-Stage Deprecation & Migration Workflow

When a breaking change is unavoidable, the following 4-phase rollout is required:

```
Phase 1: Dual Publish
---------------------
Service publishes new schema v2 while continuing to accept and publish v1.

Phase 2: Consumer Migration
---------------------------
Consumers are upgraded sequentially to consume v2.

Phase 3: Deprecation Window
---------------------------
v1 is marked deprecated via @Deprecated and Warning HTTP headers for minimum 60 days.

Phase 4: Decommissioning
------------------------
v1 is removed only after telemetry proves zero inbound traffic over 30 consecutive days.
```

---

## 5. Rollback Compatibility Guarantees

If a newly deployed service instance must be rolled back to its previous version, the shared contract must guarantee that:
1. Messages published by the new service can still be deserialized by the rolled-back version (guaranteed by `@JsonIgnoreProperties(ignoreUnknown = true)`).
2. The rolled-back service's payloads remain valid against the published schema.
