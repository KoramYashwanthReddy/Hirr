# MODULE 01 — HIRRAPP RECOMMENDATION ENGINE CODEBASE AUDIT

**Platform:** HirrApp Enterprise Recruitment & Career Management Platform  
**Module:** 01 — Recommendation Engine Architecture & Existing Codebase Audit  
**Status:** COMPLETE (Audited & Verified)  
**Author:** Principal Software Architecture & Engineering Review  
**Date:** October 2026  

---

## 1. Executive Summary & Audit Scope

This document establishes the verified codebase audit baseline for implementing HirrApp's complete, production-grade Recommendation Engine. The recommendation capabilities span **18 core functional domains** across **40 planned implementation modules**, drawing architectural inspiration from the discovery, matching, and personalization engines of LinkedIn, Instagram, Naukri, and YouTube, adapted specifically for enterprise recruitment, talent acquisition, and professional career growth.

Rather than assuming architecture from specifications or generic templates, this audit was conducted by inspecting the active HirrApp repository directly:
* Java source code (`src/main/java`)
* Frontend web applications (`src/main/resources/static`)
* Database persistence scripts and schemas (`src/main/resources/schema.sql`, `src/main/resources/db/manual`)
* Configuration definitions (`src/main/resources/application.yaml`)
* Test suites (`src/test/java`, `src/test/javascript`)
* Maven build metadata (`pom.xml`)

All findings below cite exact file paths, class names, schema constructs, API contracts, and verified system behaviors.

---

## 2. Application Architecture Audit

### 2.1 Architectural Paradigm & Entry Point
* **Paradigm:** Modular Monolith. The codebase is organized into domain-specific modules housed in a single high-performance Spring Boot application, preserving low latency, transactional consistency, and unified deployment while strictly maintaining bounded contexts.
* **Main Application Entry Point:** [HyrrappApplication.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/HyrrappApplication.java) located at package root `com.hyrrapp`.
* **Runtime Stack:** Java 21 LTS with Spring Boot 4.1.1 (`spring-boot-starter-parent`), Hibernate ORM, PostgreSQL driver, Lettuce Redis client, Spring Security 6 / 7 preview with OAuth2 JOSE, and Jakarta Persistence 3.1.
* **Build System:** Single-module Maven build ([pom.xml](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/pom.xml)) with Lombok 1.18.36 annotation processing, Surefire 3.5.6, and Spring Boot Maven Plugin.

### 2.2 Module Boundaries & Package Structure
The application cleanly segregates core infrastructure from domain modules:
* `com.hyrrapp.common`: Core cross-cutting models, generic pagination, and error responses:
  * [ApiResponse.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/api/ApiResponse.java) — Standard envelope: `ApiResponse<T>` (`success`, `message`, `data`, `timestamp`).
  * [PageResponse.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/api/PageResponse.java) — Standard paginated structure: `content`, `pageNumber`, `pageSize`, `totalElements`, `totalPages`, `last`.
  * [GlobalExceptionHandler.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/exception/GlobalExceptionHandler.java) — Centralized REST exception translator.
* `com.hyrrapp.config`: Infrastructure beans and filter chain setup:
  * [SecurityConfig.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/SecurityConfig.java) — Central Spring Security definition.
  * `com.hyrrapp.config.redis`: Redis cache, lock, invalidation, and fallback beans.
  * [CorrelationFilter.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/CorrelationFilter.java) — `X-Correlation-ID` tracing header propagation.
  * [RateLimitingFilter.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/RateLimitingFilter.java) — Rate limiting with Redis sliding-window/token bucket and in-memory fallback.
* `com.hyrrapp.modules`: Domain-driven feature packages:
  * `analytics`: Platform telemetry, job tracking metrics.
  * `application`: Job application pipeline, lifecycle transitions.
  * `auth`: User authentication, JWT issuance, OTP, 2FA, OAuth2 callbacks, Role definitions.
  * `automation`: Workflow automation engine, outbox event processors, scheduled rules.
  * `billing`: Subscription plans, invoices, quotas.
  * `calendar`: Enterprise interview scheduling, availability slots, working hours, multi-calendar synchronization.
  * `candidate`: Candidate-specific representations and DTO placeholders.
  * `company`: Company registration, verification workflows, membership management, multi-tenancy.
  * `dashboard`: Role-specific aggregate metrics.
  * `email`: Asynchronous templated notification delivery.
  * `eventbus`: Internal event catalog, transactional outbox inspection, webhook triggers.
  * `featureflag`: Dynamic feature flags, targeting rules, progressive percentage rollouts.
  * `follow`: Social graph, bi-directional follow relationships, user/company blocks, network discovery recommendations.
  * `hiringmanager`: Hiring manager requisition views, candidate pipeline evaluation.
  * `identity`: OIDC provider integrations, identity linking.
  * `interview`: Interview scheduling, rounds (TECHNICAL, HR, SYSTEM_DESIGN), feedback evaluations.
  * `notification`: In-app notification center, unread counters, preferences.
  * `preference`: Recommendation and notification preferences.
  * `recruiter`: Requisition management, candidate pipelines, interview scheduling.
  * `search`: Multi-entity criteria search (Jobs, Candidates, Companies).
  * `superadmin`: Platform governance, moderation, master system configurations.
  * `user`: Job seeker profiles, experience, education, skills, career breaks, job preferences, job alerts.
  * `webhook`: Outbound webhook delivery with retry and dead-letter queue.
  * `websocket`: Real-time STOMP messaging for presence and instant updates.

---

## 3. Authentication, Authorization & Identity Findings

### 3.1 Security Pipeline Execution Order
As verified in [SecurityConfig.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/SecurityConfig.java#L164-L167), HTTP requests pass through the following security filter chain:
1. `RateLimitingFilter`: Checks IP/user quota against configured rate limits (`hyrrapp.rate-limit.requests-per-minute: 100`).
2. `CorrelationFilter`: Ensures `X-Correlation-ID` and `X-Request-ID` are present on the MDC and response.
3. `ApiKeyAuthenticationFilter`: Handles platform integration API keys (`X-API-Key`).
4. `JwtAuthenticationFilter`: Parses Bearer JWT from `Authorization` header, validates signature and expiration, resolves user details, and sets `SecurityContextHolder`.
5. `UsernamePasswordAuthenticationFilter`: Standard Spring Security hook.

### 3.2 Identity Resolution & Principal Model
The authenticated user is represented by [UserPrincipal.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/security/UserPrincipal.java).
* Base identity is drawn from [User.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/entity/User.java) with `ROLE_` prefixed to `user.getRole().name()`.
* Multi-tenant membership is unified into authorities: [CompanyMember](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/CompanyMember.java) records with status `ACTIVE` contribute `ROLE_COMPANY_OWNER`, `ROLE_COMPANY_ADMIN`, `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, or `ROLE_INTERVIEWER`.
* Controllers inject the principal seamlessly using `@AuthenticationPrincipal UserPrincipal userPrincipal`.

### 3.3 Complete Role Set
Defined in [Role.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/entity/Role.java) and [CompanyRole.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/CompanyRole.java):
1. `USER`: Default role for job seekers and career professionals.
2. `COMPANY_OWNER`: Top-tier company executive authority.
3. `COMPANY_ADMIN`: Administrative manager of company postings and members.
4. `RECRUITER`: Talent acquisition specialist managing requisitions and candidate funnels.
5. `HIRING_MANAGER`: Departmental lead evaluating candidate pools and requisitions.
6. `INTERVIEWER`: Technical/behavioral evaluator conducting interviews and submitting feedback.
7. `ADMIN`: Platform staff administrator.
8. `SUPER_ADMIN`: Root platform administrator.
9. `MODERATOR`: Content and policy compliance officer.

### 3.4 Crucial Security Boundary: Administrative Exclusion
* **Architectural Mandate:** `SUPER_ADMIN` and `ADMIN` are platform governance and infrastructure monitoring roles. They **must not** possess personalized recommendation feeds, candidate discovery feeds, or job recommendation profiles.
* Recommendation controllers and service orchestrators must explicitly reject or bypass administrative requests with `403 Forbidden` if invoked on user-centric recommendation endpoints.
* Administrative visibility into the recommendation engine is restricted strictly to **Module 18 Analytics & Monitoring** (system throughput, cache hit ratios, recommendation CTR, and algorithmic latency).

### 3.5 Tenant Isolation & Ownership Enforcement
Company-scoped operations (e.g., recruiter candidate recommendations, talent pools) must enforce tenant isolation using the established pattern from [RecruiterController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java#L62-L98) and [CompanyAccessPolicyService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/CompanyAccessPolicyService.java):
* Never accept unverified `companyId` parameters from request headers or query parameters without validating active membership in [CompanyMemberRepository](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/repository/CompanyMemberRepository.java).
* Private profiles ([UserProfile.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserProfile.java) where `publicVisibility == false`) and mutual blocks in [BlockRepository](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/follow/repository/BlockRepository.java) must be filtered out at the SQL or eligibility level before recommendation scoring.

---

## 4. Existing Domain Modules & Component Reuse Matrix

| Domain Module | Key Existing Entities & Services | Reusable Assets for Recommendations | Gaps & Modifications Needed |
| :--- | :--- | :--- | :--- |
| **User & Profile** | `User`, `UserProfile`, `UserExperience`, `UserEducation`, `UserSkill`, `Skill` | Comprehensive skill repository, verified profile headlines, locations, industries, and experience levels. | Need recommendation profile snapshot caching; skills are currently string-matched in some services. |
| **Job Preferences** | `UserJobPreference`, `UserJobPreferenceRepository`, `JobPreferenceController` | Table `user_job_preferences` with `desiredJobTitles`, `workModes`, `preferredLocations`, `employmentTypes`, `salaryMin/Max`. | `notice_period`, `expected_salary`, `start_date`, and `visibility` exist on entity but need schema alignment. |
| **Job Postings** | `JobPosting`, `JobPostingRepository`, `UserJobController` | `JobPosting` entity with title, department, location, employmentType, experienceLevel, skills, status. | Table `job_postings` missing from baseline DDL `schema.sql`; currently no similarity vector or embedding index. |
| **Saved Jobs & Alerts**| `JobAlert`, `JobAlertRepository`, `JobAlertController` | Active search alerts with titles, locations, and frequencies. | No backend `UserSavedJob` entity exists; saved jobs currently handled in frontend localStorage. |
| **Social / Follow** | `Follow`, `Block`, `NetworkDiscoveryService`, `FollowController` | Existing `recommendPeople()` and `recommendCompanies()` with skill matching, reason tags, and block filtering. | Currently executes in-memory `findAll()` filtering; must migrate to paginated repository queries and Redis caching. |
| **Job Applications** | `JobApplication`, `JobApplicationRepository`, `ApplicationStatus` | Historical user applications by company and job title, current pipeline stage. | Can be used as negative signals (exclude already applied jobs) and affinity signals (companies of interest). |
| **Recruitment Funnel**| `CompanyMember`, `CompanyAccessPolicyService`, `RecruiterController` | Validated recruiter context, multi-tenant company isolation, pipeline stages. | Missing backend `/api/recruiter/candidates` (currently throws in frontend and falls back to mock data). |
| **Interviews & Calendar**| `Interview`, `InterviewEvaluation`, `Calendar`, `CalendarEvent` | Interview rounds (TECHNICAL, SYSTEM_DESIGN), interviewer assignments, evaluation scores. | Module 11 interview preparation recommendations can reuse interview round definitions and requirements. |
| **Events & Outbox** | `OutboxEvent`, `EventBusService`, `EventType` | Transactional outbox table, reliable event publishing on application events. | Can publish `RECOMMENDATION_FEEDBACK_RECEIVED`, `JOB_VIEWED`, `CANDIDATE_MATCHED` events. |

---

## 5. Redis Infrastructure & Caching Audit

### 5.1 Configuration & Topology
As configured in [application.yaml](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/application.yaml#L62-L100):
* Redis client: **Lettuce** with connection pooling (`max-active: 16`, `max-idle: 8`, `min-idle: 2`, `max-wait: 2000ms`).
* Cache key prefix: `hirr:cache:` with default TTL 300,000 ms (5 minutes).
* Graceful fallback: [RedisProperties.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/redis/RedisProperties.java) supports `fallback-to-memory: true`. When Redis is unavailable or disabled, [NoOpCacheService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/redis/NoOpCacheService.java) and [NoOpLockService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/redis/NoOpLockService.java) prevent application startup failures.

### 5.2 Existing Cache Services
* [CacheService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/redis/CacheService.java): Standard abstraction for `get`, `set`, `delete`, `deletePattern`, `increment`, and `hasKey`.
* [RedisKeyService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/redis/RedisKeyService.java): Canonical central registry of cache keys (e.g., `hirr:dashboard:user:{id}`).
* [CacheInvalidationService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/redis/CacheInvalidationService.java): Coordinates cache clearing across both Redis and Spring `CacheManager` for user dashboards, company jobs, candidates, and applications.

### 5.3 Recommendation Engine Cache Design
The Recommendation Engine can directly plug into `CacheService` and `RedisKeyService` without introducing new cache infrastructure:
* Namespace: `hirr:rec:{category}:{contextId}:{page}`
  * `hirr:rec:jobs:user:42:p0` (TTL: 10 minutes)
  * `hirr:rec:candidates:comp:10:job:5:p0` (TTL: 5 minutes)
  * `hirr:rec:similar-jobs:job:12:p0` (TTL: 1 hour)
* Invalidation: Extend `CacheInvalidationService` to evict user recommendation keys on `UserJobPreference` updates or new job postings.

---

## 6. Database & Persistence Audit

### 6.1 Database Engine & Initialization
* **Engine:** PostgreSQL 15+ (Production) / H2 in-memory mode (Test).
* **Migration Strategy:** The baseline schema is defined in [src/main/resources/schema.sql](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/schema.sql) with separator `^^^` (`spring.sql.init.separator: ^^^`).
* **Manual / Patch Migrations:** Located in `src/main/resources/db/manual/` (`V19_1__...` through `V44_1__...`).
* **Hibernate Setting:** `spring.jpa.hibernate.ddl-auto: validate`. The schema is the absolute source of truth; Hibernate does not mutate production tables at startup.

### 6.2 Verified Database Discrepancies & Gaps
1. **`job_postings` Table DDL:** The JPA entity [JobPosting.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java) is mapped to `@Table(name = "job_postings")`, but the DDL table creation is missing from `schema.sql`. In environments with strict schema validation against an empty database, this table must be formalized in DDL.
2. **`user_job_preferences` Column Alignment:** `schema.sql` (lines 644-656) defines `salary_min`, `salary_max`, `salary_currency`, `prefer_not_to_specify_salary`. The Java entity [UserJobPreference.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserJobPreference.java) adds `notice_period`, `expected_salary`, `start_date`, and `visibility`, which need a clean additive migration.
3. **Missing Recommendation-Specific Tables:**
   * `recommendation_feedback`: To record positive/negative dismissals and clicks.
   * `user_saved_jobs`: To record persistent saved jobs across sessions.
   * `recommendation_impressions`: For tracking CTR and ranking analytics (Phase 8).

---

## 7. Frontend Codebase Audit

### 7.1 Architecture & Serving
* **Technology:** Vanilla HTML5, modern CSS3 with custom variables, and ES6+ JavaScript modules. No external bloated JS frameworks (React, Angular, Vue) are used; the application relies on lightweight, fast native browser modules.
* **Serving:** Served directly as Spring Boot static resources from `src/main/resources/static`.
* **API Communication:** Managed centrally via [api-client.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/js/core/api-client.js) with automatic Bearer token injection, correlation headers, and 401 redirect handling.

### 7.2 Existing Discovery Implementations
1. **Network Discovery & Recommendations:**
   * Implemented in [network.api.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/network/network.api.js#L169-L224) via `getRecommendedPeople()` and `getRecommendedCompanies()`.
   * Connected to backend `/api/v1/network/recommendations/people` and `/api/v1/network/recommendations/companies`.
   * UI components in `src/main/resources/static/js/components/follow/profile-card.js` already support recommendation reason badges (`hirr-rec-reason`) and match highlight tags.
2. **Job Discovery:**
   * Implemented in [jobs.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/jobs/jobs.js) and [jobs.api.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/jobs/jobs.api.js).
   * Supports job search, preferences modals (`preferences-modal.js`), job alert configuration, and company spotlight.
   * "Top Companies" currently calculates pseudo-match percentages in `UserJobController.java` (`matchPercent + "% MATCH"`), which is ready to be replaced with real recommendation scoring.
3. **Recruiter Candidates Page:**
   * [candidates.api.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/recruiter/candidates/candidates.api.js) attempts to call `/api/recruiter/candidates`.
   * Because the backend endpoint is not yet implemented in `RecruiterController.java`, the frontend catches the error and displays hardcoded mock candidates (`Rahul Kumar`, `Priya Sharma`). Implementing the Candidate Discovery recommendation endpoint will directly activate this UI without redesign.

---

## 8. Summary of Reusable Assets vs. Gaps

| Capability | What Already Works | What Is Missing / Needs Work |
| :--- | :--- | :--- |
| **People Recommendations** | End-to-end working in `NetworkDiscoveryServiceImpl` and `network.api.js` | Uses in-memory filtering; needs Redis caching and ranking score expansion. |
| **Company Recommendations** | End-to-end working based on open role counts and industry | Needs personalization based on user target job title preferences. |
| **Job Recommendations** | Rich UI in `jobs.html` + `UserJobPreference` model | No dedicated recommendation endpoint; search API currently returns raw chronological postings. |
| **Candidate Discovery** | Full UI in `candidates.html` | Backend endpoint `/api/recruiter/candidates` missing; falls back to static array. |
| **Feedback & Dismissals** | User can dismiss cards in UI | No backend persistence for dismissals; dismissed items reappear on page reload. |
| **Redis Caching** | Infrastructure ready (`CacheService`, `CacheInvalidationService`) | Recommendation cache keys not yet defined in `RedisKeyService`. |

---

## 9. Conclusion & Audit Sign-Off
The HirrApp codebase possesses a robust, high-performance foundation with clear modular boundaries, mature security controls, and working frontends. The recommendation engine does not need external microservices or foreign dependencies; it can be built cleanly upon existing repositories, services, Redis caches, and outbox event streams.
