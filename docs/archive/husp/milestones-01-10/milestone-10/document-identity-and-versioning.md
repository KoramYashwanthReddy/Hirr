# MODULE 10: DOCUMENT IDENTITY AND VERSIONING

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 10 — Recruitment Content and Document Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This standard defines deterministic document identity generation, collision prevention, schema versioning, and update idempotency for all recruitment documents indexed into HUSP.

---

## 2. Deterministic Identifier Construction

To guarantee complete uniqueness and eliminate ID collision risks across shared clusters and cross-entity indices, all document search IDs are deterministically constructed:

$$\text{Document ID} = \text{entityType.toLowerCase()} + \text{":"} + \text{sourceId}$$

For example, a document entity with authoritative PostgreSQL primary key `8001` yields:
```
document:8001
```

### Invariants Enforced by `SearchDocumentId`:
1. **Collision Immunity**: Candidate IDs (`candidate:8001`), Job IDs (`job:8001`), Company IDs (`company:8001`), and Document IDs (`document:8001`) remain completely distinct.
2. **Replay Idempotency**: Re-indexing the same document multiple times targets the exact same OpenSearch document ID, performing an atomic upsert rather than generating duplicate entries.
3. **Validation Enforcement**: `DocumentIndexMappingValidator` strictly validates that `envelope.getId()` matches `document:{sourceId}`. Mismatched IDs fail validation immediately.

---

## 3. Schema Versioning Protocol

* **Current Schema Version**: `1` (defined in `DocumentIndexDefinition.SCHEMA_VERSION`).
* **Root Version Tag**: Document root carries `"schemaVersion": 1`.
* **Evolution Rules**:
  * Backward-compatible attribute expansions increment minor mapping schema versions.
  * Breaking changes require a physical index version bump (e.g., `hirrapp_documents_v2`) accompanied by blue/green alias repointing.
  * Documents presenting incompatible `schemaVersion` values are rejected at the validator boundary before ingestion.

---

## 4. Idempotent Upsert & Event Ordering Semantics

* Documents are written using the write alias `hirrapp_documents_write` with explicit document ID `document:{sourceId}`.
* `sourceUpdatedAt` tracks the authoritative PostgreSQL modification timestamp for deterministic conflict resolution.
* Re-indexing overwrites existing index state safely without creating orphan documents.

