# HirrApp Enterprise Resume Intelligence & Profile Enrichment
## Architecture Specification — Module 01

**Document ID:** ARCH-SPEC-RI-001  
**Version:** 1.0.0  
**Status:** APPROVED & BASELINED  
**Date:** 2026-11-05  
**Audience:** Platform Architects, Backend Engineers, Frontend Engineers, Security Engineers  

---

### 1. Executive Summary & Core Mandate

HirrApp is implementing an enterprise-grade, deterministic **Resume Intelligence & Profile Auto-Enrichment Engine** across a finalized 25-module roadmap organized into 5 sequential phases.

#### Mandatory Processing Constraint
All resume intelligence operations within HirrApp strictly adhere to **deterministic processing, explicit parsing rules, finite-state-machine section segmentation, and controlled taxonomy canonicalization**.

**Explicit Architectural Exclusions:**
* No Large Language Models (LLMs) or Generative AI.
* No external commercial AI or inference APIs (e.g. OpenAI, Anthropic, Gemini, Azure AI).
* No stochastic or non-reproducible candidate scoring algorithms.
* No opaque or unexplainable resume interpretations.

All candidate-job matching and profile evaluations are performed in-process, explainable by design, and verifiable via deterministic mathematical algorithms.

---

### 2. End-to-End Architectural Processing Lifecycle

The resume intelligence pipeline integrates with HirrApp's existing modular monolith through 12 discrete lifecycle stages:

```
[Candidate Resume Upload]
       │
       ▼
[Existing Document Validation & Binary Storage (LocalFileSystemProfileDocumentStorageService)]
       │
       ▼
[Pre-Flight Eligibility & Quota Check (EntitlementService)]
       │
       ▼
[Event Publication & Outbox Recording ('candidate.resume.uploaded')]
       │
       ▼
[Deterministic Document Text Extraction (Apache Tika / PDFBox with 10MB memory limits)]
       │
       ▼
[Deterministic Section Recognition (Finite-State Machine with Regex boundary markers)]
       │
       ▼
[Structured Data Extraction (RFC Email, E.164 Phone, Degree & Role tokenizers)]
       │
       ▼
[Skill & Experience Intelligence (CanonicalSkillDictionary + Aho-Corasick + DateIntervalMerger)]
       │
       ▼
[Extraction Evidence & Draft Staging (candidate_resume_extractions table)]
       │
       ▼
[Candidate Review & Explicit Approval Workflow (UI Wizard)]
       │
       ▼
[Candidate Profile Auto-Enrichment (user_profiles, user_experiences, user_educations, user_skills)]
       │
       ▼
[Existing Job Matching Integration (CandidateJobMatchingServiceImpl 7-dimension scoring)]
```

---

### 3. Owning Modules & Stage Contract Matrix

| Lifecycle Stage | Owning Module | Existing Component | Input Contract | Output Contract | Verification Gate |
|:---|:---|:---|:---|:---|:---|
| **1. Ingestion & Storage** | Module 02 | `CandidateResumeServiceImpl` | Multipart binary (.pdf, .docx $\le 10\text{MB}$) | `UserDocument` (status: `UNPARSED`) | Magic-byte checks, malware scanning |
| **2. Pre-Flight Quotas** | Module 17 | `EntitlementService` | `userId`, `companyId` | `QuotaAllowance` (`APPROVED` / `REJECTED`) | Plan allowance checks |
| **3. Event Outbox** | Module 14 | `TransactionalOutboxService` | `EventEnvelope('candidate.resume.uploaded')` | `outbox_events` record | Leased dispatch via scheduler |
| **4. Text Extraction** | Module 03 | Target: `DocumentTextExtractor` | `InputStream` + MIME type | Normalized plain text stream | Buffer memory $\le 10\text{MB}$, XXE disabled |
| **5. Layout Adaptation** | Module 05 | Target: `LayoutAdapter` | Raw extracted tokens | Column-ordered line sequence | Multi-column de-weaving |
| **6. Section Recognition** | Module 06 | Target: `ResumeSectionSegmenter` | Ordered text lines | Map of `SectionType` $\rightarrow$ text lines | Deterministic regex FSM |
| **7. Entity Extraction** | Modules 07–09 | Target: Domain Extractors | Section token streams | Draft Contact, History, Education | Regex / dictionary validation |
| **8. Skill Matching** | Module 10 | `CanonicalSkillDictionary` | Skills text segment | Canonical skill IDs + proficiency | Word boundary regex (`\b`), zero false positives |
| **9. Tenure Merging** | Module 11 | Target: `DateIntervalMerger` | List of raw dates | Coalesced `YearMonth` intervals | Overlapping tenure deduplication |
| **10. Draft Staging** | Module 04 & 15 | Target: `candidate_resume_extractions` | Extraction draft DTO | Staged review record ID | Candidate authorization |
| **11. Profile Enrichment** | Module 16 | User Repositories | Approved extraction payload | Mutated `user_experiences`, `user_skills` | Transactional rollback, audit trail |
| **12. Job Matching** | Module 18 | `CandidateJobMatchingServiceImpl` | Updated candidate ID | Updated `candidate_job_matches` | 7-dimension score recalculation |

---

### 4. Integration Boundaries and Safety Guarantees

1. **Non-Destructive Execution:**
   Extracted data is never committed directly to authoritative candidate profile tables without candidate review and explicit approval (Module 15).
2. **Tenant & Data Isolation:**
   All candidate documents and extractions enforce candidate user identity matching (`principal.getId() == document.getUser().getId()`). Cross-candidate inspection is strictly blocked with HTTP 403.
3. **Memory & DOS Protection:**
   File upload is capped at 10MB. Document extraction buffers are bound by hard circuit-breakers to prevent heap exhaustion or decompression zip-bombs.
4. **Authoritative Billing Alignment:**
   Parsing quota enforcement binds directly to commercial plans in `schema.sql` (`FREE`, `PREMIUM`, `PRO`), rejecting unentitled background execution.

