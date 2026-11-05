# MODULE 08: DOCUMENT IDENTITY AND VERSIONING

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 08 — Jobs and Job Requisition Search Index  
**Date**: November 2026  

---

## 1. Identity Design & Stability

Document identity within HUSP OpenSearch indices must be stable, deterministic, and idempotent. Job document identity is derived directly from the authoritative PostgreSQL primary key.

### Canonical Format
```
job:{sourceId}
```
Example: `job:101`, `job:1001`

---

## 2. Collision Avoidance Proof

1. **Cross-Domain Separation**: Job IDs start with prefix `job:`. Even if a candidate, company, and job all share primary key `101`, their OpenSearch document IDs are uniquely differentiated:
   - Candidate: `candidate:101`
   - Company: `company:101`
   - Job: `job:101`
   Cross-entity collisions in unified queries or multi-index searches are mathematically impossible.
2. **Replay & Ingestion Idempotency**: Re-indexing or reprocessing the same job record multiple times produces identical document IDs (`job:1001`). OpenSearch upserts (`PUT /hirrapp_jobs_v1/_doc/job:1001`) safely overwrite the existing document without creating duplicates or phantom entries.
3. **Immutability Invariant**: Document IDs never embed mutable job attributes (e.g. title, department, company name, or salary). Editing a job title or changing its department never alters its document ID.

---

## 3. Schema Versioning

* **Baseline Schema Version**: `1`
* **Additive Changes**: Introducing optional attribute fields or expanding display fields maintains `schemaVersion = 1`.
* **Incompatible Changes**: Any modification to existing analyzers, normalizers, tokenizers, or field types requires incrementing the physical index version (`v2`) and initiating an alias cutover workflow.

