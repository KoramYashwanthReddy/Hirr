# MODULE 06: IMPLEMENTATION DETAILS AND CODE ARTIFACTS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 06 — Canonical Search Document Model and Entity Registry  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Implemented Java Classes

The canonical search document model and entity registry are packaged under `com.hyrrapp.search.document` in `services/hyrrapp-search-service`:

| Class / Enum | Responsibility |
| :--- | :--- |
| `SearchEntityType` | Enum defining canonical entity types (`JOB`, `CANDIDATE`, `COMPANY`, `RECRUITMENT_CONTENT`). |
| `SearchVisibility` | Enum defining privacy states (`PUBLIC`, `COMPANY_INTERNAL`, `PRIVATE`, `DELETED`). |
| `SearchDocumentId` | Value object ensuring deterministic `{type}:{sourceId}` identity and collision avoidance. |
| `SearchDocumentEnvelope` | Canonical document container with schema versioning, content text, metadata, and attributes. |
| `SearchEntityMetadata` | Immutable descriptor containing entity labels, authoritative services, and capability sets. |
| `SearchEntityRegistry` | Thread-safe Spring `@Component` holding the registry of searchable entity types. |
| `SearchDocumentMapper<S>` | Generic mapping SPI converting source projections to canonical search documents. |
| `JobSearchDocumentMapper` | Concrete mapper for `JobSearchProjection` $\rightarrow$ `SearchDocumentEnvelope`. |
| `CompanySearchDocumentMapper` | Concrete mapper for `CompanySearchProjection` $\rightarrow$ `SearchDocumentEnvelope`. |
| `CandidateSearchDocumentMapper` | Concrete mapper for `CandidateSearchProjection` $\rightarrow$ `SearchDocumentEnvelope`. |

---

## 2. Test Classes Implemented

| Test Class | Category | Test Count | Result |
| :--- | :--- | :--- | :--- |
| `SearchDocumentIdTest` | Identity determinism, collision avoidance, and parser validation | 5 | **PASSED** |
| `SearchDocumentEnvelopeTest` | Envelope validation, schema versions, and JSON roundtrip serialization | 4 | **PASSED** |
| `SearchEntityRegistryTest` | Registry initialization, metadata integrity, and code lookups | 4 | **PASSED** |
| `SearchDocumentMapperTest` | Job, Company, and Candidate projection mapping to search documents | 3 | **PASSED** |
| **Total Module 06 Tests** | | **16** | **ALL PASSED** |

