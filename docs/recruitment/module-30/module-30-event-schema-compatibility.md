# Module 30 — Event Schema Compatibility

## 1. Schema Evolution & Compatibility Rules

To allow independent evolution of microservices without distributed lockstep deployments, HirrApp enforces:

1. **Additive Backward Compatibility**:
   - New fields added to event payloads MUST be optional or provide sensible defaults.
   - Consumers configure Jackson with `DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES = false`, allowing consumers to ignore newly introduced producer fields.
2. **Immutable Field Invariants**:
   - Existing field names, data types, and semantic meanings can NEVER be altered within a major schema version.
3. **Major Version Segregation**:
   - Breaking changes require incrementing `eventVersion` (e.g. version 1 -> version 2) and registering a distinct schema in `DomainEventCatalog`.

---

## 2. Schema Validation Against DomainEventCatalog

Before consumer execution, `EventSchemaValidator` asserts that the incoming event matches its canonical registration in `DomainEventCatalog`:
- Rejects undeclared event types.
- Verifies that payload attributes conform to registered contract specifications.
- Flags deprecated events for telemetry tracking while preserving operational continuity.
