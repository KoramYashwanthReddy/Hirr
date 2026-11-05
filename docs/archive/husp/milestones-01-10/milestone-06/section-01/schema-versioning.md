# MODULE 06: DOCUMENT SCHEMA VERSIONING AND EVOLUTION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 06 — Canonical Search Document Model and Entity Registry  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Schema Versioning Protocol

Every search document carries an explicit integer schema version:
```json
{
  "id": "job:101",
  "schemaVersion": 1,
  ...
}
```

- **Current Baseline**: `SearchDocumentEnvelope.CURRENT_SCHEMA_VERSION = 1`.
- **Validation Rule**: Any document with `schemaVersion < 1` is rejected with `IllegalArgumentException`.

---

## 2. Backward Compatibility & Evolution Rules

1. **Additive Attributes**:
   - Adding a new key-value pair to `attributes` (e.g., `remoteType: FULLY_REMOTE`) is backward-compatible.
   - Does not require incrementing `schemaVersion`.
   - Consumer deserializers ignore unknown fields via Jackson `@JsonInclude(NON_NULL)` and `FAIL_ON_UNKNOWN_PROPERTIES = false`.
2. **Breaking Structural Changes**:
   - Changing existing core envelope fields (e.g., changing `sourceId` from Long to UUID, restructuring `visibility`) requires incrementing `schemaVersion` (e.g. to `2`).
   - Mappers and deserializers must support legacy schema versions during index migrations.
3. **Index Rebuilding & Backfilling**:
   - When a major schema evolution occurs, a zero-downtime reindexing pipeline (Module 27) builds a new target index using the updated mapper, and aliases are swapped atomically.

