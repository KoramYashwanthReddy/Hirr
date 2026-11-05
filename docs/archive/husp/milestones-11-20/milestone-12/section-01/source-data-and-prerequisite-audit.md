# Module 12: Source Data and Prerequisite Audit

## 1. Executive Summary
Module 12 establishes the initial indexing and historical data backfill mechanism for the Hirr Unified Search Platform (HUSP). This audit verifies authoritative data sources, read model projections, schema dependencies, and prerequisite infrastructure across HirrApp before initiating historical backfill operations.

## 2. Authoritative Data Sources vs. Search Projections
HUSP adheres to strict CQRS separation. Primary transactional operations occur in domain microservices (`hyrrapp-jobs-service`, `hyrrapp-profile-service`, `hyrrapp-company-service`, `hyrrapp-core-backend`). The search service maintains PostgreSQL read-model projection tables populated from authoritative sources. Historical backfill reads exclusively from these projection tables without mutating business records:

| Domain Entity | Authoritative Service | PostgreSQL Projection Table | Extractor Component |
| :--- | :--- | :--- | :--- |
| Candidate Profile | `hyrrapp-profile-service` | `search_candidate_projections` | `CandidateHistoricalExtractor` |
| Job Requisition | `hyrrapp-jobs-service` | `search_job_projections` | `JobHistoricalExtractor` |
| Company Organization | `hyrrapp-company-service` | `search_company_projections` | `CompanyHistoricalExtractor` |
| Recruitment Document | `hyrrapp-core-backend` | `search_document_projections` | `RecruitmentDocumentHistoricalExtractor` |

## 3. Prerequisite Component Audit
1. **Canonical Schema & Envelope**: Module 06 `SearchDocumentEnvelope` and `SearchEntityType` provide standardized serialization and schema versioning (`schemaVersion=1`).
2. **Canonical Mappers**:
   - `CandidateSearchDocumentMapper` (Module 07)
   - `JobSearchDocumentMapper` (Module 08)
   - `CompanySearchDocumentMapper` (Module 09)
   - `RecruitmentDocumentSearchDocumentMapper` (Module 10)
3. **Index Registry & Tenancy**: Module 11 `CanonicalIndexRegistry` manages the 4 index families (`CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`) with alias resolution (`hirrapp_*_write` / `hirrapp_*_read`).
4. **Database State & Indices**: Primary key indexing on `id` across all projection tables guarantees efficient keyset pagination (`id > :lastProcessedId ORDER BY id ASC LIMIT :batchSize`).
5. **OpenSearch Connectivity**: `OpenSearchClient` with Apache HttpClient 5 transport and resilience fallback (`properties.isEnabled() == false` for local simulation mode).

## 4. Audit Verdict
All prerequisite tables, mappers, entities, repositories, and index configurations are present, validated, and ready for historical backfill extraction.

