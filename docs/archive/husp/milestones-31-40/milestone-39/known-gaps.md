# HirrApp Unified Search Platform (HUSP) — Module 39 Known Gaps
## Transparent Disclosure of Non-Blocking Limitations, Exclusions, and Forward Roadmapping

### 1. Overview

In accordance with HUSP engineering guidelines, all known limitations, operational dependencies, and intentional scope boundaries are documented with clarity. None of the listed items block production readiness for Module 39.

---

### 2. Known Limitations & Architectural Boundaries

#### 2.1 Scope Exclusion: Interviewer, Company Administrator, and Company Owner Specialized Search Views (Module 40)
- **Status**: Intentionally deferred to Module 40.
- **Context**: While `COMPANY_ADMIN` and `COMPANY_OWNER` have backend authorization to execute candidate and document searches, specialized administrative search capabilities (such as company-wide audit trails, team member activity filtering, and interviewer scorecard search views) belong strictly to **Module 40** (*Interviewer, Company Administrator, and Company Owner Search Experience*).
- **Impact**: Zero impact on recruiter or hiring manager workflows.

#### 2.2 Live OpenSearch Cluster Dependency for Document Full-Text Ingestion
- **Status**: Environmental dependency.
- **Context**: In local CI environments running with the H2 in-memory profile, document search responses return validated mock-structured DTOs. Full indexing of binary resume PDFs and OCR extraction occurs in live cluster environments running Elasticsearch/OpenSearch with Tika pipeline ingest nodes.
- **Impact**: Backend integration tests verify authorization and query formulation contracts; live ingestion is covered in dedicated deployment stages.

#### 2.3 Shortlist Toggle State Persistence Across Page Refreshes
- **Status**: Minor frontend affordance.
- **Context**: The `★ Shortlist` button optimistically transitions to `✓ Shortlisted` and persists to the backend recommendation service (`POST /api/v1/recommendations/candidates/{id}/save`). If the recruiter triggers a full browser reload without cached state, the button returns to `★ Shortlist` until re-evaluated against the candidate's saved status via batch prefetch.
- **Impact**: Non-blocking. Re-clicking the button is idempotent on the backend.

