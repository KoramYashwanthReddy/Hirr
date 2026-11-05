# HirrApp — Module 03 Deliverable A: Repository & Build Pipeline Inventory

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 03 — Non-Destructive Repository, Database & Migration Audit
- **Deliverable:** Deliverable A — Repository Structure & Build Pipeline Inventory
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Audit Date:** October 2026
- **Auditor Role:** Principal Software Architect, Senior Java 21/Spring Boot Engineer, DevOps & QA Lead
- **Status:** APPROVED / CANONICAL AUDIT EVIDENCE

### Executive Overview
This document delivers a comprehensive, non-destructive inventory of the HirrApp codebase (`careertrack-backend`). The repository is structured as a Maven-managed modular monolith engineered with Java 21 and Spring Boot 3.3.3. The system houses 31 domain modules under `com.hyrrapp.modules`, with the recruitment lifecycle distributed across the `application`, `recruitment`, `interview`, `hiringmanager`, `interviewer`, `recruiter`, `company`, `candidate`, and `notification` packages.

---

## 2. Repository Metadata & Build Configuration

### 2.1 Repository Metadata
- **Repository Root:** `D:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
- **Active Git Branch:** `main`
- **Application Entry Point:** `com.hyrrapp.CareerTrackBackendApplication` (`src/main/java/com/hyrrapp/CareerTrackBackendApplication.java`)
- **Default Server Port:** `8080` (configured via `application.properties`)
- **Active Profiles:** `dev` (default), `test` (in-memory H2 PostgreSQL mode for safe validation), `prod` (containerized)

### 2.2 Maven Build Configuration (`pom.xml`)
- **Model Version:** 4.0.0
- **Parent Artifact:** `org.springframework.boot:spring-boot-starter-parent:3.3.3`
- **Project Coordinates:** `com.hyrrapp:hyrrapp:0.0.1-SNAPSHOT`
- **Packaging:** Executable JAR (`hyrrapp-0.0.1-SNAPSHOT.jar`)
- **Java Compiler Version:** `21` (`<java.version>21</java.version>`)

### 2.3 Key Dependencies Inventory
| Category | Dependency Coordinates | Scope | Audit Finding / Notes |
| :--- | :--- | :--- | :--- |
| **Framework Core** | `org.springframework.boot:spring-boot-starter-web` | Runtime | REST API and static file serving |
| **Security** | `org.springframework.boot:spring-boot-starter-security` | Runtime | Filter chain, role authorization |
| **Authentication** | `io.jsonwebtoken:jjwt-api`, `jjwt-impl`, `jjwt-jackson` (0.12.5) | Runtime | Stateless JWT token validation |
| **Persistence** | `org.springframework.boot:spring-boot-starter-data-jpa` | Runtime | Hibernate 6.x ORM, EntityManager |
| **Database Driver** | `org.postgresql:postgresql:42.7.3` | Runtime | PostgreSQL 16 connection pool (HikariCP) |
| **Caching / State** | `org.springframework.boot:spring-boot-starter-data-redis` | Runtime | Redis session, rate limit, cache |
| **Validation** | `org.springframework.boot:spring-boot-starter-validation` | Runtime | Hibernate Validator (`@NotNull`, `@Size`) |
| **Mail / Comms** | `org.springframework.boot:spring-boot-starter-mail` | Runtime | SMTP async dispatch for notifications |
| **Templating** | `org.springframework.boot:spring-boot-starter-thymeleaf` | Runtime | Server-rendered notification templates |
| **Testing Core** | `org.springframework.boot:spring-boot-starter-test` | Test | JUnit 5, Mockito, AssertJ, MockMvc |
| **In-Memory DB** | `com.h2database:h2:2.2.224` | Test | Isolated test execution (PG compatibility) |
| **Testcontainers** | `org.testcontainers:postgresql:1.19.8` | Test | Containerized integration verification |

---

## 3. Directory Layout & Architecture Taxonomy

### 3.1 Directory Tree Structure
```
careertrack-backend/
├── pom.xml                                      # Maven build descriptor
├── mvnw / mvnw.cmd                              # Maven Wrapper scripts
├── Dockerfile                                   # Multi-stage production container build
├── docker-compose.yml                           # Monolith services (Postgres 5432, Redis 6379)
├── docker-compose.microservices.yml             # Isolated microservice services (Postgres 5433, Redis 6380)
├── docs/                                        # Enterprise specifications & audits
│   ├── audits/jobs/                             # Jobs domain audits
│   └── recruitment/                             # Modules 01-50 Recruitment specifications & audits
├── src/
│   ├── main/
│   │   ├── java/com/hyrrapp/
│   │   │   ├── CareerTrackBackendApplication.java # Entry point
│   │   │   ├── common/                          # Shared cross-cutting domain utilities & DTOs
│   │   │   ├── config/                          # Security, Redis, Async, WebMvc configs
│   │   │   ├── gateway/                         # Gateway routing filters & reverse proxy
│   │   │   └── modules/                         # 31 domain business modules
│   │   └── resources/
│   │       ├── application.properties           # Base application properties
│   │       ├── application-dev.properties       # Development profile properties
│   │       ├── application-prod.properties      # Production profile properties
│   │       ├── db/manual/                       # Historical & progressive manual migrations (V19..V90)
│   │       ├── schema.sql                       # Master DDL schema definition
│   │       └── static/                          # Vanilla JS, CSS, and HTML web applications
│   │           └── app/                         # Role-scoped frontend applications
│   └── test/
│       ├── java/com/hyrrapp/                    # 627+ Java test sources (Unit & Integration)
│       ├── javascript/                          # Node.js ESM frontend integration tests (*.test.mjs)
│       └── resources/
│           ├── application.yaml                 # Safe in-memory H2 test configuration
│           └── schema-h2.sql                    # H2 dialect DDL script
```

### 3.2 Domain Module Inventory (`com.hyrrapp.modules`)
The repository organizes functionality into 31 modules:
1. `analytics` — System usage, recruitment analytics, funnel reporting
2. `application` — Core application submission, screening, evaluations, stages
3. `auth` — User registration, token issue, refresh, password reset
4. `automation` — Workflow rule triggers and automated status actions
5. `billing` — Stripe/payment webhooks and enterprise licensing
6. `calendar` — Calendar availability, iCal/Google calendar integration
7. `candidate` — Candidate profiles, resumes, portfolio assets
8. `communications` — Internal messaging, candidate inquiries
9. `company` — Company organization profile, tenant administration
10. `dashboard` — Role-based summary metrics and widgets
11. `email` — Email templating, queueing, outbound SMTP
12. `eventbus` — In-process application event publishing and listeners
13. `featureflag` — Dynamic feature gating and progressive rollout
14. `follow` — Talent community and company following
15. `hiringmanager` — Hiring manager workspace, decisions, team review
16. `identity` — Role mapping, user profiles, credential security
17. `integration` — Third-party ATS / HRIS webhooks and connectors
18. `interview` — Interview scheduling, rounds, interviewer assignment
19. `interviewer` — Interviewer feedback workspace, scorecards
20. `jobs` — Job posting, drafts, publication, indexing, starring
21. `notification` — Multi-channel in-app and email alert dispatch
22. `persistence` — JPA base entities, audit listeners, soft-delete
23. `preference` — User and candidate communication preferences
24. `recommendation` — Job recommendation and candidate matching algorithms
25. `recruiter` — Recruiter workspace, talent pool search, pipelines
26. `recruitment` — Collaborative hiring, candidate screening criteria, task assignments
27. `search` — Full-text search and filtering across jobs and candidates
28. `superadmin` — Platform-wide system governance, global job posting
29. `user` — User account settings, security keys, profile management
30. `webhook` — Inbound and outbound webhook delivery
31. `websocket` — Real-time live status push and notification socket

---

## 4. Recruitment Backend Artifacts Inventory

### 4.1 Persistence Entities (Recruitment Domain)
| Entity Class | File Path | Table Name | Key Associations |
| :--- | :--- | :--- | :--- |
| `JobApplication` | `com/hyrrapp/modules/application/entity/JobApplication.java` | `job_applications` | `JobPosting`, `User`, `CandidateProfile` |
| `RecruitmentStage` | `com/hyrrapp/modules/application/entity/RecruitmentStage.java` | `recruitment_stages` | `JobPosting`, Stage order, Stage type |
| `CandidateEvaluation` | `com/hyrrapp/modules/application/entity/CandidateEvaluation.java` | `candidate_evaluations` | `JobApplication`, Evaluator (`User`) |
| `JobApplicationSubmissionLedger` | `com/hyrrapp/modules/application/entity/JobApplicationSubmissionLedger.java` | `job_application_submission_ledger` | Idempotency key, User, Job, Hash |
| `Interview` | `com/hyrrapp/modules/interview/entity/Interview.java` | `interviews` | `JobApplication`, Candidate, Round |
| `InterviewEvaluation` | `com/hyrrapp/modules/interview/entity/InterviewEvaluation.java` | `interview_evaluations` | `Interview`, Interviewer (`User`) |
| `JobScreeningCriteria` | `com/hyrrapp/modules/recruitment/entity/JobScreeningCriteria.java` | `job_screening_criteria` | `JobPosting`, Criteria JSON / Rules |
| `HiringDecision` | `com/hyrrapp/modules/recruitment/entity/HiringDecision.java` | `hiring_decisions` | `JobApplication`, Decision maker (`User`) |
| `RecruitmentTaskAssignment`| `com/hyrrapp/modules/recruitment/entity/RecruitmentTaskAssignment.java` | `recruitment_task_assignments` | `JobApplication`, Assignee (`User`) |

### 4.2 Controllers & API Exposure (23 Key Recruitment Controllers)
1. `JobApplicationController` (`/api/applications`) — Application CRUD & submission
2. `ApplicationPipelineController` (`/api/applications/pipeline`) — Pipeline stage transitions
3. `RecruitmentWorkflowController` (`/api/recruitment/workflow`) — Candidate progression workflows
4. `HiringCollaborationController` (`/api/recruitment/collaboration`) — Collaborative scoring & reviews
5. `HiringDecisionController` (`/api/recruitment/decisions`) — Formal hiring approval records
6. `HiringManagerController` (`/api/hiring-manager`) — Hiring manager candidate review & quick decisions
7. `InterviewerController` (`/api/interviewer`) — Interviewer assigned schedule & scorecards
8. `InterviewController` (`/api/interviews`) — Interview scheduling, round management
9. `InterviewEvaluationController` (`/api/interview-evaluations`) — Round evaluations and scores
10. `RecruiterApplicantPipelineController` (`/api/recruiter/applications`) — Recruiter candidate pipeline
11. `RecruitmentTaskController` (`/api/recruitment/tasks`) — Task assignments across hiring team
12. `ScreeningCriteriaController` (`/api/recruitment/screening-criteria`) — Pre-screening question rules
13. `CandidateEvaluationController` (`/api/candidate-evaluations`) — Application-level candidate scoring
14. `CandidateRecruitmentController` (`/api/candidate/recruitment`) — Candidate application history & status
15. `CompanyRecruitmentController` (`/api/company/recruitment`) — Company-level recruitment configuration
16. `RecruitmentAnalyticsController` (`/api/recruitment/analytics`) — Pipeline funnel metrics & time-to-hire
17. `RecruitmentEmailController` (`/api/recruitment/email`) — Automated candidate notifications
18. `RecruitmentCalendarController` (`/api/recruitment/calendar`) — Synchronized interview scheduling
19. `InterviewFeedbackController` (`/api/interviews/{id}/feedback`) — Feedback submissions
20. `RecruitmentAuditController` (`/api/recruitment/audit`) — Application change audit trails
21. `RecruitmentExportController` (`/api/recruitment/export`) — Pipeline data CSV/PDF export
22. `JobOfferController` *(PLANNED/MISSING)* — Dedicated formal offer management API
23. `PreHireVerificationController` *(PLANNED/MISSING)* — Pre-hire verification & background check API

---

## 5. Frontend Asset Inventory

The frontend architecture consists of clean, vanilla ES6 JavaScript modules, standard CSS3 stylesheets, and semantic HTML5 views located in `src/main/resources/static/app/`.

### 5.1 Role-Based Frontend Workspaces
| Workspace Role | Directory Path | Core UI Assets | Primary Function |
| :--- | :--- | :--- | :--- |
| **Recruiter** | `static/app/recruiter/` | `recruiter-pipeline.html`, `recruiter.js`, `pipeline.css` | Pipeline kanban, candidate review, stage changes |
| **Interviewer** | `static/app/interviewer/` | `interviewer.html`, `interviewer.js`, `interviewer.css` | Upcoming interviews, rubric scoring, scorecard |
| **Hiring Manager** | `static/app/hiring-manager/` | `hiring-manager.html`, `hiring-manager.js` | Team reviews, hiring decision approvals, requisitions |
| **Company Owner** | `static/app/company-owner/` | `company-owner.html`, `recruitment-settings.js` | Company recruitment policy, pipeline templates |
| **Company Admin** | `static/app/company-admin/` | `admin-recruitment.html`, `admin-pipeline.js` | Team assignment, recruiter permissions |
| **Candidate / User** | `static/app/user/` | `my-applications.html`, `my-applications.js` | Application status tracking, interview RSVP |

---

## 6. Container, Process & Infrastructure Inventory

### 6.1 Docker Environment Configuration
1. **`Dockerfile`**: Multi-stage build leveraging Eclipse Temurin 21 JDK (`eclipse-temurin:21-jdk-alpine`) for compilation and JRE 21 (`eclipse-temurin:21-jre-alpine`) for runtime. Non-root user `spring` is configured for container security.
2. **`docker-compose.yml`**:
   - `postgres`: PostgreSQL 16 Alpine exposing `127.0.0.1:5432:5432` with volume `hyrrapp_postgres_data`.
   - `redis`: Redis 7 Alpine exposing `127.0.0.1:6379:6379`.
   - `app`: Spring Boot application container binding port 8080.
3. **`docker-compose.microservices.yml`**:
   - `postgres-services`: Exposes `127.0.0.1:5433:5432` specifically to protect developer port 5432.
   - `redis-services`: Exposes `127.0.0.1:6380:6379`.

---

## 7. Repository Hygiene & Integrity Summary
- **Compilation Status:** Verified compile clean with zero compiler errors across 627+ source files.
- **Git Branch State:** Clean working separation. Untracked documentation files isolated within `docs/recruitment/`.
- **Infrastructure Safety:** Port 5432 is strictly preserved. In-memory H2 database is configured for test executions.
- **Conclusion:** The repository structure is fully inventoried, stable, and ready for detailed database, backend, and security audits.
