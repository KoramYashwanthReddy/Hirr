# MODULE 09: DOCUMENT IDENTITY AND VERSIONING

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 09 — Company and Organization Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This standard defines deterministic document identity generation, collision prevention, schema versioning, and update idempotency for all company documents indexed into HUSP.

---

## 2. Deterministic Identifier Construction

To ensure complete uniqueness and prevent key collisions in shared clusters or multi-entity indices, all company search document IDs are deterministically constructed:

$$\text{Document ID} = \text{entityType.toLowerCase()} + \text{":"} + \text{sourceId}$$

For example, a company entity with database primary key `3001` yields:
```
company:3001
```

### Invariants Enforced by `SearchDocumentId`:
1. **Collision Immunity**: Candidate IDs (`candidate:3001`), Job IDs (`job:3001`), and Company IDs (`company:3001`) remain completely distinct.
2. **Replay Idempotency**: Successive indexing operations on the same organization overwrite the exact same OpenSearch document without creating duplicate records.
3. **Validation Enforcement**: The `CompanyIndexMappingValidator` strictly validates that `envelope.getId()` matches `company:{sourceId}`. Non-conforming IDs trigger an immediate validation failure.

---

## 3. Schema Versioning Protocol

* **Current Schema Version**: `1` (defined in `CompanyIndexDefinition.SCHEMA_VERSION`).
* **Storage**: Injected into the document root via `schemaVersion: 1`.
* **Evolution Rules**:
  * Any backward-compatible attribute addition increments minor schema revisions within mapping metadata.
  * Structural breaking changes require a new index version (e.g., `hirrapp_companies_v2`) paired with alias cutover.
  * Documents indexed with an incompatible `schemaVersion` are rejected by the validator before ingestion.

---

## 4. Idempotent Upsert & Event Ordering Semantics

When ingesting events or backfilling projections:
* Documents are written to OpenSearch using the write alias `hirrapp_companies_write` with explicit document ID `company:{sourceId}`.
* `sourceUpdatedAt` preserves the authoritative modification timestamp from PostgreSQL.
* Re-indexing an existing company executes as an atomic replacement (upsert), guaranteeing that updates and retries never generate orphan documents.

