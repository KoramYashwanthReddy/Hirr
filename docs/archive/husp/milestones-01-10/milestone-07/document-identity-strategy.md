# MODULE 07: DOCUMENT IDENTITY STRATEGY

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 07 — People and Candidate Search Index  
**Date**: November 2026  

---

## 1. Identity Design & Stability

Document identity within HUSP OpenSearch indices must be stable, deterministic, and idempotent. Candidate identity is derived directly from the authoritative PostgreSQL primary key.

### Canonical Format
```
candidate:{sourceId}
```
Example: `candidate:777`, `candidate:1024`

---

## 2. Collision Avoidance Proof

1. **Cross-Entity Collisions**: A candidate with ID `101` produces document ID `candidate:101`. A job with ID `101` produces `job:101`. Because every document ID begins with the lowercase entity type prefix followed by a colon delimiter, cross-domain key collisions are mathematically impossible.
2. **Re-indexing & Event Replay Idempotence**: Ingesting the same candidate record multiple times produces identical document IDs (`candidate:777`). OpenSearch document upserts (`PUT /hirrapp_candidates_v1/_doc/candidate:777`) will safely overwrite the existing version without creating duplicate documents or phantom entries.
3. **Immutability**: Identifiers never embed mutable candidate properties (such as full names, email addresses, phone numbers, or company affiliations). Changing a candidate's name or employer never alters their document ID.

---

## 3. Parsing and Validation Rules

The `SearchDocumentId` value object enforces the following invariants:
* Must match regex `^[a-z_]+:[0-9]+$`
* Type must resolve to `SearchEntityType.CANDIDATE`
* Numeric portion must be a non-null positive integer (`Long > 0`)
* Any document submitted with an inconsistent or malformed ID is rejected immediately by `CandidateIndexMappingValidator`.

