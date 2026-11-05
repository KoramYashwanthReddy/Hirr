# MODULE 06: CANONICAL ENTITY REGISTRY DESIGN

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 06 — Canonical Search Document Model and Entity Registry  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Registry Architecture & Lifecycle

The `SearchEntityRegistry` (`com.hyrrapp.search.document.SearchEntityRegistry`) is a thread-safe Spring `@Component` that serves as the central directory for all searchable entity types in HUSP.

```mermaid
flowchart LR
    REG[SearchEntityRegistry]
    
    REG --> JOB[SearchEntityMetadata: JOB]
    REG --> CAND[SearchEntityMetadata: CANDIDATE]
    REG --> COMP[SearchEntityMetadata: COMPANY]
    REG --> CONT[SearchEntityMetadata: RECRUITMENT_CONTENT]
    
    JOB --> J_MAPPER[JobSearchDocumentMapper]
    CAND --> C_MAPPER[CandidateSearchDocumentMapper]
    COMP --> CO_MAPPER[CompanySearchDocumentMapper]
```

---

## 2. Pre-Registered Entity Types

| Entity Type Code | Label | Authoritative Service | Schema Version | Tenant Scoped | Active Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`job`** | Job Requisitions | `hyrrapp-jobs-service` | 1 | Yes (`companyId`) | **Active** |
| **`candidate`** | Candidate Profiles | `hyrrapp-profile-service` | 1 | No | **Active** |
| **`company`** | Companies | `hyrrapp-company-service` | 1 | No | **Active** |
| **`content`** | Recruitment Content | `hyrrapp-core-backend` | 1 | No | Deferred (Inactive) |

---

## 3. Registry Operations & Safety

1. **Deterministic Lookup**: Supports lookups by `SearchEntityType` enum or case-insensitive code string (`getByCode("job")`, `getByCode("candidate")`).
2. **Strict Validation**: Unregistered or unknown entity codes throw `IllegalArgumentException`.
3. **Immutable Field Sets**: Metadata capability sets (`searchableFields`, `filterableFields`, `sortableFields`, `displayFields`) are wrapped in unmodifiable sets (`Set.copyOf()`).
4. **No Arbitrary Runtime Injection**: Entity types cannot be registered dynamically by client requests or untrusted external API inputs.

