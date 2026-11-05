# MODULE 06: DOCUMENT IDENTITY AND DEDUPLICATION STRATEGY

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 06 — Canonical Search Document Model and Entity Registry  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Identity Design Requirements

The document identity strategy implemented in `com.hyrrapp.search.document.SearchDocumentId` satisfies five strict architectural guarantees:

1. **Determinism**: The same entity type and source identifier always produces the exact same document ID:
   $$\text{DocumentID} = \text{entityType.getCode()} + \text{":"} + \text{sourceId}$$
   Example: `SearchDocumentId.of(SearchEntityType.JOB, 101L)` $\rightarrow$ `"job:101"`.
2. **Global Collision Avoidance**: Distinct entity types with identical source primary keys never collide:
   - Job with ID `500` $\rightarrow$ `"job:500"`
   - Candidate with ID `500` $\rightarrow$ `"candidate:500"`
   - Company with ID `500` $\rightarrow$ `"company:500"`
3. **Immutability Against Renaming**: Document identity is decoupled from mutable human-readable text (e.g., job titles, candidate names, company names). Renaming an entity preserves its identity and simply updates the index document in place.
4. **Natural Deduplication (Upsert Idempotency)**: In OpenSearch and relational caches, writing a document with `"id": "job:101"` performs an idempotent overwrite/upsert, preventing duplicate records when events are replayed.
5. **Bidirectional Serialization**: Implements string parser `SearchDocumentId.parse("job:101")` yielding typed `SearchEntityType.JOB` and `101L`.

---

## 2. Test Verification Evidence

Validated through `SearchDocumentIdTest.java`:
- `testDeterministicIdentity()`: Confirmed identical hash codes and equality.
- `testCollisionAvoidanceAcrossEntityTypes()`: Confirmed `job:500` != `candidate:500` != `company:500`.
- `testParseValidDocumentId()`: Confirmed parsing from string.
- `testRejectNonPositiveSourceId()`: Confirmed rejection of zero and negative IDs.
- `testRejectMalformedIdString()`: Confirmed rejection of null, blank, and missing colons.

