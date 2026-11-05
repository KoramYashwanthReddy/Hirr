# HirrApp Unified Search Platform (HUSP) — Module 40 Known Gaps
## Transparent Disclosure of Non-Blocking Limitations, Dependencies, and Forward Roadmapping

### 1. Overview

In accordance with HUSP engineering guidelines, all known operational boundaries, intentional scope exclusions, and forward dependencies are recorded below. None of the listed items block production readiness for Module 40.

---

### 2. Known Limitations & Architectural Boundaries

#### 2.1 Scope Exclusion: Platform Administration, Audit Trails, and System Search Governance (Module 41)
- **Status**: Intentionally deferred to Module 41.
- **Context**: While Company Administrators and Company Owners possess organization-scoped search governance, cross-tenant platform audit trails, global search log inspection, and system-wide indexing controls belong strictly to **Module 41** (*Platform Administration, Audit, and Search Governance*).
- **Impact**: Zero impact on enterprise company administration or interviewer operations.

#### 2.2 Scope Exclusion: Cross-Role Matrix Formal Verification (Module 42)
- **Status**: Intentionally deferred to Module 42.
- **Context**: Comprehensive combinatorial role-matrix verification (testing every combination of dual roles, impersonation contexts, and delegated authorities) is planned for **Module 42** (*Cross-Role Search Permissions and Tenant Isolation Verification*). Module 40 verifies authorization and boundary invariants specifically for its own roles.
- **Impact**: Zero impact on Module 40 functionality.

#### 2.3 Environmental Dependency on Live OpenSearch Cluster for OCR Resume Indexing
- **Status**: Environmental / Deployment dependency.
- **Context**: In local CI and unit test environments, search responses run against validated projection models and H2 persistence. Full text extraction of uploaded multi-page binary PDF resumes is handled by dedicated OpenSearch Tika pipeline nodes in deployed environments.
- **Impact**: Verified via mock ingestion tests and projection-based search fixtures.

