# Module 12: Source-to-Document Mapping

## 1. Architectural Strategy
Historical backfill does not invent ad-hoc mapping logic. It reuses the canonical, tested mappers implemented in Modules 07 through 10. Each mapper transforms an authoritative PostgreSQL projection row into a standardized `SearchDocumentEnvelope`.

## 2. Document Identity Standardization
All documents generated during backfill adhere to deterministic, prefixed identifiers via `SearchDocumentId`:
* Candidates: `candidate:{id}` (e.g., `candidate:101`)
* Jobs: `job:{id}` (e.g., `job:402`)
* Companies: `company:{id}` (e.g., `company:55`)
* Documents: `document:{id}` (e.g., `document:801`)

Idempotency is guaranteed: re-indexing the same source entity produces an identical document ID, preventing duplicates and supporting seamless upserts.

## 3. Envelope Field Mapping

```
Authoritative Source Projection (PostgreSQL)
               │
               ▼
┌────────────────────────────────────────────────────────┐
│ Canonical SearchDocumentEnvelope                       │
├────────────────────────────────────────────────────────┤
│ id:               {entityType.prefix}:{sourceId}       │
│ entityType:       CANDIDATE | JOB | COMPANY | DOCUMENT │
│ sourceId:         Primary key (Long)                   │
│ companyId:        Owning tenant ID (null for Candidate)│
│ schemaVersion:    1 (baseline)                         │
│ title:            Display title                        │
│ content:          Full-text searchable text body       │
│ visibility:       PUBLIC | COMPANY_INTERNAL | DELETED  │
│ sourceUpdatedAt:  Timestamp from source row            │
│ indexedAt:        Current backfill timestamp           │
│ attributes:       Filterable & aggregatable key-values │
└────────────────────────────────────────────────────────┘
```

## 4. Mapper Implementations
1. **`CandidateSearchDocumentMapper`**:
   - Resolves comma/semicolon delimited skills into distinct arrays.
   - Computes full-text aggregate: `fullName + headline + skillsText + currentCompany + location`.
   - Validates public profile invariants.
2. **`JobSearchDocumentMapper`**:
   - Aggregates salary ranges, work mode, employment type, department, and skill lists.
   - Computes full-text aggregate: `title + companyName + location + department + skillsText + description`.
3. **`CompanySearchDocumentMapper`**:
   - Maps company metadata, industry classification, size range, logo URL, verified badge.
   - Computes full-text aggregate: `name + industry + location + description`.
4. **`RecruitmentDocumentSearchDocumentMapper`**:
   - Maps category (RESUME, COVER_LETTER, OFFER_LETTER), mime type, checksum, owner/candidate associations.
   - Computes full-text aggregate: `title + category + originalFilename + contentSummary`.

All envelopes invoke `envelope.validate()` prior to indexing, rejecting any document that violates schema constraints.

