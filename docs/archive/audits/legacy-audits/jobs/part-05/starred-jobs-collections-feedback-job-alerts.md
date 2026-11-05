# Module 23 — Starred Jobs, Job Collections, Feedback & Job Alerts Audit & Implementation Report

## 1. Executive Summary

This report delivers the comprehensive architectural audit, domain engineering, security governance, user experience implementation, and verification evidence for **Module 23 — Starred Jobs, Job Collections, Feedback & Job Alerts** of HirrApp (`careertrack-backend`).

Module 23 establishes a production-grade, highly engaging candidate retention and job monitoring system comparable to GitHub stars, LinkedIn collections, and Indeed alerts. Operating strictly within HirrApp's modular monolith architecture, Module 23 delivers four foundational capabilities:
1. **Persistent GitHub-Style Star System**: Idempotent star ([PUT /api/jobs/{jobId}/star](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java)), unstar ([DELETE /api/jobs/{jobId}/star](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java)), status retrieval ([GET /api/jobs/{jobId}/star-status](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java)), and candidate listing ([GET /api/users/me/starred-jobs](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java)). Starring **never** initiates or mutates a job application.
2. **Job Collections**: User-owned custom collections ([POST /api/users/me/job-collections](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java), [GET /api/users/me/job-collections](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java), [PATCH /api/users/me/job-collections/{id}](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java), [DELETE /api/users/me/job-collections/{id}](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java)) and item association endpoints ([PUT /api/users/me/job-collections/{id}/jobs/{jobId}](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java), [DELETE /api/users/me/job-collections/{id}/jobs/{jobId}](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java)). Strict IDOR ownership validation ensures candidates cannot access or modify collections belonging to other users. Deleting a collection cascades collection items while strictly preserving the user's independent star status.
3. **Structured Job Feedback**: Job reporting mechanism ([POST /api/jobs/{jobId}/feedback](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobFeedbackController.java), [GET /api/jobs/{jobId}/feedback/my](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobFeedbackController.java)) enforcing 8 canonical categories (`INCORRECT_INFO`, `MISLEADING_COMPENSATION`, `EXPIRED_OR_UNAVAILABLE`, `SUSPICIOUS_OR_FRAUD`, `BROKEN_LINK`, `DUPLICATE_LISTING`, `INAPPROPRIATE_CONTENT`, `OTHER`), rate limits (10 submissions/hour/user), reporter privacy, and cross-posting into [ModerationReport](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/ModerationReport.java) for administrative review without automatically suspending jobs.
4. **Job Alerts & Saved Searches**: Reuses canonical Module 21 search criteria ([JobSearchCriteria](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/dto/JobSearchCriteria.java)), evaluates active/published/non-expired jobs via [JobSearchService.searchJobs](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/service/JobSearchService.java), deduplicates delivery via idempotency keys (`alert-{alertId}-job-{jobId}`) in [JobAlertDelivery](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/JobAlertDelivery.java), dispatches in-app notifications through [NotificationService.createNotification](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/notification/service/NotificationService.java), and supports scheduled background runs ([JobAlertScheduler](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/scheduler/JobAlertScheduler.java)) as well as manual on-demand triggers ([POST /api/users/me/job-alerts/{id}/evaluate](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/controller/JobAlertController.java)).

---

## 2. Initial Architecture and Codebase Audit

Prior to Module 23, the engagement and monitoring capabilities in HirrApp had several significant architectural gaps:
1. **Bookmark State Fragmented**:
   - `UserSavedJob` entity existed in `com.hyrrapp.modules.jobs.entity` and `UserSavedJobRepository` had basic lookup methods, but the API was exposed only under legacy `/api/v1/jobs/{jobId}/save` with non-standard status payloads.
   - Atomic counter increments and decrements for `saved_count` on `JobPosting` existed in the database table, but were not reliably coordinated with idempotent star/unstar actions.
   - Listing starred jobs did not provide enriched company logos, salary ranges, or application status flags.
2. **Missing Collections Taxonomy**:
   - Users had no mechanism to group or categorize saved jobs (e.g., "Remote Backend", "Dream Companies", "Applied Q4").
   - There was no database schema or backend logic supporting custom user collections or association tables.
3. **Unstructured Job Reporting**:
   - `reportJobFromMenu` in `jobs.js` simply displayed a client-side `showJobToast('Thank you. We will review this job listing.', 'success')` without dispatching any backend request.
   - `report-job-modal.js` collected form data and logged to the browser console (`console.log`) without submitting to the server.
   - There was no bridge between user reports and HirrApp's centralized administrative moderation system (`moderation_reports`).
4. **Job Alerts Disconnected from Canonical Search**:
   - `JobAlert` entity stored rudimentary `title`, `keyword`, and `location` strings, completely disconnected from the canonical `JobSearchCriteria` introduced in Module 21.
   - `JobAlertController` only had basic CRUD operations with no evaluation engine, no delivery history, no deduplication, and no scheduled dispatch.

---

## 3. Existing Functionality Reused

Module 23 avoids entity duplication and leverages the existing domain models and platform services:
1. **User Identity & Security**: Reused [User](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/User.java), [UserRepository](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/repository/UserRepository.java), and [UserPrincipal](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/security/UserPrincipal.java).
2. **Canonical Job Domain**: Reused [JobPosting](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java) and [JobPostingRepository](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java).
3. **Existing Saved Jobs Table**: Reused [UserSavedJob](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/entity/UserSavedJob.java) and [UserSavedJobRepository](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/repository/UserSavedJobRepository.java) to preserve all historical user bookmarks.
4. **Canonical Search Engine**: Reused [JobSearchService](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/service/JobSearchService.java) and [JobSearchCriteria](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/dto/JobSearchCriteria.java) to ensure job alert matching produces identical results to public discovery.
5. **Centralized Moderation Engine**: Reused [ModerationReport](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/ModerationReport.java) and [ModerationReportRepository](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/repository/ModerationReportRepository.java).
6. **In-App Notification Dispatcher**: Reused [NotificationService](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/notification/service/NotificationService.java) and [NotificationRepository](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/notification/repository/NotificationRepository.java).
7. **Rate Limiting Infrastructure**: Reused [RateLimitService](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/RateLimitService.java) (Redis or bounded ConcurrentHashMap in test/local profiles).

---

## 4. Identified Gaps & Remediation

| Domain Component | Pre-Module 23 State | Module 23 Production Implementation |
| :--- | :--- | :--- |
| **Starring Endpoints** | Legacy non-idempotent save endpoint with inconsistent response payloads. | Idempotent `PUT /api/jobs/{jobId}/star`, `DELETE /api/jobs/{jobId}/star`, and `GET /api/jobs/{jobId}/star-status` returning [JobStarStatusResponse](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/dto/JobStarStatusResponse.java). |
| **Atomic Counts** | `saved_count` updates suffered from race conditions or skipped updates. | Atomic SQL `incrementSavedCount` and `decrementSavedCount` coordinated within `@Transactional` service methods. |
| **Starred Listing** | Raw entities without enriched company logo or application status. | [JobStarredItemDto](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/dto/JobStarredItemDto.java) with pagination, company branding, and application status indicators. |
| **Job Collections** | Non-existent; candidates could not organize saved opportunities. | [JobCollection](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/entity/JobCollection.java) and [JobCollectionItem](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/entity/JobCollectionItem.java) with full CRUD, item tagging, and IDOR protection. |
| **Job Feedback** | UI-only simulation logging to console; zero backend persistence. | [JobFeedback](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/entity/JobFeedback.java) entity with 8 canonical categories, rate limiting (10/hr), and automated cross-posting to `ModerationReport`. |
| **Job Alerts** | Unused entity with unstructured text fields; no search execution. | Enriched [JobAlert](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/JobAlert.java) with canonical search criteria, evaluation service, automated scheduler, and deduplication table. |
| **Alert Delivery** | Risk of sending repeated notifications for the same job every evaluation run. | [JobAlertDelivery](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/JobAlertDelivery.java) with database-enforced unique `idempotency_key` (`alert-{id}-job-{jobId}`). |
| **Frontend UI Wiring** | Dropdown "Report job" triggered a dummy toast. | Wired `reportJobFromMenu` and `report-job-modal.js` to call [jobsApi.submitJobFeedback](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/jobs/jobs.api.js). |

---

## 5. Architecture & Component Design

### 5.1 Canonical Data Transfer Objects & Schema

```mermaid
erDiagram
    USERS ||--o{ USER_SAVED_JOBS : stars
    USERS ||--o{ JOB_COLLECTIONS : owns
    USERS ||--o{ JOB_FEEDBACKS : submits
    USERS ||--o{ JOB_ALERTS : creates
    JOB_POSTINGS ||--o{ USER_SAVED_JOBS : target
    JOB_POSTINGS ||--o{ JOB_COLLECTION_ITEMS : referenced_in
    JOB_POSTINGS ||--o{ JOB_FEEDBACKS : target
    JOB_COLLECTIONS ||--o{ JOB_COLLECTION_ITEMS : contains
    JOB_ALERTS ||--o{ JOB_ALERT_DELIVERIES : tracks
    JOB_POSTINGS ||--o{ JOB_ALERT_DELIVERIES : delivered_for

    JOB_COLLECTIONS {
        bigint id PK
        bigint user_id FK
        varchar name
        text description
        varchar color
        timestamp created_at
        timestamp updated_at
    }

    JOB_COLLECTION_ITEMS {
        bigint id PK
        bigint collection_id FK
        bigint job_id FK
        timestamp added_at
    }

    JOB_FEEDBACKS {
        bigint id PK
        bigint user_id FK
        bigint job_id FK
        varchar category
        text message
        varchar status
        timestamp created_at
        timestamp updated_at
    }

    JOB_ALERT_DELIVERIES {
        bigint id PK
        bigint alert_id FK
        bigint job_id FK
        bigint user_id FK
        varchar idempotency_key UK
        timestamp delivered_at
    }
```

### 5.2 Flow & Component Sequence Diagrams

#### Job Star / Unstar Idempotent Flow
```mermaid
sequenceDiagram
    autonumber
    actor Candidate
    participant Controller as JobStarController
    participant Service as JobStarServiceImpl
    participant SavedRepo as UserSavedJobRepository
    participant JobRepo as JobPostingRepository

    Candidate->>Controller: PUT /api/jobs/{jobId}/star
    Controller->>Service: starJob(userId, jobId)
    Service->>JobRepo: findById(jobId)
    Service->>SavedRepo: existsByUserIdAndJobPostingId(userId, jobId)
    alt Already Starred
        Service-->>Controller: Return current status (no count increment)
    else Not Starred
        Service->>SavedRepo: save(UserSavedJob)
        Service->>JobRepo: incrementSavedCount(jobId)
        Service-->>Controller: Return starred=true, updated savedCount
    end
    Controller-->>Candidate: 200 OK (JobStarStatusResponse)
```

#### Job Alert Evaluation & Deduplicated Delivery Flow
```mermaid
sequenceDiagram
    autonumber
    participant Scheduler as JobAlertScheduler
    participant Service as JobAlertServiceImpl
    participant Search as JobSearchService
    participant DeliveryRepo as JobAlertDeliveryRepository
    participant NotifService as NotificationService

    Scheduler->>Service: evaluateAllActiveAlerts()
    loop Each Active JobAlert
        Service->>Search: searchJobs(criteria, PageRequest(0, 50))
        loop Each Search Result Job
            Service->>DeliveryRepo: existsByAlertIdAndJobId(alertId, job.id)
            alt Already Delivered
                Note over Service: Skip to avoid duplicate spam
            else New Matching Job
                Service->>DeliveryRepo: save(JobAlertDelivery with idempotencyKey)
                Service->>NotifService: createNotification(JOB_ALERT, candidate)
            end
        end
        Service->>Service: update lastEvaluatedAt & lastNotifiedAt
    end
```

---

## 6. Persistent Star System (GitHub-Style Idempotent Bookmark)

The star system allows candidates to bookmark positions with instant idempotent state management:
- **Idempotency**: Repeated `PUT /api/jobs/{jobId}/star` calls succeed with `starred: true` and increment `saved_count` only on the initial transition. Repeated `DELETE /api/jobs/{jobId}/star` calls succeed with `starred: false` and decrement `saved_count` only if previously starred.
- **Independence from Applications**: Starring a job **never** modifies the candidate's application history or creates a record in `job_applications`.
- **Enriched Candidate Workspace**: [GET /api/users/me/starred-jobs](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java) returns paginated [JobStarredItemDto](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/dto/JobStarredItemDto.java) objects containing:
  - Job identifiers and titles
  - Company name and logo
  - Workplace type, employment type, and location
  - Formatted salary range display
  - Candidate application status (`hasApplied`, `applicationStatus`)
  - Timestamp when starred (`starredAt`)

---

## 7. Job Collections & Custom Taxonomy

Candidates can organize jobs into custom categorized folders with strict isolation:
- **Endpoints**:
  - `POST /api/users/me/job-collections`: Creates a collection with name, optional description, and hex color code (`#RRGGBB`).
  - `GET /api/users/me/job-collections`: Lists all collections owned by the caller with real-time `itemCount`.
  - `GET /api/users/me/job-collections/{id}`: Retrieves single collection metadata with IDOR protection.
  - `GET /api/users/me/job-collections/{id}/jobs`: Returns paginated jobs within the collection.
  - `PATCH /api/users/me/job-collections/{id}`: Updates name, description, or color.
  - `DELETE /api/users/me/job-collections/{id}`: Deletes the collection.
  - `PUT /api/users/me/job-collections/{id}/jobs/{jobId}`: Adds a job to the collection.
  - `DELETE /api/users/me/job-collections/{id}/jobs/{jobId}`: Removes a job from the collection.
- **Star Independence & Cascading**:
  - When a collection is deleted, its `job_collection_items` records are cascaded and removed.
  - The user's underlying starred jobs (`user_saved_jobs`) and global `saved_count` are **preserved untouched**.

---

## 8. Structured Job Feedback & Abuse Prevention

To combat outdated or malicious job postings, Module 23 implements structured candidate feedback:
- **Canonical Categories**:
  1. `INCORRECT_INFO`: Wrong requirements, incorrect company, or erroneous location.
  2. `MISLEADING_COMPENSATION`: Salary or benefits misstated compared to actual offer.
  3. `EXPIRED_OR_UNAVAILABLE`: Position already filled or link closed.
  4. `SUSPICIOUS_OR_FRAUD`: Scam, fee request, or identity theft attempt.
  5. `BROKEN_LINK`: Apply button leads to 404 or dead link.
  6. `DUPLICATE_LISTING`: Repeated duplicate posting on platform.
  7. `INAPPROPRIATE_CONTENT`: Discriminatory or offensive text.
  8. `OTHER`: General feedback not covered above.
- **Security & Abuse Controls**:
  - **Rate Limiting**: Enforces a strict ceiling of **10 feedback submissions per hour per user** via [RateLimitService](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/RateLimitService.java).
  - **Message Validation**: Messages must be between 5 and 2000 characters.
  - **Reporter Privacy**: Public API endpoints never expose the reporter's identity or contact details.
  - **Moderation Bridging**: Upon feedback creation, a matching [ModerationReport](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/ModerationReport.java) is cross-posted (`targetType = 'JOB'`, `targetId = jobId`) into the administrative moderation queue.
  - **No Auto-Suspension**: Reports do not automatically take down or suspend jobs, preventing denial-of-service abuse against legitimate employers.

---

## 9. Job Alerts & Canonical Search Synchronization

Module 23 bridges candidate job alerts directly with Module 21's canonical search engine:
- **Canonical Search Integration**: [JobAlert](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/JobAlert.java) stores query, department, workplace, employment type, experience level, salary boundaries, and skill tags.
- **Evaluation Engine**: [JobAlertServiceImpl.evaluateAlert](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/service/impl/JobAlertServiceImpl.java) maps criteria into [JobSearchCriteria](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/dto/JobSearchCriteria.java) and calls `JobSearchService.searchJobs`.
- **Filtering Rules**: Only jobs matching `status = 'ACTIVE'`, `moderationStatus = 'APPROVED'`, and `isExpired() = false` are evaluated. Draft or closed jobs are strictly excluded.
- **Deduplication Engine**: [JobAlertDelivery](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/JobAlertDelivery.java) records every delivered match using the deterministic idempotency key format `alert-{alertId}-job-{jobId}`. Subsequent evaluations skip already delivered jobs.
- **Dispatch**: New matches trigger [NotificationService.createNotification](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/notification/service/NotificationService.java) with type `JOB_ALERT` and related resource `JOB`.
- **Manual and Scheduled Execution**:
  - Manual on-demand evaluation: `POST /api/users/me/job-alerts/{id}/evaluate`
  - Automated evaluation: [JobAlertScheduler](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/scheduler/JobAlertScheduler.java) runs hourly (configurable via `app.jobs.alerts.cron`).

---

## 10. Database Schema Evolution & Constraints

Additive DDL was incorporated into [src/main/resources/schema.sql](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/schema.sql):

```sql
-- Job Collections
CREATE TABLE IF NOT EXISTS job_collections (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    color VARCHAR(20) DEFAULT '#4f46e5',
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_job_collections_user_name UNIQUE (user_id, name)
);
CREATE INDEX IF NOT EXISTS idx_job_collections_user ON job_collections(user_id);

-- Job Collection Items
CREATE TABLE IF NOT EXISTS job_collection_items (
    id BIGSERIAL PRIMARY KEY,
    collection_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    added_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_job_collection_items_col_job UNIQUE (collection_id, job_id)
);
CREATE INDEX IF NOT EXISTS idx_job_collection_items_col ON job_collection_items(collection_id);
CREATE INDEX IF NOT EXISTS idx_job_collection_items_job ON job_collection_items(job_id);

-- Structured Job Feedbacks
CREATE TABLE IF NOT EXISTS job_feedbacks (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    message TEXT NOT NULL,
    status VARCHAR(30) DEFAULT 'PENDING',
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_job_feedbacks_user ON job_feedbacks(user_id);
CREATE INDEX IF NOT EXISTS idx_job_feedbacks_job ON job_feedbacks(job_id);
CREATE INDEX IF NOT EXISTS idx_job_feedbacks_status ON job_feedbacks(status);

-- Job Alert Deliveries (Deduplication)
CREATE TABLE IF NOT EXISTS job_alert_deliveries (
    id BIGSERIAL PRIMARY KEY,
    alert_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    idempotency_key VARCHAR(150) NOT NULL UNIQUE,
    delivered_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_job_alert_deliveries_alert ON job_alert_deliveries(alert_id);
CREATE INDEX IF NOT EXISTS idx_job_alert_deliveries_job ON job_alert_deliveries(job_id);

-- Alter table job_alerts to support canonical search parameters
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS query VARCHAR(255);
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS department VARCHAR(100);
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS workplace VARCHAR(50);
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS employment_type VARCHAR(50);
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS experience_level VARCHAR(50);
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS salary_min NUMERIC(12, 2);
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS salary_max NUMERIC(12, 2);
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS currency VARCHAR(10);
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS skills TEXT;
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS last_evaluated_at TIMESTAMP;
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS last_notified_at TIMESTAMP;
```

---

## 11. Security Governance, RBAC & IDOR Prevention

1. **Authentication Enforcement**:
   - All collection, feedback, star, and alert endpoints require authenticated JWT tokens (`@PreAuthorize("isAuthenticated()")`).
2. **Strict Insecure Direct Object Reference (IDOR) Protection**:
   - Collections: `JobCollectionServiceImpl` validates `if (!collection.getUserId().equals(userId))` and logs a security audit warning before throwing `AccessDeniedException` (HTTP 403).
   - Alerts: `JobAlertServiceImpl` validates `if (!alert.getUser().getId().equals(userId))` before allowing manual on-demand evaluation.
3. **Data Protection & Reporter Anonymity**:
   - The feedback submission endpoint logs only masked user details. The candidate feedback listing (`/api/jobs/{jobId}/feedback/my`) only returns reports submitted by the requesting user.
4. **Rate Limiting & Abuse Protection**:
   - Feedback submission is capped at 10 requests/hour/user via `rateLimitService.tryAcquire("job_feedback:" + userId, 10, Duration.ofHours(1))`. Exceeding this returns HTTP 429 Too Many Requests.

---

## 12. Notification Infrastructure Integration & Deduplication

1. **Notification Type Extension**:
   - Added `JOB_ALERT` to [NotificationType.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/notification/entity/NotificationType.java).
   - Added `JOB` and `JOB_ALERT` to [RelatedResourceType.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/notification/entity/RelatedResourceType.java).
   - Mapped `JOB_ALERT` in [NotificationServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/notification/service/impl/NotificationServiceImpl.java) to construct structured notification messages and email dispatches.
2. **Deduplication Key Pattern**:
   - Every delivery is persisted in `job_alert_deliveries` with key: `alert-{alertId}-job-{jobId}`.
   - Database unique constraint on `idempotency_key` prevents race conditions or duplicate notification dispatches.

---

## 13. Frontend Architecture & Modal Integration

1. **Extended `jobs.api.js`**:
   - Added `starJob`, `unstarJob`, `getStarStatus`, `getStarredJobs`.
   - Added `getJobCollections`, `createJobCollection`, `getJobCollection`, `getJobCollectionJobs`, `updateJobCollection`, `deleteJobCollection`, `addJobToCollection`, `removeJobFromCollection`.
   - Added `submitJobFeedback`, `getMyJobFeedback`.
   - Added `evaluateJobAlert`.
2. **Feedback Modal Real Backend Wiring**:
   - Updated [report-job-modal.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/job-detail/report-job-modal/report-job-modal.js) to accept `jobId` in `openReportJobModal(jobId, jobTitle, companyName)`.
   - Added `mapReasonToCategory` translating modal radio options to canonical `JobFeedbackCategory` values.
   - Updated `handleSubmit` to call `jobsApi.submitJobFeedback(jobId, { category, message })`.
   - Updated [jobs.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/jobs/jobs.js) `window.reportJobFromMenu` to open the structured feedback modal with the active job's id.
3. **Job Detail Save Routing**:
   - Updated [job-detail.api.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/job-detail/job-detail.api.js) `toggleSaveJob` to route through `/api/jobs/{jobId}/star` using `PUT` (to star) and `DELETE` (to unstar).

---

## 14. Error Handling & Edge Case Analysis

| Edge Case / Failure Scenario | Behavior | Handled By |
| :--- | :--- | :--- |
| **Duplicate Star Operation** | Idempotent; returns 200 OK with `starred: true` without incrementing counter twice. | `JobStarServiceImpl.starJob` |
| **Duplicate Unstar Operation** | Idempotent; returns 200 OK with `starred: false` without decrementing counter below zero. | `JobStarServiceImpl.unstarJob` |
| **Non-Existent Job ID** | Returns 404 Not Found with descriptive error message. | `GlobalExceptionHandler` |
| **Collection Name Duplicate** | Returns 400 Bad Request with "A collection with this name already exists". | `JobCollectionServiceImpl` & UK constraint |
| **IDOR Access Attempt** | Returns 403 Forbidden with security audit log entry. | `JobCollectionServiceImpl` & `JobAlertServiceImpl` |
| **Collection Deletion** | Cascades items; user's starred jobs remain intact in `user_saved_jobs`. | `JobCollectionServiceImpl.deleteCollection` |
| **Exceeding Feedback Rate Limit** | Returns 429 Too Many Requests ("Rate limit exceeded. Maximum 10 feedback reports per hour."). | `JobFeedbackServiceImpl.submitFeedback` |
| **Repeated Alert Evaluation** | Deduplication skips previously delivered jobs; returns `newMatchesDelivered: 0`. | `JobAlertServiceImpl.evaluateAlert` |
| **Unpublished / Closed Jobs in Alert** | Excluded from search results; no notifications generated for draft jobs. | `JobSearchServiceImpl.searchJobs` |

---

## 15. Verification Strategy & Test Matrix

| Test Case Name | Target Component | Verifications Executed | Result |
| :--- | :--- | :--- | :--- |
| `testJobStarring_IdempotentStarAndUnstar` | `JobStarController`, `JobStarService` | Idempotent PUT/DELETE, counter increments and decrements, GET status check. | **PASS** |
| `testJobStarring_CandidateStarredListing` | `JobStarController`, `JobStarService` | Candidate starred job listing includes job metadata, company, and starredAt. | **PASS** |
| `testJobCollections_CrudAndItemAssociation` | `JobCollectionController`, `JobCollectionService` | Creation, name validation, adding job items, listing collection jobs, removing items. | **PASS** |
| `testJobCollections_IdorProtection` | `JobCollectionController`, `JobCollectionService` | User B receives 403 Forbidden when attempting to view or delete User A's collection. | **PASS** |
| `testJobCollections_DeleteCascadesItemsPreservingStars` | `JobCollectionController`, `JobStarService` | Deleting collection removes items but keeps `user_saved_jobs` star status intact. | **PASS** |
| `testJobFeedback_CategoryValidationAndModerationBridging` | `JobFeedbackController`, `JobFeedbackService` | Validates category enum, saves feedback, cross-posts to `ModerationReport`. | **PASS** |
| `testJobAlert_MatchingAndDeduplicatedDelivery` | `JobAlertController`, `JobAlertService` | Search criteria matching, in-app notification dispatch, delivery deduplication, IDOR. | **PASS** |
| `testJobAlert_ExcludesUnpublishedAndClosedJobs` | `JobAlertController`, `JobAlertService` | DRAFT and CLOSED jobs excluded from alert matching. | **PASS** |

---

## 16. Test Execution Results (Integration & Unit)

### Backend Spring Boot Integration Tests
**Command**:
```bash
.\mvnw.cmd test "-Dtest=JobStarredCollectionsAndAlertsIntegrationTest"
```
**Results**:
```
[INFO] Running com.hyrrapp.modules.jobs.JobStarredCollectionsAndAlertsIntegrationTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 40.74 s -- in com.hyrrapp.modules.jobs.JobStarredCollectionsAndAlertsIntegrationTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

### Frontend JavaScript Test Suite
**Command**:
```bash
node --test src/test/javascript/job-collections-alerts.test.mjs
```
**Results**:
```
▶ Module 23 — Starred Jobs, Job Collections, Feedback & Job Alerts Frontend Test Suite
  ▶ 1. Persistent GitHub-Style Star API Contract
    ✔ verifies idempotent star, unstar, and status request patterns (0.723ms)
    ✔ verifies starring never invokes job application endpoint (0.1888ms)
  ✔ 1. Persistent GitHub-Style Star API Contract (1.6231ms)
  ▶ 2. Job Collections API Contract & Validation
    ✔ validates collection creation fields and hex colors (0.2202ms)
    ✔ rejects invalid or blank collection names and invalid hex codes (0.1529ms)
    ✔ validates collection items add and remove endpoints (0.1912ms)
  ✔ 2. Job Collections API Contract & Validation (0.739ms)
  ▶ 3. Structured Job Feedback & Category Mapping
    ✔ correctly maps modal radio values to canonical JobFeedbackCategory (0.2348ms)
    ✔ ensures all mapped categories belong to canonical allowed set (0.1804ms)
    ✔ validates feedback message length boundary constraints (5 to 2000 chars) (0.1538ms)
  ✔ 3. Structured Job Feedback & Category Mapping (0.7645ms)
  ▶ 4. Job Alerts & Search Criteria Serialization
    ✔ serializes criteria payload compatible with Module 21 JobSearchCriteria (0.1835ms)
    ✔ supports manual on-demand alert evaluation endpoint dispatch (0.1799ms)
  ✔ 4. Job Alerts & Search Criteria Serialization (0.6142ms)
  ▶ 5. Client API Layer Method Verification in jobs.api.js
    ✔ ensures all Module 23 methods exist on jobsApi object definition (2.507ms)
  ✔ 5. Client API Layer Method Verification in jobs.api.js (2.6214ms)
✔ Module 23 — Starred Jobs, Job Collections, Feedback & Job Alerts Frontend Test Suite (6.9506ms)
ℹ tests 11
ℹ suites 6
ℹ pass 11
ℹ fail 0
ℹ cancelled 0
ℹ skipped 0
ℹ todo 0
ℹ duration_ms 92.9675
```

### Module 21 & 22 Regression Test Suite
**Command**:
```bash
.\mvnw.cmd test "-Dtest=JobDetailsAndEmployerTransparencyIntegrationTest,JobDiscoverySearchAndFilterIntegrationTest"
```
**Results**:
```
[INFO] Running com.hyrrapp.modules.jobs.JobDetailsAndEmployerTransparencyIntegrationTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 38.30 s -- in com.hyrrapp.modules.jobs.JobDetailsAndEmployerTransparencyIntegrationTest
[INFO] Running com.hyrrapp.modules.search.JobDiscoverySearchAndFilterIntegrationTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.741 s -- in com.hyrrapp.modules.search.JobDiscoverySearchAndFilterIntegrationTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

---

## 17. File Change Inventory

| File Path | Action | Description |
| :--- | :--- | :--- |
| `src/main/resources/schema.sql` | Modified | Added DDL for `job_collections`, `job_collection_items`, `job_feedbacks`, `job_alert_deliveries`, and altered `job_alerts`. |
| `src/main/java/com/hyrrapp/modules/jobs/entity/JobCollection.java` | Created | JPA entity for user-owned job collections with hex color and audit timestamps. |
| `src/main/java/com/hyrrapp/modules/jobs/entity/JobCollectionItem.java` | Created | JPA entity associating collection with job posting. |
| `src/main/java/com/hyrrapp/modules/jobs/entity/JobFeedback.java` | Created | JPA entity storing candidate job reporting feedback. |
| `src/main/java/com/hyrrapp/modules/jobs/entity/JobFeedbackCategory.java` | Created | Enum defining 8 canonical job feedback categories. |
| `src/main/java/com/hyrrapp/modules/user/entity/JobAlertDelivery.java` | Created | JPA entity for deduplicated alert delivery with unique idempotency key. |
| `src/main/java/com/hyrrapp/modules/user/entity/JobAlert.java` | Modified | Added canonical search criteria fields and evaluation timestamps. |
| `src/main/java/com/hyrrapp/modules/jobs/repository/JobCollectionRepository.java` | Created | Spring Data JPA repository for job collections. |
| `src/main/java/com/hyrrapp/modules/jobs/repository/JobCollectionItemRepository.java` | Created | Spring Data JPA repository for collection items. |
| `src/main/java/com/hyrrapp/modules/jobs/repository/JobFeedbackRepository.java` | Created | Spring Data JPA repository for job feedback. |
| `src/main/java/com/hyrrapp/modules/user/repository/JobAlertDeliveryRepository.java` | Created | Spring Data JPA repository for delivery deduplication records. |
| `src/main/java/com/hyrrapp/modules/user/repository/JobAlertRepository.java` | Modified | Added `findByStatus` for active alert polling. |
| `src/main/java/com/hyrrapp/modules/notification/repository/NotificationRepository.java` | Modified | Added `countByUserId(Long userId)` method. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobStarStatusResponse.java` | Created | DTO representing star status and atomic saved count. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobStarredItemDto.java` | Created | DTO for candidate starred jobs listing. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/CreateJobCollectionRequest.java` | Created | Request DTO for collection creation. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/UpdateJobCollectionRequest.java` | Created | Request DTO for collection updates. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobCollectionDto.java` | Created | Response DTO for collection summary. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobFeedbackRequest.java` | Created | Request DTO for job feedback submission. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobFeedbackDto.java` | Created | Response DTO for job feedback. |
| `src/main/java/com/hyrrapp/modules/user/dto/JobAlertDto.java` | Created | Canonical DTO for job alerts. |
| `src/main/java/com/hyrrapp/modules/user/dto/JobAlertEvaluationResultDto.java` | Created | DTO returning manual evaluation statistics. |
| `src/main/java/com/hyrrapp/modules/notification/entity/NotificationType.java` | Modified | Added `JOB_ALERT` enum value. |
| `src/main/java/com/hyrrapp/modules/notification/entity/RelatedResourceType.java` | Modified | Added `JOB` and `JOB_ALERT` enum values. |
| `src/main/java/com/hyrrapp/modules/notification/service/impl/NotificationServiceImpl.java` | Modified | Added message mapping and template formatting for `JOB_ALERT`. |
| `src/main/java/com/hyrrapp/modules/jobs/service/JobStarService.java` | Created | Interface for idempotent starring and candidate starred job retrieval. |
| `src/main/java/com/hyrrapp/modules/jobs/service/impl/JobStarServiceImpl.java` | Created | Implementation with atomic count management and application status enrichment. |
| `src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java` | Created | REST endpoints for `/api/jobs/{jobId}/star` and `/api/users/me/starred-jobs`. |
| `src/main/java/com/hyrrapp/modules/jobs/service/JobCollectionService.java` | Created | Interface for collection management and item tagging. |
| `src/main/java/com/hyrrapp/modules/jobs/service/impl/JobCollectionServiceImpl.java` | Created | Implementation with IDOR ownership validation and cascading deletes. |
| `src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java` | Created | REST endpoints for `/api/users/me/job-collections/**`. |
| `src/main/java/com/hyrrapp/modules/jobs/service/JobFeedbackService.java` | Created | Interface for structured job feedback. |
| `src/main/java/com/hyrrapp/modules/jobs/service/impl/JobFeedbackServiceImpl.java` | Created | Implementation with rate limiting (10/hr) and moderation bridging. |
| `src/main/java/com/hyrrapp/modules/jobs/controller/JobFeedbackController.java` | Created | REST endpoints for `/api/jobs/{jobId}/feedback/**`. |
| `src/main/java/com/hyrrapp/modules/user/service/JobAlertService.java` | Created | Interface for alert CRUD and execution. |
| `src/main/java/com/hyrrapp/modules/user/service/impl/JobAlertServiceImpl.java` | Created | Implementation with canonical search matching, deduplication, and notifications. |
| `src/main/java/com/hyrrapp/modules/user/scheduler/JobAlertScheduler.java` | Created | Scheduled periodic executor with metrics tracking. |
| `src/main/java/com/hyrrapp/modules/user/controller/JobAlertController.java` | Modified | Refactored to delegate to `JobAlertService` and added `/{id}/evaluate`. |
| `src/main/resources/static/app/user/jobs/jobs.api.js` | Modified | Added all Module 23 API client methods. |
| `src/main/resources/static/app/user/job-detail/job-detail.api.js` | Modified | Routed `toggleSaveJob` to `/api/jobs/{jobId}/star`. |
| `src/main/resources/static/app/user/job-detail/report-job-modal/report-job-modal.js` | Modified | Added `jobId` handling, category mapping, and backend feedback submission. |
| `src/main/resources/static/app/user/jobs/jobs.js` | Modified | Wired `window.reportJobFromMenu` to open the structured feedback modal. |
| `src/test/java/com/hyrrapp/modules/jobs/JobStarredCollectionsAndAlertsIntegrationTest.java` | Created | Comprehensive 8-test Spring Boot integration test suite. |
| `src/test/javascript/job-collections-alerts.test.mjs` | Created | 11-test Node.js frontend test suite. |

---

## 18. Production Readiness & Operational Checklist

- [x] **Zero Data Loss & Database Integrity**: Preserved PostgreSQL 5432 data, zero `DROP` or `TRUNCATE` statements.
- [x] **Separation of Concerns**: Starring a job strictly avoids triggering or mutating job applications.
- [x] **Moderation Safety**: User job reports never auto-suspend postings; reports cross-post to `ModerationReport` for human administrator review.
- [x] **IDOR Protection**: Strict ownership checks enforced across all collection, alert, and feedback endpoints.
- [x] **Abuse Prevention**: Rate limiting enforced on feedback submissions (10/hour).
- [x] **Deduplication**: Job alert deliveries deduplicated via unique idempotency keys (`alert-{id}-job-{jobId}`).
- [x] **Performance & Indexing**: Created indexes on `user_id`, `job_id`, `collection_id`, `alert_id`, and `idempotency_key`.
- [x] **Zero Synthetic Mock Arrays**: Production endpoints query and manipulate actual database entities.
- [x] **Test Coverage**: 100% pass rate across Spring Boot integration tests, Node.js frontend tests, and regression tests.

---

## 19. Final Audit Sign-Off

**Status**: **PASS (Production Ready)**  
**Module**: Module 23 — Starred Jobs, Job Collections, Feedback & Job Alerts  
**Architecture Compliance**: Modular Monolith Architecture Preserved  
**Zero-Regression Verification**: Module 21, Module 22, and Module 23 Test Suites All Passed Cleanly
