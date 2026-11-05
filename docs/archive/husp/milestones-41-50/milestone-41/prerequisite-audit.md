# HirrApp Unified Search Platform (HUSP) — Module 41 Prerequisite Audit
## Platform Administration, Audit, and Search Governance

### 1. Executive Summary

This audit assesses the baseline architecture, security controls, administrative endpoints, governance mechanisms, and audit capabilities of the HirrApp Unified Search Platform (HUSP) prior to implementing Module 41: *Platform Administration, Audit, and Search Governance*.

Module 41 provides platform-level administrative visibility, governance policy inspection, controlled configuration adjustments, index lifecycle administration, and an immutable audit trail for platform administrators (`ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, `ROLE_SUPERADMIN`). Crucially, company-level roles (`COMPANY_ADMIN`, `COMPANY_OWNER`, `RECRUITER`, `INTERVIEWER`) and candidates are strictly restricted from accessing these governance capabilities.

---

### 2. Repository & Git Status

- **Repository Root**: `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
- **Active Branch**: Clean working branch following verified completion of Modules 1 through 40.
- **Java/Spring Baseline**: Java 21 LTS, Spring Boot 3.4.1, Spring Security 6.
- **Microservices Under Evaluation**:
  - `services/hyrrapp-search-service`: Unified search execution, autocomplete, index lifecycle, ranking configuration, validation orchestrator, and security perimeter.
  - `services/hyrrapp-gateway`: API Gateway routing `/api/v1/search/**` to the search microservice.
  - `services/hyrrapp-governance-service`: Canonical platform settings, feature flags, and audit log storage.
  - `frontend/app/superadmin/`: Superadmin administrative dashboard, navigation sidebar, and operations control centers.
- **Search Engine Modes**: Dual-mode engine supporting OpenSearch cluster integration and transparent in-memory `LocalProjectionSearchEngine` for robust zero-dependency operation.

---

### 3. Inspection of Previous Module Reports (Modules 1–40)

The prerequisite audit inspected the following canonical reports:

1. **Module 1 (Repository Audit and Architecture Discovery)**:
   - Verified that PostgreSQL is the authoritative business data store; OpenSearch is a derived index representation. Redis serves as an ephemeral cache only.
2. **Module 2 (Search Architecture and Service Boundaries)**:
   - Confirmed service boundary of `hyrrapp-search-service` and API contracts for cross-service and administrative traffic.
3. **Module 3 (Search Infrastructure and Environment Configuration)**:
   - Evaluated `OpenSearchProperties` (`hyrrapp.search.opensearch`), including cluster host configuration, timeout thresholds, and credentials handling.
4. **Module 5 (Search API Standards and Implementation Conventions)**:
   - Enforced standard response envelopes (`ApiResponse<T>`), unified error representations, and RESTful HTTP semantics.
5. **Module 11 (Multi-Tenant Search Index Design and Lifecycle Management)**:
   - Verified `CanonicalIndexRegistry` tracking all 4 index families (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`), physical index names, schema versions, lifecycle states (`PLANNED`, `PROVISIONING`, `READY`, etc.), aliases, and destructive operation safeguards.
6. **Module 13 & 14 (Outbox CDC & Kafka Search Event Backbone)**:
   - Confirmed ingestion worker pipelines (`SearchIngestionWorker`, `SearchIngestionKafkaListener`) and topic configuration.
7. **Module 17 (Search Data Validation and Source-to-Index Consistency)**:
   - Verified `SearchDataValidationOrchestrator` orchestrating schema validation, tenant isolation validation, and privacy rule allowlists.
8. **Module 30 (Search Ranking Configuration and Feature Management)**:
   - Inspected `SearchRankingAdminController`, `SearchRankingConfigurationService`, and `SearchRankingAuditService` providing thread-safe ranking parameter adjustments and in-memory audit logs.
9. **Module 37 (Central Search Authorization and Permission Enforcement)**:
   - Confirmed `DefaultSearchAuthorizationService` enforcing server-side domain access, tenant isolation, snippet redaction, and facet intelligence protection.
10. **Module 40 (Interviewer, Company Admin, and Company Owner Search Experience)**:
    - Confirmed full verification of role-aware workflows across company stakeholders; verified that `ROLE_COMPANY_ADMIN` and `ROLE_COMPANY_OWNER` have company-tenant access, while `ROLE_INTERVIEWER` is restricted to public discovery and assigned interviews.

---

### 4. Administrative Roles, Permissions, and Authorization Rules

Inspection of `SearchSecurityConfiguration.java` and `DefaultSearchAuthorizationService.java` reveals the authoritative platform administrative authorization rules:

1. **Platform Administrator Roles**:
   - `ROLE_ADMIN`
   - `ROLE_SUPER_ADMIN`
   - `ROLE_SUPERADMIN`
2. **Current Security Rules in `SearchSecurityConfiguration.java`**:
   - `/api/v1/search/admin/**` is explicitly guarded:
     ```java
     .requestMatchers("/api/v1/search/admin/**")
     .hasAnyRole("ADMIN", "SUPER_ADMIN", "SUPERADMIN")
     ```
   - Method security (`@EnableMethodSecurity`) enforces `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")`.
3. **Strict Company Role Demarcation**:
   - Company-level roles (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`) do **not** inherit platform administrator rights.
   - Any attempt by a company administrator or company owner to access `/api/v1/search/admin/**` is rejected with HTTP 403 Forbidden.

---

### 5. Existing Audit and Governance Infrastructure

1. **Search Ranking Audit Log (`SearchRankingAuditService.java`)**:
   - Captures ranking property updates, resets, and flag changes into a bounded queue (`MAX_AUDIT_LOG_ENTRIES = 200`).
   - Immutable: provides no deletion or modification methods.
2. **Canonical Governance Service (`hyrrapp-governance-service`)**:
   - Provides `CanonicalAuditController` and `CanonicalPlatformGovernanceController` for broader application settings, verified in earlier modules.
3. **Identified Gap for Search Platform Governance**:
   - While ranking mutations are logged by `SearchRankingAuditService`, broader search platform administrative actions (such as query limit adjustments, index lifecycle provisioning triggers, governance flag updates, and policy resets) require a unified search governance audit service and dedicated audit query endpoint under `/api/v1/search/admin/governance/audit-log`.

---

### 6. Search Configuration and Governance Capabilities Verified

1. **Index Registry (`CanonicalIndexRegistry.java`)**:
   - Tracks managed families: `JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`.
   - Lifecycle states: `PLANNED`, `PROVISIONING`, `ACTIVE`, `FAILED`, `RETIRED`.
   - Destructive operation safeguard: `destructiveOperationsPermitted` defaults to `false`.
2. **Search Operational Limits (`UnifiedSearchRequestValidator.java`)**:
   - `MAX_QUERY_LENGTH`: 200 characters.
   - `DEFAULT_PAGE_SIZE`: 20 items.
   - `MAX_PAGE_SIZE`: 50 items (hard clamped).
   - `MAX_PAGE_INDEX`: 500 pages.
   - `MAX_RESULT_WINDOW`: 10,000 documents.
   - `PROHIBITED_DSL_TOKENS`: Prevent Elasticsearch/Lucene injection (`_script`, `_source`, `match_all`, etc.).
3. **Cluster Health & Fallback (`OpenSearchHealthIndicator.java`)**:
   - Reports `CONNECTED`, `LOCAL_FALLBACK`, `UNCONFIGURED`, `UNRESPONSIVE`, or `UNREACHABLE`.
   - Masks credentials and sensitive infrastructure secrets.

---

### 7. Existing Administrative UI Structure

1. **Superadmin Workspace (`frontend/app/superadmin/`)**:
   - Navigation managed centrally by `frontend/app/superadmin/components/sidebar/sidebar.js`.
   - Organized into groups: `USER MANAGEMENT`, `ORGANIZATION MANAGEMENT`, `PLATFORM OPERATIONS`, `ANALYTICS & REPORTING`, `SECURITY & MONITORING`, `PLATFORM MANAGEMENT`, `PLATFORM SETTINGS`.
2. **Identified UI Gap**:
   - Currently, there is no dedicated "Search Platform Governance" page under `frontend/app/superadmin/`. Administrators currently have no visual console to inspect index lifecycle states, review query bounds, toggle governance flags, or view search administrative audit logs.

---

### 8. Planned Module 41 Additions

1. **Backend (`services/hyrrapp-search-service`)**:
   - Create package `com.hyrrapp.search.governance`:
     - DTOs: `SearchGovernanceOverviewDto`, `SearchGovernancePolicyDto`, `SearchIndexSummaryDto`, `SearchGovernanceUpdateCommand`, `SearchGovernanceAuditRecord`.
     - `SearchGovernanceAuditService`: Thread-safe, bounded, immutable audit logging for all search governance actions.
     - `SearchGovernanceService`: Aggregates cluster status, index registry summaries, operational limits, feature flags, and orchestrates safe configuration mutations.
     - `SearchPlatformAdminController`: REST endpoints under `/api/v1/search/admin/governance/**` (`/overview`, `/policies`, `/indices`, `/indices/provision`, `/policies/reset`, `/audit-log`), secured with `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")`.
   - Comprehensive unit and Spring Boot MockMvc integration tests verifying authorized access for `ROLE_ADMIN` / `ROLE_SUPER_ADMIN` and rejection (HTTP 403) for `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_RECRUITER`, `ROLE_INTERVIEWER`, `ROLE_CANDIDATE`, and anonymous callers.
2. **Frontend (`frontend/app/superadmin/search-governance/`)**:
   - Create `index.html`, `search-governance.js`, `search-governance.css`, `search-governance.api.js`.
   - Update `frontend/app/superadmin/components/sidebar/sidebar.js` to include "Search Governance" under `SECURITY & MONITORING`.
   - Provide interactive views for:
     - Platform Overview & Health.
     - Managed Index Lifecycle Registry.
     - Search Governance Policies & Feature Flags.
     - Query Limits & Safety Settings.
     - Immutable Search Governance Audit Log.
3. **Frontend Automated Tests (`frontend/tests/module41-search-governance-admin.test.mjs`)**:
   - Verify Superadmin sidebar navigation item.
   - Verify UI rendering, error handling, loading states, and retry behavior.
   - Verify strict HTML escaping and DOM XSS protection.
   - Verify role-based client-side display restrictions.

---

### 9. Risks and Blockers

- **Risk 1: Credential Leakage in Administrative Overviews**:
  - *Mitigation*: Ensure `SearchGovernanceOverviewDto` and `SearchGovernancePolicyDto` never include `username`, `password`, or TLS private keys from `OpenSearchProperties`.
- **Risk 2: Unsafe Destructive Index Operations**:
  - *Mitigation*: Respect `CanonicalIndexRegistry.isDestructiveOperationPermitted()`; reject any destructive index deletion unless the safeguard is explicitly unlocked by an authorized administrator with audit logging.
- **Risk 3: Privilege Escalation from Company Roles**:
  - *Mitigation*: Server-side Spring Security `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")` and `SecurityFilterChain` matchers guarantee company administrators and owners cannot access governance endpoints.
- **Risk 4: Scope Creep into Later Modules**:
  - *Mitigation*: Do not implement Module 42 (cross-role testing), Module 43 (caching), or Module 45 (observability). Module 41 focuses exclusively on platform administration, audit, and search governance.

