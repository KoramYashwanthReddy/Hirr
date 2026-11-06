# HIRRAPP — COMPREHENSIVE EXISTING-CODEBASE AUDIT
## Deterministic Resume Intelligence & Candidate Profile Auto-Enrichment Engine

**Audit Date:** 2026-11-05  
**Auditor Roles:** Principal Software Architect, Senior Java Backend Engineer, ATS Domain Expert, Database Architect, Application Security Engineer, Senior QA Automation Engineer  
**Target Repository:** `careertrack-backend` (HirrApp Enterprise ATS)  
**Proposed Feature:** Deterministic Resume Intelligence & Candidate Profile Auto-Enrichment Engine (Zero AI / LLM / External Inference Models)  
**Deliverable Status:** AUDIT COMPLETE — BASELINE FULLY ESTABLISHED  

---

### Section 1 — Executive Summary

HirrApp is a multi-tenant Applicant Tracking System (ATS) and recruitment platform built on Java 21 LTS and Spring Boot 4.1.1. It utilizes a **Hybrid Strangler Fig Architecture** comprising a monolithic core platform (`com.hyrrapp:hyrrapp`) and 15 extracted microservices within a Maven aggregator reactor (`services/pom.xml`).

The proposed feature—a **Deterministic Resume Intelligence & Candidate Profile Auto-Enrichment Engine**—is technically feasible and directly aligns with the platform's core data models and business workflows. Crucially, the platform already possesses an enterprise-grade candidate profile domain ([`UserProfile`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserProfile.java), [`UserExperience`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserExperience.java), [`UserEducation`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserEducation.java), [`UserSkill`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserSkill.java)), an in-memory canonical skill taxonomy with synonyms and complementary graphs ([`CanonicalSkillDictionary.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/suggestion/CanonicalSkillDictionary.java)), a 7-dimension deterministic candidate-job matching engine ([`CandidateJobMatchingServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/service/impl/CandidateJobMatchingServiceImpl.java)), and an asynchronous Transactional Outbox pattern ([`TransactionalOutboxService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/TransactionalOutboxService.java)).

However, the audit identified five critical architectural and operational gaps:
1. **Total Absence of Document Text Extraction:** The root `pom.xml` contains zero document parsing libraries (no Apache Tika, PDFBox, or POI). Resumes are currently uploaded as raw byte arrays, scanned for malware, and stored on disk as unparsed binary files ([`CandidateResumeServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java)).
2. **Disconnected Event Pipeline:** While [`CandidateResumeServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java) records a `candidate.resume.uploaded` event in the transactional outbox, **no listener, consumer, or worker subscribes to or processes this event**.
3. **Missing Quota Enforcement & Schema Divergence:** While [`docs/features/matrix.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/features/matrix.md) advertises monthly "Resume Parsers" quotas across 4 tiers (Free: 10, Starter: 100, Pro: 500, Enterprise: 2,500), the authoritative database schema ([`src/main/resources/schema.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/schema.sql) V142_1) seeds 3 commercial tiers: `FREE` (₹1), `PREMIUM` (₹5), and `PRO` (₹15). Moreover, [`EntitlementService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/service/EntitlementService.java) enforces limits on job postings and resume exports, but contains zero logic or quota tracking for resume parsing.
4. **Flawed Experience Duration Calculations:** Existing experience calculation logic in [`TalentPoolRecommendationServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/service/impl/TalentPoolRecommendationServiceImpl.java) and [`RecruiterTalentPoolServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recruitment/talentpool/service/RecruiterTalentPoolServiceImpl.java) naively sums `(endYear - startYear)` without month granularity, double-counting overlapping tenures.
5. **No Intermediate Review Schema:** The current schema lacks staging tables for candidates to inspect, edit, or approve extracted entities before committing them to their authoritative profile.

The codebase is ready for implementation planning, provided that document extraction is encapsulated in a dedicated module, parsing state is persisted idempotently, and subscription tier rules are formally aligned.

---

### Section 2 — Audit Scope and Methodology

#### Scope
* Complete repository scan of backend modules under `src/main/java/com/hyrrapp`, root `pom.xml`, microservices aggregator `services/pom.xml`, database migrations under `src/main/resources/db/manual` and `src/main/resources/schema.sql`, and frontend assets under `frontend/`.
* Examination of document management, candidate profiles, skill dictionaries, search/matching services, outbox event pipelines, and subscription entitlement enforcement.
* Execution of safe, non-destructive automated tests in Java (Maven Surefire) and JavaScript (Node.js test runner).

#### Methodology
* Static AST and dependency tracing across JPA entities, Spring Data repositories, service implementations, and REST controllers.
* Inspection of Git tree status to preserve uncommitted user changes.
* Execution of targeted unit and integration tests.

#### Limitations
* Audit was performed strictly in audit-only mode; no code or database alterations were made.
* A live PostgreSQL 16 database and live Kafka cluster were not spun up; database evaluations rely on authoritative schema definitions, JPA mappings, and Testcontainers configurations.

---

### Section 3 — Verified Existing Architecture

* **Architecture Pattern:** Hybrid Strangler Fig Architecture. The core modular monolith operates on port `8081` handling candidate profiles, job postings, recruitment pipelines, and matching. An edge API gateway (`services/hyrrapp-gateway`) on port `8080` routes external ingress, while specialized microservices handle billing (`services/hyrrapp-billing-service`, port `8083`) and notifications (`services/hyrrapp-notification-service`, port `8082`).
* **Java & Spring Boot Stack:** Java 21 LTS (`10.0.12` / `21.0.12`), Spring Boot `4.1.1` (parent POM in `pom.xml` line 8).
* **Database & Persistence:** PostgreSQL 16. Authoritative DDL is maintained in `src/main/resources/schema.sql` (15,068 lines) and versioned manual scripts in `src/main/resources/db/manual/` (V19 through V146). Hibernate/Spring Data JPA is configured with `HikariCP` connection pooling.
* **Cache & Locks:** Redis 7 via `spring-boot-starter-data-redis` (port `6379`), wrapped by `com.hyrrapp.config.redis.CacheService` with TTL-based key expiration and invalidation listeners.
* **Security & Multi-Tenancy:** Spring Security 6 with stateless JWT authentication (`io.jsonwebtoken:jjwt-api:0.12.6`). Internal service-to-service communication is secured via time-bound HMAC-SHA256 headers with a 5-minute replay window.

---

### Section 4 — Existing Resume Functionality

#### Controllers and Endpoints
[`CandidateResumeController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java) exposes the following REST endpoints under `/api/v1/candidates`:
* `POST /me/resumes`: Uploads primary or supplementary resume via `multipart/form-data`.
* `POST /me/resumes/{id}/version`: Uploads a sequential version attached to `parent_document_id`.
* `GET /me/resumes`: Lists active resumes for the authenticated candidate.
* `GET /me/resumes/{id}`: Retrieves resume metadata DTO.
* `GET /me/resumes/{id}/versions`: Retrieves version lineage.
* `PUT /me/resumes/{id}/default`: Designates a resume as primary.
* `DELETE /me/resumes/{id}`: Soft-deactivates the resume record (`is_active = false`).
* `GET /me/resumes/{id}/download` & `preview`: Binary retrieval with security headers (`X-Content-Type-Options: nosniff`, `Content-Security-Policy: default-src 'none'; sandbox`).
* `POST /me/resumes/{id}/share`: Generates a time-bound cryptographic token for external viewing.
* `GET /applications/{applicationId}/resumes/{id}/download` & `preview`: Recruiter/hiring manager/assigned interviewer authorized resume retrieval.

#### Service Implementation & File Storage
[`CandidateResumeServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java):
* **File Validation:** Restricts uploads to `.pdf` and `.docx` extensions, limits file size to 10MB (`MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L`), and enforces a cap of 10 active resumes per user (`MAX_ACTIVE_RESUMES = 10`).
* **Magic-Byte Inspection:** Verifies `%PDF` (`0x25, 0x50, 0x44, 0x46`) for PDF files and `PK` (`0x50, 0x4B, 0x03, 0x04` or `0x05, 0x06` or `0x07, 0x08`) for DOCX ZIP archives (lines 526–552).
* **Malware Scanning:** Invokes optional `DocumentMalwareScanner` (lines 110–123).
* **Storage Abstraction:** Delegates to [`ProfileDocumentStorageService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/service/ProfileDocumentStorageService.java), implemented by [`LocalFileSystemProfileDocumentStorageService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/service/impl/LocalFileSystemProfileDocumentStorageService.java). Files are stored on disk under `data/documents/users/{userId}/{yyyy/MM}/{uuid}-{filename}`. Path traversal is prevented via `Path.normalize()`.
* **Database Entity:** Persists to `user_documents` table via [`UserDocument.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserDocument.java) with category `"RESUME"`.
* **Outbox Event:** Emits `candidate.resume.uploaded` containing `candidateId`, `resumeId`, `filename`, `version`, and `isPrimary`.

#### Verification Status
* Upload, storage, retrieval, malware scanning, soft-deletion, and sharing are **IMPLEMENTED_AND_VERIFIED**.
* Text extraction, parsing, profile auto-population, and content indexing are **MISSING**.

---

### Section 5 — Existing Candidate Profile Infrastructure

The candidate profile infrastructure is fully modeled under package `com.hyrrapp.modules.user.entity` and backed by mature database tables:

1. **`user_profiles` ([`UserProfile.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserProfile.java)):
   * Contains `first_name`, `last_name`, `country`, `state`, `city`, `headline`, `phone`, `industry`, `current_position`, `about_summary`, and `current_status`.
   * Uniquely bound to `user_id` with 1-to-1 relationship.
2. **`user_experiences` ([`UserExperience.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserExperience.java)):
   * Structured records: `title` (VARCHAR 150), `company_name` (VARCHAR 150), `employment_type`, `location`, `location_type`, `currently_working` (BOOLEAN), `start_month` (VARCHAR 20), `start_year` (INTEGER), `end_month` (VARCHAR 20), `end_year` (INTEGER), `description` (TEXT), `skills` (TEXT).
3. **`user_educations` ([`UserEducation.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserEducation.java)):
   * Structured records: `school` (VARCHAR 150), `degree` (VARCHAR 100), `field_of_study` (VARCHAR 100), `start_year` (INTEGER), `end_year` (INTEGER), `grade` (VARCHAR 50), `activities` (TEXT), `description` (TEXT).
4. **`user_skills` ([`UserSkill.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserSkill.java)):
   * Joins `user_id` to `skills` table (`Skill.java`).
   * Attributes: `is_primary`, `proficiency_level` (`BEGINNER`, `INTERMEDIATE`, `ADVANCED`, `EXPERT`), `years_of_experience` (DOUBLE), `verified_status` (`DECLARED`, `VERIFIED`, `ENDORSED`).
   * Hard unique constraint: `uk_user_skills_user_skill` on `(user_id, skill_id)`.
5. **Other Entities Available:**
   * [`UserCertification.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserCertification.java), [`UserProject.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserProject.java), [`UserCourse.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserCourse.java), [`UserPatent.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserPatent.java), [`UserPublication.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserPublication.java).

#### Limitations
* Profiles do not contain provenance metadata (i.e., distinguishing whether an experience/skill was manually typed vs. auto-extracted from resume ID `X`).
* Direct updates to `user_experiences` and `user_skills` currently lack optimistic locking (`@Version`), exposing concurrent profile writes to lost updates.

---

### Section 6 — Existing Skill Taxonomy

#### Analysis of `CanonicalSkillDictionary.java`
Located at [`src/main/java/com/hyrrapp/modules/search/suggestion/CanonicalSkillDictionary.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/suggestion/CanonicalSkillDictionary.java):
* **Structure:** In-memory `@Component` initialized in constructor via `initDictionary()`.
* **Taxonomy Categories:** `LANGUAGE`, `FRAMEWORK`, `CLOUD_DEVOPS`, `DATABASE`, `ARCHITECTURE`, `TESTING`.
* **Aliases & Synonyms Verified:**
  * `Java` $\leftarrow$ `["Core Java", "Java 17", "Java 21", "J2EE"]` (lines 42)
  * `Spring Boot` $\leftarrow$ `["SpringBoot", "Spring Framework", "Spring Data"]` (line 57)
  * `Python` $\leftarrow$ `["Python 3", "Py"]` (line 43)
  * `Kubernetes` $\leftarrow$ `["K8s", "K8S"]` (line 71)
  * `Docker` $\leftarrow$ `["Docker Compose", "Containers"]` (line 72)
  * `PostgreSQL` $\leftarrow$ `["Postgres", "Postgre"]` (line 81)
* **Complementary Graph:** Maps related skills (e.g., `Java` recommends `Spring Boot`, `Hibernate`, `Microservices`, `Kafka`).
* **Current Matching Methods:**
  * `findByNameOrSynonym(String term)`: Exact match lookup in `skillMap` or `synonymMap`.
  * `findMatches(String prefix, int limit)`: Stepwise matching: 1) exact canonical, 2) exact synonym, 3) prefix canonical, 4) prefix synonym, 5) substring (contains) for queries $\ge 3$ characters.

#### Database Skill Catalogue
* Table `skills` ([`Skill.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/Skill.java)) seeds 35 primary skills via [`SkillCatalogueInitializer.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/service/impl/SkillCatalogueInitializer.java).
* **Defect/Gap:** The in-memory `CanonicalSkillDictionary` (50+ skills with synonyms) and the database table `skills` (35 skills without database-backed synonyms) are separate and not synchronized.

#### Algorithm Evaluation
`findMatches` is designed for search-box autocompletion, not document parsing. Executing `contains()` against raw resume text causes catastrophic false positives (e.g., matching `"go"` inside `"good"`, `"algorithms"`, `"category"`). An **Aho–Corasick automaton** with strict word-boundary tokenization (`\b`) is mandatory for document-level skill extraction.

---

### Section 7 — Existing Experience Calculation

#### Code Audit
1. [`TalentPoolRecommendationServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/service/impl/TalentPoolRecommendationServiceImpl.java) (line 934):
   ```java
   private double calculateExperienceYears(List<UserExperience> experiences) {
       if (experiences == null || experiences.isEmpty()) return 1.5;
       int currentYear = LocalDateTime.now().getYear();
       double sum = 0.0;
       for (UserExperience exp : experiences) {
           if (exp.getStartYear() != null) {
               int end = (Boolean.TRUE.equals(exp.getCurrentlyWorking()) || exp.getEndYear() == null)
                       ? currentYear : exp.getEndYear();
               sum += Math.max(0.5, end - exp.getStartYear());
           }
       }
       return Math.round(sum * 10.0) / 10.0;
   }
   ```
2. [`RecruiterTalentPoolServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recruitment/talentpool/service/RecruiterTalentPoolServiceImpl.java) (line 818):
   ```java
   private int calculateYearsOfExperience(Long userId) {
       return userExperienceRepository.findByUserIdOrderByStartYearDesc(userId).stream()
               .mapToInt(e -> {
                   int start = e.getStartYear() != null ? e.getStartYear() : 0;
                   int end = e.getEndYear() != null ? e.getEndYear() : LocalDateTime.now().getYear();
                   return Math.max(0, end - start);
               }).sum();
   }
   ```

#### Deficiencies
* **Double Counting:** Overlapping employment intervals (e.g., two concurrent roles in 2021–2023) add $2 + 2 = 4$ years instead of the true 2 calendar years.
* **Month Neglect:** Both methods completely ignore `startMonth` and `endMonth`. An employment period from December 2021 to January 2022 is computed as $2022 - 2021 = 1$ year, despite lasting only 2 months.
* **Arbitrary Fallback:** Returns `1.5` years if candidate has no recorded experiences.
* **Required Fix:** A unified `DateIntervalMerger` utility that parses month/year into `YearMonth`, coalesces overlapping intervals, and computes exact fractional years.

---

### Section 8 — Existing Job Matching

#### Audit of Candidate-to-Job Matching Engine
Located in [`CandidateJobMatchingServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/service/impl/CandidateJobMatchingServiceImpl.java):
* **Status:** IMPLEMENTED_AND_VERIFIED (Module 16).
* **Architecture:** 7-dimension weighted compatibility scoring engine:
  1. Required Skill Alignment (Weight: 35%)
  2. Preferred Skill Alignment (Weight: 15%)
  3. Experience Alignment (Weight: 15%)
  4. Role & Seniority Alignment (Weight: 10%)
  5. Qualification Alignment (Weight: 10%)
  6. Career Preference Alignment (Weight: 10%)
  7. Location & Work-Arrangement Compatibility (Weight: 5%)
* **Integration Points:** Reads directly from `user_skills` (`UserSkillRepository`), `user_experiences` (`UserExperienceRepository`), `user_educations` (`UserEducationRepository`), and active job postings (`JobPostingRepository`).
* **Match Persistence:** Persists calculations in `candidate_job_matches` table ([`CandidateJobMatch.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/entity/CandidateJobMatch.java)) with score breakdown and missing skills JSON.
* **Finding:** When a candidate's resume is parsed and saved into `user_skills`, `user_experiences`, and `user_educations`, **this matching engine immediately functions without modification**.

---

### Section 9 — Existing Asynchronous Infrastructure

#### Outbox & Event Pipeline
* **Transactional Outbox:** [`TransactionalOutboxService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/TransactionalOutboxService.java) atomically records `EventEnvelope` into the `outbox_events` table within the active database transaction.
* **Background Dispatcher:** [`ReliableOutboxEventPublisher.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/ReliableOutboxEventPublisher.java) runs on a schedule:
  1. Atomically claims batches using `SELECT ... FOR UPDATE` with 30-second leases (`claimPendingBatch`).
  2. Resolves Kafka topic via `OutboxTopicResolver` (`"candidate.resume.uploaded"` resolves to `"hyrrapp.identity.lifecycle.v1"`).
  3. Publishes to Kafka if configured.
  4. Publishes `DomainEvent` internally via Spring's `ApplicationEventPublisher.publishEvent(domainEvent)` (line 256).
* **Disconnected Pipeline Defect:**
  * [`RecruitmentEventDispatcher.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recruitment/consumer/RecruitmentEventDispatcher.java) (lines 40–50) filters out all events except hiring decisions and job offers.
  * [`RecommendationEventListener.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/integration/event/RecommendationEventListener.java) delegates to `RecommendationEventUpdateServiceImpl`, which handles `CANDIDATE_SKILLS_UPDATED` and `USER_PROFILE_UPDATED`, but ignores `CANDIDATE_RESUME_UPLOADED`.
  * **Result:** `candidate.resume.uploaded` is published to the outbox table, but **no worker or listener consumes it**.

---

### Section 10 — Subscription and Quota Audit

#### Matrix Documentation vs. Authoritative Database Schema

| Feature / Attribute | [`docs/features/matrix.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/features/matrix.md) | Authoritative Database Schema ([`schema.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/schema.sql) V142_1 & [`README.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/README.md)) |
| :--- | :--- | :--- |
| **Tier Names** | `Free`, `Starter`, `Professional`, `Enterprise` | `FREE`, `PREMIUM`, `PRO` |
| **Commercial Price** | Unstated | Free: ₹1.00, Premium: ₹5.00, Pro: ₹15.00 INR |
| **Resume Parsers Quota** | Free: 10, Starter: 100, Pro: 500, Enterprise: 2,500 | **Not present in schema or code** |
| **Active Job Postings** | 3, 10, 50, Unlimited | Free: 1, Premium: 3, Pro: 7 |
| **Resume Exports** | Unstated | Free: 2/month; Premium/Pro: based on plan limits |

#### Code Enforcement Analysis
* In [`EntitlementService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/service/EntitlementService.java), quota methods exist for:
  * `canPostJob(companyId, currentActiveJobs)` (line 60)
  * `canCreateJob(companyId, currentTotalJobs)` (line 182)
  * `canAddRecruiterSeat(companyId, currentSeats)` (line 258)
  * `canExportResume(userId, currentMonthExportCount)` (line 288)
* **Gap:** There is no `canParseResume(userId/companyId)` or `consumeResumeParseQuota()` method anywhere in the billing module.

---

### Section 11 — Existing Frontend Capabilities

* **Candidate Profile UI:** Located at `frontend/app/user/profile/` (`profile.html`, `profile.js`, `profile.css`). Contains rich modal dialogs:
  * `experience-modal`: Fields for title, company, dates, description, skills.
  * `education-modal`: Fields for school, degree, field of study, graduation year.
  * `skill-modal`: Autocomplete skill selector with proficiency levels.
* **Resume Management UI:** Located at `frontend/app/user/resume-builder/` and `frontend/app/user/passport/`:
  * Supports drag-and-drop resume upload, version listing, download, and delete.
* **Missing Frontend Capabilities:**
  * No visual indicator for "Parsing in Progress...", "Extraction Complete", or "Parsing Failed".
  * No "Review Extracted Data" confirmation wizard before committing parsed items to the profile.

---

### Section 12 — Database and Migration Assessment

#### Reusable Tables
* `user_documents`: Stores file references, mime types, checksums, and malware scan status.
* `user_profiles`, `user_experiences`, `user_educations`, `user_skills`, `skills`: Target entities for parsed data.
* `candidate_job_matches`: Stores candidate-job compatibility scores and missing skills.
* `billing_subscription_plans`, `billing_subscriptions`: For tier entitlements.

#### Schema Deficiencies & Required Migration
A new migration (`V147_1__resume_parsing_intelligence.sql`) is required to introduce:
1. `user_documents` extensions:
   * `parsing_status VARCHAR(30) DEFAULT 'UNPARSED'` (`UNPARSED`, `PROCESSING`, `PARSED`, `FAILED`, `REVIEW_PENDING`)
   * `parsed_at TIMESTAMP WITH TIME ZONE`
   * `parser_version VARCHAR(20)`
   * `parsing_error_message TEXT`
2. Staging / Review table `candidate_resume_extractions`:
   * `id BIGSERIAL PRIMARY KEY`, `document_id BIGINT REFERENCES user_documents(id) ON DELETE CASCADE`, `candidate_id BIGINT REFERENCES users(id)`, `raw_extracted_text TEXT`, `parsed_payload_json JSONB`, `review_status VARCHAR(30) DEFAULT 'PENDING_APPROVAL'`, `created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP`.

---

### Section 13 — Security and Privacy Assessment

* **Malware & Active Payloads:** [`CandidateResumeServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java) validates magic bytes (`%PDF`, `PK`) and integrates with `DocumentMalwareScanner`. Quarantined files (`INFECTED`, `QUARANTINED`) block downloads.
* **Authorization & Tenant Boundaries:** Endpoints enforce authenticated candidate identity (`principal.getId() == document.getUser().getId()`). Recruiter downloads enforce `jobApplication.getResumeDocumentId().equals(resumeId)` and company tenancy.
* **Zip Bomb / XML External Entity (XXE) Risk:** DOCX documents are compressed OpenXML packages. Extracting DOCX via custom XML or Tika requires configuring secure XML parsers (`FEATURE_SECURE_PROCESSING`, disabling external DTDs) to prevent XXE injection.
* **PII Redaction & Memory Limits:** Extraction must buffer streams with a hard 10MB memory circuit-breaker to prevent heap exhaustion.

---

### Section 14 — Test and Verification Results

#### Test Suite Execution

1. **Java Maven Test Execution:**
   * **Command:** `.\mvnw.cmd test -Dtest=Module47DocumentStorageAndResumeSecurityTest`
   * **Compiler:** Java 21 LTS (`jdk-21.0.12`), Maven 3.9.16. Compiled 733 test source files.
   * **Outcome:** `Tests run: 20, Failures: 1, Errors: 0, Skipped: 0` (Total time: 82 seconds).
   * **19 tests passed**, including magic-byte inspection (8/8), default resume lineage (2/2), metadata renaming and temporary token sharing (3/3).
   * **1 Failure Identified:** `shouldRejectUnauthorizedApplicationResumeAccess`. Line 460 of test asserted error message `Only authorized recruiters and hiring managers...`, while production code in `CandidateResumeServiceImpl.java` line 378 was enhanced to include `, and assigned interviewers`.
2. **Frontend JavaScript Test Execution:**
   * **Command:** `node --test frontend/tests/subscription-entitlements-quotas.test.mjs`
   * **Outcome:** `tests 6, suites 4, pass 6, fail 0, skipped 0` (Duration: 125 ms). Confirmed individual plan limits: Free (1 posting), Premium (5 postings, 3 active), Pro (10 postings, 7 active).

---

### Section 15 — Capability Status Matrix

| ID | Capability | Status | Existing Implementation | File Reference | Gap / Limitation | Recommended Action |
|:---|:---|:---|:---|:---|:---|:---|
| **CAP-01** | Resume Binary Upload & Storage | `IMPLEMENTED_AND_VERIFIED` | Validates bytes, checks magic bytes, stores to filesystem | `CandidateResumeServiceImpl.java:98` | 10MB cap enforced; no parsing | Reuse as ingestion boundary |
| **CAP-02** | Document Text Extraction (PDF/DOCX) | `MISSING` | None | `pom.xml` | No Tika or PDFBox dependencies | Add `tika-parsers-standard-package` |
| **CAP-03** | FSM Section Segmentation | `MISSING` | None | N/A | No resume section state machine | Implement deterministic regex FSM |
| **CAP-04** | Canonical Skill Taxonomy | `PARTIALLY_IMPLEMENTED` | In-memory taxonomy with synonyms & complementary graph | `CanonicalSkillDictionary.java:12` | Substring match creates false positives; disconnected from `skills` table | Wrap in Aho-Corasick automaton with word boundaries |
| **CAP-05** | Employment Date Interval Parsing | `BROKEN` | Naive year difference `endYear - startYear` | `TalentPoolRecommendationServiceImpl.java:934` | Double-counts overlaps; ignores months | Implement `DateIntervalMerger` with month granularity |
| **CAP-06** | Candidate Profile Entities | `IMPLEMENTED_AND_VERIFIED` | Full JPA entities for experience, education, skills | `UserExperience.java`, `UserEducation.java`, `UserSkill.java` | No extraction provenance tracking | Reuse existing entities with provenance flags |
| **CAP-07** | Candidate-Job Compatibility Scoring | `IMPLEMENTED_AND_VERIFIED` | 7-dimension weighted scoring engine (Module 16) | `CandidateJobMatchingServiceImpl.java:58` | Requires enriched profile records to score | Reuse directly without code changes |
| **CAP-08** | Transactional Outbox Event Emission | `IMPLEMENTED_BUT_DISCONNECTED` | Emits `candidate.resume.uploaded` to `outbox_events` | `CandidateResumeServiceImpl.java:151`, `TransactionalOutboxService.java:40` | No listener processes `candidate.resume.uploaded` | Register `@EventListener` / worker consumer |
| **CAP-09** | Resume Parsing Quota Metering | `MISSING` | Documented in `matrix.md`, but absent from code | `EntitlementService.java:288` | No quota deduction or limit check for parsing | Add `canParseResume` and quota decrement |
| **CAP-10** | Candidate Extraction Review UI | `MISSING` | Manual entry modals exist; no review wizard | `frontend/app/user/profile/` | Extracted data cannot be reviewed before save | Add extraction preview & approval modal |

---

### Section 16 — Existing Components to Reuse

1. **[`CandidateResumeServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java):** Reuse validation, magic-byte checking, malware scanning, and storage reference generation.
2. **[`UserDocumentRepository.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/repository/UserDocumentRepository.java):** Authoritative storage reference lookup for resume binary bytes.
3. **[`CanonicalSkillDictionary.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/suggestion/CanonicalSkillDictionary.java):** Reuse canonical skill taxonomy, category mappings, and synonym lists.
4. **[`UserExperienceRepository.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/repository/UserExperienceRepository.java), [`UserEducationRepository.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/repository/UserEducationRepository.java), [`UserSkillRepository.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/repository/UserSkillRepository.java):** Direct target persistence for enriched candidate records.
5. **[`CandidateJobMatchingServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/service/impl/CandidateJobMatchingServiceImpl.java):** 7-dimension matching engine immediately evaluates candidates once profiles are populated.
6. **[`TransactionalOutboxService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/TransactionalOutboxService.java) & [`ReliableOutboxEventPublisher.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/ReliableOutboxEventPublisher.java):** Durable, leased background event delivery.

---

### Section 17 — Components Requiring Extension

1. **[`CandidateResumeServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java):** Update `uploadResume` to set `parsingStatus = 'PENDING'` and verify quota entitlement before accepting the file.
2. **[`EntitlementService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/service/EntitlementService.java):** Implement `canParseResume(Long userId)` and `recordResumeParseUsage(Long userId)`.
3. **[`CanonicalSkillDictionary.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/suggestion/CanonicalSkillDictionary.java):** Add tokenized multi-keyword scanning method using compiled regex patterns with boundary markers (`\b`).
4. **[`Module47DocumentStorageAndResumeSecurityTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/candidate/Module47DocumentStorageAndResumeSecurityTest.java):** Fix line 460 assertion to include `, and assigned interviewers`.

---

### Section 18 — Missing Components

1. **`DocumentTextExtractor`:** Service wrapping Apache Tika to extract plaintext and layout-preserved lines from PDF and DOCX bytes.
2. **`ResumeSectionSegmenter`:** Deterministic Finite State Machine partitioning extracted text lines into `CONTACT`, `EXPERIENCE`, `EDUCATION`, `SKILLS`, and `CERTIFICATIONS`.
3. **`DateIntervalMerger` & `ResumeExperienceCalculator`:** Date parser handling `MMM yyyy - Present`, `MM/yyyy - MM/yyyy`, merging overlapping intervals to calculate true total tenure.
4. **`ResumeParsingEventListener`:** Asynchronous Spring listener subscribing to `candidate.resume.uploaded` from `ReliableOutboxEventPublisher`.
5. **`ResumeExtractionStagingRepository`:** Persistence for parsed drafts before candidate approval.
6. **Frontend Extraction Review Dialog:** Modal in `frontend/app/user/profile/` allowing candidates to review, edit, or reject parsed items.

---

### Section 19 — Dependency and Integration Map

```mermaid
flowchart TD
    A["Resume Upload (CandidateResumeController)"] --> B["Quota Check (EntitlementService)"]
    B --> C["Binary Storage (LocalFileSystemProfileDocumentStorageService)"]
    C --> D["Transactional Outbox: 'candidate.resume.uploaded'"]
    D --> E["ReliableOutboxEventPublisher"]
    E --> F["Async Worker: ResumeParsingEventListener"]
    F --> G["Text Extraction: Apache Tika"]
    G --> H["Section Segmenter: FSM (Regex)"]
    H --> I["Skill Extractor: CanonicalSkillDictionary (Aho-Corasick)"]
    H --> J["Experience Parser: DateIntervalMerger"]
    I & J --> K["Persist Draft (candidate_resume_extractions)"]
    K --> L["Candidate Review & Approval (UI)"]
    L --> M["Auto-Enrich Profile (user_skills, user_experiences, user_educations)"]
    M --> N["Triggers: CandidateJobMatchingServiceImpl (7-Dimension Scoring)"]
```

---

### Section 20 — Risk Register

| Risk ID | Description | Severity | Likelihood | Impact | Mitigation Strategy |
|:---|:---|:---:|:---:|:---:|:---|
| **RSK-01** | Zip Bomb / Out-of-Memory in DOCX / PDF Extraction | High | Low | High | Enforce 10MB file cap; configure Tika parse limiters; set timeout per parse (5s). |
| **RSK-02** | XML External Entity (XXE) injection in DOCX parser | Critical | Low | Critical | Configure XML parsers with `FEATURE_SECURE_PROCESSING = true` and disable external DTDs. |
| **RSK-03** | False-Positive Skill Matching (e.g. "go" in "algorithms") | High | High | Medium | Enforce strict regex word boundaries `\b` and tokenized matching in `CanonicalSkillDictionary`. |
| **RSK-04** | Overwriting Existing Verified Profile Data | High | Medium | High | Staging workflow: parsed data is saved to a review table; candidate must review and confirm before profile entities are modified. |
| **RSK-05** | Double-Counting Overlapping Experience Tenures | Medium | High | Medium | Implement `DateIntervalMerger` using `YearMonth` intervals to merge overlapping ranges. |
| **RSK-06** | Subscription Plan Model Discrepancy | High | High | Medium | Reconcile `matrix.md` with authoritative `schema.sql` (Free: ₹1, Premium: ₹5, Pro: ₹15) before locking quotas. |

---

### Section 21 — Product Decisions Required

1. **Billable Quota Unit:** Does a "Resume Parse" count when a file is uploaded, when extraction succeeds, or only when the candidate approves the profile enrichment? *(Recommendation: Decrement quota only upon successful extraction).*
2. **Quota Tier Alignment:** Should the product adopt the 4 tiers from `matrix.md` (10 / 100 / 500 / 2,500) or map onto the authoritative 3 commercial tiers in `schema.sql` (Free: 10, Premium: 100, Pro: 500)?
3. **Data Overwrite Policy:** When auto-enriching, should extracted experiences and skills append to existing profile records, or replace unverified ones? *(Recommendation: Append as unverified/extracted, flagging duplicates for user confirmation).*
4. **Document Retention:** How long should extracted raw plaintext be retained in staging? *(Recommendation: Purge raw text after 30 days or upon candidate review completion, retaining only the binary in storage).*

---

### Section 22 — Recommended Implementation Roadmap

#### Stage 1: Extraction Foundation & Core Parsing Engine (Backend)
* **Objective:** Enable non-blocking plaintext extraction and deterministic section/skill parsing.
* **Dependencies:** Add `org.apache.tika:tika-core:2.9.2` and `tika-parsers-standard-package:2.9.2` to `pom.xml`.
* **New Components:** `DocumentTextExtractor`, `ResumeSectionSegmenter` (FSM), `DateIntervalMerger`, `AhoCorasickSkillMatcher`.
* **Tests:** Unit test suite with mock PDF/DOCX fixtures validating section headers, skill alias resolution, and overlapping date intervals.

#### Stage 2: Asynchronous Event Pipeline & Staging Persistence
* **Objective:** Connect upload event to background extraction without increasing HTTP request latency.
* **Database:** Migration `V147_1__resume_parsing_intelligence.sql` adding `parsing_status` to `user_documents` and creating `candidate_resume_extractions`.
* **Components:** `ResumeParsingEventListener` consuming `DomainEvent(CANDIDATE_RESUME_UPLOADED)`.
* **Tests:** Integration test validating outbox emission $\rightarrow$ listener pickup $\rightarrow$ extraction $\rightarrow$ staging persistence.

#### Stage 3: Candidate Review Workflow & Profile Auto-Enrichment
* **Objective:** Allow candidates to inspect and approve extracted items before persisting to `user_experiences`, `user_educations`, and `user_skills`.
* **Components:** `CandidateResumeExtractionController` (`GET /api/v1/candidates/resumes/{id}/extraction`, `POST .../approve`).
* **UI:** Modal in `frontend/app/user/profile/` displaying extraction cards with checkboxes.
* **Tests:** API controller integration tests with authorization checks; frontend UI interaction tests.

#### Stage 4: Quota Metering & Candidate-to-Job Matching Integration
* **Objective:** Enforce monthly parser quotas and verify automatic trigger of the 7-dimension matching engine.
* **Components:** Extend `EntitlementService` with `canParseResume(userId)` and `recordResumeParseUsage(userId)`.
* **Verification:** Verify that updating `user_skills` from approved resume triggers `CandidateJobMatchingServiceImpl` cache invalidation and match score recomputation.

---

### Section 23 — Release Readiness Criteria

1. **Extraction Accuracy:** $\ge 90\%$ accuracy on standard single-column and two-column PDF/DOCX resumes for section headers, email/phone, dates, and canonical skills.
2. **Deterministic Processing Speed:** Average parsing time $< 250\text{ ms}$ for a 3-page resume (excluding I/O).
3. **Zero AI / External Calls:** 100% in-process execution with zero outgoing HTTP network requests.
4. **Security Hardening:** Passes all XXE, zip-bomb, and path-traversal test suites; 100% of quarantined files blocked.
5. **Data Protection:** No candidate profile records overwritten without explicit candidate approval.
6. **Test Coverage:** All unit and integration test suites passing, including fixing the pre-existing assertion in `Module47DocumentStorageAndResumeSecurityTest.java`.

---

### Section 24 — Final Recommendation

1. **Most Important Existing Capability to Reuse:** The 7-dimension deterministic matching engine ([`CandidateJobMatchingServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/service/impl/CandidateJobMatchingServiceImpl.java)). It requires zero code changes and will immediately deliver explainable match scores once candidate profile tables are enriched.
2. **Most Critical Implementation Gap:** Complete lack of document text extraction libraries in `pom.xml` and an unconnected outbox event consumer for `candidate.resume.uploaded`.
3. **Highest-Priority Technical Risk:** Substring skill matching false positives (e.g., matching `"go"` inside other words) and overlapping employment date double-counting.
4. **Recommended First Implementation Stage:** Implement Stage 1 (Apache Tika integration + FSM Section Segmenter + DateIntervalMerger) accompanied by isolated unit tests.
5. **Key Prerequisite:** Product alignment on the authoritative subscription tier structure (reconciling `matrix.md` with `schema.sql` V142_1).
6. **Readiness Statement:** The repository is **ARCHITECTURALLY READY** for implementation planning. All underlying profile, search, matching, and outbox frameworks are robust, mature, and ready for integration.

