# Module 02 Remediation Backlog — Domain Decoupling & Boundary Alignment
## Prioritized Backlog of Structural, Persistence, and Transactional Refactorings

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** MIGRATION-DELIVERABLE-06  
**Module:** 02 of 50 — Domain Boundaries & Single-Writer Ownership  
**Date:** 2026-10-24  
**Status:** Open / Prioritized  

---

## 1. Backlog Summary by Priority

| Priority | Level Description | Total Items | Target Execution Modules |
|---|---|---|---|
| **P0** | **Critical Blockers:** Must be remediated before any physical service extraction or database split. | 3 | Module 03, Module 04 |
| **P1** | **High Severity:** Blocks independent service compilation and entity independence. | 4 | Module 04, Module 06, Module 07 |
| **P2** | **Medium Severity:** Workflow and performance coupling; eliminates distributed transactions. | 3 | Module 05, Module 08, Module 09 |
| **P3** | **Architectural Polish:** Cleans up duplicate models, improves governance read paths. | 2 | Module 10, Module 14 |

---

## 2. Remediation Item Catalog

### REM-01: Decouple `CompanyMember` from Cross-Domain `User` & `Company` Entities
- **Unique ID:** `REM-01`
- **Priority:** **P0**
- **Affected Domain:** `hyrrapp-company-service` / `hyrrapp-identity-service`
- **Problem & Evidence:**
  `com.hyrrapp.modules.company.entity.CompanyMember` (lines 33-39) declares `@ManyToOne private User user;` and `@ManyToOne private Company company;`. This physical JPA foreign key prevents `company_members` from residing in an isolated company database.
- **Recommended Change:**
  Replace JPA entity associations with scalar surrogate keys:
  ```java
  @Column(name = "user_id", nullable = false)
  private Long userId;

  @Column(name = "company_id", nullable = false)
  private Long companyId;
  ```
- **Dependencies:** None.
- **Risk:** Medium (requires updating queries in `CompanyMemberRepository`).
- **Acceptance Criteria:**
  - `CompanyMember` imports neither `User` nor `Company` entities.
  - All repository methods query by `userId` and `companyId` scalars.
  - Monolith test suite compiles cleanly.
- **Suggested Module:** Module 04 / Module 07
- **Status:** READY FOR IMPLEMENTATION

---

### REM-02: Decouple `JobApplication` from `User` (Candidate and Recruiter) Entities
- **Unique ID:** `REM-02`
- **Priority:** **P0**
- **Affected Domain:** `hyrrapp-application-service` / `hyrrapp-identity-service`
- **Problem & Evidence:**
  `com.hyrrapp.modules.application.entity.JobApplication` (lines 42-46, 110-112) contains `@ManyToOne private User user;` and `@ManyToOne private User assignedRecruiter;`.
- **Recommended Change:**
  Replace entity joins with scalar IDs (`candidateUserId`, `assignedRecruiterId`). Note that `JobApplication` already stores `jobId` and `companyId` as scalars, making this the final step to full entity autonomy.
- **Dependencies:** Gateway user ID header injection (`X-Auth-User-Id`).
- **Risk:** High (application submission and recruiter dashboard queries).
- **Acceptance Criteria:**
  - `JobApplication` entity contains zero JPA references to `User`.
  - Candidate user ID is passed via gateway authentication header.
  - Candidate application submission tests pass.
- **Suggested Module:** Module 04 / Module 08
- **Status:** READY FOR IMPLEMENTATION

---

### REM-03: Eliminate Duplicate Entities in `superadmin` Package
- **Unique ID:** `REM-03`
- **Priority:** **P0**
- **Affected Domain:** `hyrrapp-governance-service` / `hyrrapp-job-service` / `hyrrapp-company-service`
- **Problem & Evidence:**
  `com.hyrrapp.modules.superadmin.entity.JobPosting` and `com.hyrrapp.modules.superadmin.entity.Company` directly mirror entity definitions in the `jobs` and `company` modules, risking schema mapping divergence and Hibernate startup conflicts.
- **Recommended Change:**
  Delete duplicate classes in `superadmin.entity`. Redirect admin controllers to call domain services or read models.
- **Dependencies:** None.
- **Risk:** Low (code cleanup).
- **Acceptance Criteria:**
  - Zero duplicate entity classes across packages.
  - Superadmin controllers compile without local duplicate entities.
- **Suggested Module:** Module 03 / Module 14
- **Status:** READY FOR IMPLEMENTATION

---

### REM-04: Replace Synchronous Form Engine Calls with Feign Client & Cache
- **Unique ID:** `REM-04`
- **Priority:** **P1**
- **Affected Domain:** `hyrrapp-application-service` / `hyrrapp-job-service`
- **Problem & Evidence:**
  `JobApplicationServiceImpl:656-678` injects `DynamicJobFormService` directly from the Spring container to fetch schemas and validate answers on application submission.
- **Recommended Change:**
  Define `JobFormInternalClient` Feign interface. In `JobApplicationService`, call `/internal/v1/jobs/{id}/form-schema` with Redis caching (TTL = 1 hour) and circuit breaking.
- **Dependencies:** Module 03 API contracts.
- **Risk:** Medium (network hop on candidate apply; mitigated by Redis cache).
- **Acceptance Criteria:**
  - `JobApplicationService` has zero compile-time dependencies on `DynamicJobFormServiceImpl`.
  - Application submission succeeds when calling mock Feign client.
- **Suggested Module:** Module 03 / Module 06
- **Status:** READY FOR IMPLEMENTATION

---

### REM-05: Convert `UserProfile` to Independent Scalar Ownership
- **Unique ID:** `REM-05`
- **Priority:** **P1**
- **Affected Domain:** `hyrrapp-profile-service` / `hyrrapp-identity-service`
- **Problem & Evidence:**
  `com.hyrrapp.modules.user.entity.UserProfile:22-26` defines `@OneToOne private User user;`. Prevents splitting Profile into `hyrrapp-profile-service`.
- **Recommended Change:**
  Replace `@OneToOne private User user;` with `@Column(name = "user_id", unique = true) private Long userId;`.
- **Dependencies:** None.
- **Risk:** Low.
- **Acceptance Criteria:**
  - `UserProfile` contains scalar `userId`.
  - Profile retrieval endpoints query by `userId`.
- **Suggested Module:** Module 04 / Module 07
- **Status:** READY FOR IMPLEMENTATION

---

### REM-06: Decouple `Interview` from `JobApplication` Entity
- **Unique ID:** `REM-06`
- **Priority:** **P1**
- **Affected Domain:** `hyrrapp-interview-service` / `hyrrapp-application-service`
- **Problem & Evidence:**
  `com.hyrrapp.modules.interview.entity.Interview:40-43` declares `@ManyToOne private JobApplication application;`.
- **Recommended Change:**
  Replace with `@Column(name = "application_id", nullable = false) private Long applicationId;`.
- **Dependencies:** REM-02.
- **Risk:** Medium.
- **Acceptance Criteria:**
  - `Interview` entity has zero entity joins to `JobApplication`.
  - Interview scheduling verifies application status via REST client.
- **Suggested Module:** Module 04 / Module 09
- **Status:** READY FOR IMPLEMENTATION

---

### REM-07: Implement Transactional Outbox for Domain Event Publishing
- **Unique ID:** `REM-07`
- **Priority:** **P1**
- **Affected Domain:** All Core Services
- **Problem & Evidence:**
  Current monolith emits in-memory Spring ApplicationEvents which cannot reach external microservices and are lost if the process crashes.
- **Recommended Change:**
  Add `outbox_events` table and background polling publisher to all extracted microservices.
- **Dependencies:** Apache Kafka cluster.
- **Risk:** Low.
- **Acceptance Criteria:**
  - Outbox table exists in database schema.
  - Business write + outbox write execute in same ACID transaction.
- **Suggested Module:** Module 05
- **Status:** READY FOR IMPLEMENTATION

---

### REM-08: Replace Synchronous Notification Dispatch with Kafka Consumer
- **Unique ID:** `REM-08`
- **Priority:** **P2**
- **Affected Domain:** `hyrrapp-notification-service`
- **Problem & Evidence:**
  Services directly invoke `JavaMailSender` or email services, adding latency and risking request failure if SMTP is slow.
- **Recommended Change:**
  Extract `hyrrapp-notification-service` to consume `ApplicationSubmittedEvent`, `InterviewScheduledEvent`, and `JobAlertEvent` from Kafka topics.
- **Dependencies:** REM-07.
- **Risk:** Low.
- **Acceptance Criteria:**
  - Core services contain zero email sending logic.
  - Notification service processes events asynchronously.
- **Suggested Module:** Module 05 / Module 08
- **Status:** READY FOR IMPLEMENTATION

---

### REM-09: Decouple Recommendation Queries from Operational Tables
- **Unique ID:** `REM-09`
- **Priority:** **P2**
- **Affected Domain:** `hyrrapp-recommendation-service`
- **Problem & Evidence:**
  Recommendation matching queries join `users`, `profiles`, `skills`, and `jobs` in a single SQL query, blocking database separation.
- **Recommended Change:**
  Build local recommendation read model populated by Kafka events (`ProfileUpdatedEvent`, `JobPublishedEvent`).
- **Dependencies:** REM-07.
- **Risk:** Medium.
- **Acceptance Criteria:**
  - Recommendation service connects only to its own database.
  - Matches generated from local projections.
- **Suggested Module:** Module 10
- **Status:** READY FOR IMPLEMENTATION

---

### REM-10: Migrate SuperAdmin Controllers from Direct Repository Access to Governance APIs
- **Unique ID:** `REM-10`
- **Priority:** **P3**
- **Affected Domain:** `hyrrapp-governance-service`
- **Problem & Evidence:**
  Admin controllers directly inject repositories from all other modules (`UserRepository`, `CompanyRepository`, etc.).
- **Recommended Change:**
  Implement Governance Service event aggregator; admin views query aggregated governance read models.
- **Dependencies:** All core service event streams.
- **Risk:** Medium.
- **Acceptance Criteria:**
  - Admin service contains zero direct database access to other domains' private tables.
- **Suggested Module:** Module 14
- **Status:** READY FOR IMPLEMENTATION
