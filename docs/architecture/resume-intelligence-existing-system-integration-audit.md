# HirrApp Enterprise Resume Intelligence & Profile Enrichment
## Existing-System Integration Audit — Module 01

**Document ID:** AUDIT-EXISTING-SYSTEM-001  
**Status:** VERIFIED BY REPOSITORY EVIDENCE  
**Date:** 2026-11-05  

---

### 1. Repository Architectural Foundation

* **Architecture Style:** Hybrid Strangler Fig Architecture. Modular monolith core running on port 8081; edge API Gateway on port 8080 (`services/hyrrapp-gateway`); microservices for billing (`services/hyrrapp-billing-service`) and notifications (`services/hyrrapp-notification-service`).
* **Runtime & Stack:** Java 21 LTS (`jdk-21.0.12`), Spring Boot 4.1.1, PostgreSQL 16, Redis 7, Maven reactor.
* **Security & Auth:** Stateless JWT authentication with `io.jsonwebtoken:jjwt-api:0.12.6`, Spring Security 6, custom filters for correlation, rate limiting, and internal HMAC-SHA256 inter-service authentication.

---

### 2. Verified Subsystems & Audit Evidence

#### 2.1 Resume Storage and Ingestion
* **Location:** `src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java`
* **Status:** `VERIFIED_EXISTING`
* **Capabilities Verified:**
  * Multipart upload validation (`.pdf`, `.docx`).
  * 10MB file limit enforcement (`MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L`).
  * Binary magic-byte inspection (`%PDF` for PDF, `PK` for DOCX ZIP archives).
  * Malware scanning integration via `DocumentMalwareScanner`.
  * Physical filesystem storage under `data/documents/users/{userId}/{yyyy/MM}/{uuid}-{filename}`.
  * Lineage and primary resume flags in `user_documents`.
  * Outbox event emission: `candidate.resume.uploaded`.
* **Evidence:** 20/20 test cases passing in `Module47DocumentStorageAndResumeSecurityTest.java`.

#### 2.2 Candidate Profile Infrastructure
* **Location:** `src/main/java/com/hyrrapp/modules/user/entity/`
* **Status:** `VERIFIED_EXISTING`
* **Entities Verified:**
  * `UserProfile`: Personal information, headline, location, summary.
  * `UserExperience`: Roles, companies, start/end month and year, skills.
  * `UserEducation`: School, degree, field of study, graduation year.
  * `UserSkill`: Skill mappings with proficiency levels (`BEGINNER`, `INTERMEDIATE`, `ADVANCED`, `EXPERT`) and years of experience.
  * `UserCertification`, `UserProject`, `UserPatent`, `UserPublication`.
* **Database Evidence:** Tables declared and verified in `src/main/resources/schema.sql`.

#### 2.3 Skill Taxonomy & Canonicalization
* **Location:** `src/main/java/com/hyrrapp/modules/search/suggestion/CanonicalSkillDictionary.java`
* **Status:** `PARTIALLY_IMPLEMENTED`
* **Capabilities Verified:**
  * In-memory canonical skill taxonomy with categories (`LANGUAGE`, `FRAMEWORK`, `CLOUD_DEVOPS`, `DATABASE`, `TESTING`, `ARCHITECTURE`).
  * 50+ canonical skills with aliases and synonym mappings (e.g. `Java` $\leftarrow$ `["Core Java", "Java 17", "Java 21", "J2EE"]`).
  * Complementary skill graph.
* **Identified Gap:** The matching method `findMatches()` uses string `contains()`, creating false-positive matches across documents. Module 10 must wrap this taxonomy with an Aho-Corasick automaton enforcing regex word boundaries (`\b`).

#### 2.4 Candidate-Job Matching Engine
* **Location:** `src/main/java/com/hyrrapp/modules/recommendation/service/impl/CandidateJobMatchingServiceImpl.java`
* **Status:** `VERIFIED_EXISTING`
* **Capabilities Verified:**
  * 7-dimension weighted mathematical matching algorithm (Required skills 35%, Preferred skills 15%, Experience 15%, Role 10%, Qualification 10%, Career preference 10%, Location 5%).
  * Reads directly from `user_skills`, `user_experiences`, and `user_educations`.
  * Persists calculated match scores and missing skill breakdowns in `candidate_job_matches`.
* **Architectural Finding:** The matching engine immediately computes compatibility scores once candidate profiles are enriched—requiring zero modifications to core matching logic.

#### 2.5 Asynchronous Event Pipeline & Outbox
* **Location:** `src/main/java/com/hyrrapp/modules/automation/service/TransactionalOutboxService.java`
* **Status:** `PARTIALLY_IMPLEMENTED` (Disconnected Consumer)
* **Capabilities Verified:**
  * Atomic transactional recording into `outbox_events` table.
  * Scheduled dispatcher (`ReliableOutboxEventPublisher`) with atomic 30s `SELECT FOR UPDATE` leases.
* **Identified Gap:** While `CandidateResumeServiceImpl` publishes `candidate.resume.uploaded`, **no consumer or listener in the system subscribes to this event**. Module 14 will implement `ResumeParsingEventListener`.

#### 2.6 Subscription Entitlements & Metering
* **Location:** `src/main/java/com/hyrrapp/modules/billing/service/EntitlementService.java`
* **Status:** `PARTIALLY_IMPLEMENTED` (Quota Metering Missing)
* **Capabilities Verified:** Plan checks for active job postings, total jobs, recruiter seats, and resume exports.
* **Identified Gap:** No `canParseResume()` method or parsing quota accounting exists in code. Plan tiers in `schema.sql` (`FREE`, `PREMIUM`, `PRO`) must be reconciled with advertised limits.

