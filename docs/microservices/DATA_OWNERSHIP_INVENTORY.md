# Data Ownership & Database Schema Inventory
## Single-Writer Database Domain Boundaries, Entity Relationships & Foreign Key Severance Strategy

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** MIGRATION-DELIVERABLE-04  
**Status:** Baseline Final  

---

## 1. Data Ownership North Star

In accordance with Tier-1 MNC microservices principles (Amazon, LinkedIn, Netflix):
1. **Single-Writer Invariant:** Every database table is exclusively owned by exactly one microservice.
2. **Zero Cross-Database Joins:** No direct SQL `JOIN` across service boundaries.
3. **Zero Physical Foreign Keys Across Domains:** No `CONSTRAINT fk_... REFERENCES other_service_table(...)`.
4. **Scalar Entity Identifiers:** Entity associations across service boundaries use scalar primitive types (`Long userId`, `Long companyId`, `Long jobId`).
5. **Isolated Host Database Port:** Local development protects host PostgreSQL on `5432`; services run on containerized port `5433` (`hyrrapp_services`).

---

## 2. Table-to-Service Authoritative Ownership Inventory

| Database Table(s) Discovered | Current Monolith Module | Authoritative Target Microservice Owner | Target Schema Name | Key Primary / Scalar Identifier Columns | Cross-Domain Foreign Keys to Sever |
|---|---|---|---|---|---|
| `users`, `roles`, `user_roles`, `refresh_tokens`, `two_factor_secrets` | `auth`, `identity` | `hyrrapp-identity-service` | `hyrrapp_iam_db` | `id` (BIGSERIAL), `email` (VARCHAR 255) | None (Foundational identity authority) |
| `user_profiles`, `user_experiences`, `user_educations`, `user_skills`, `user_documents`, `candidate_resumes`, `user_preferences` | `user`, `candidate`, `preference` | `hyrrapp-profile-service` | `hyrrapp_profile_db` | `id` (BIGSERIAL), `user_id` (BIGINT) | Sever `FOREIGN KEY (user_id) REFERENCES users(id)` -> Convert to scalar index |
| `companies`, `company_members`, `company_roles`, `company_verification_cases`, `company_branding`, `team_requisitions` | `company`, `hiringmanager` | `hyrrapp-company-service` | `hyrrapp_company_db` | `id` (BIGSERIAL), `tenant_id` (BIGINT) | Sever `FOREIGN KEY (user_id) REFERENCES users(id)` in `company_members` |
| `job_postings`, `job_categories`, `job_forms`, `job_form_versions` | `jobs` | `hyrrapp-job-service` | `hyrrapp_jobs_db` | `id` (BIGSERIAL), `company_id` (BIGINT) | Sever `FOREIGN KEY (company_id) REFERENCES companies(id)` and recruiter user FK |
| `job_applications`, `application_status_history`, `job_application_submission_ledger` | `application`, `recruiter` | `hyrrapp-application-service` | `hyrrapp_app_db` | `id` (BIGSERIAL), `job_id` (BIGINT), `candidate_id` (BIGINT) | Sever `FOREIGN KEY (job_id) REFERENCES job_postings(id)` and candidate FK |
| `interviews`, `interview_participants`, `interview_feedback`, `availability_slots`, `interviewer_scorecards` | `interview`, `calendar`, `interviewer` | `hyrrapp-interview-service` | `hyrrapp_interview_db` | `id` (BIGSERIAL), `application_id` (BIGINT) | Sever FKs to `job_applications` and `users` |
| `company_follows`, `member_connections`, `communication_messages`, `direct_chat_threads`, `member_feed_posts` | `follow`, `communications`, `websocket`, `dashboard` | `hyrrapp-social-service` | `hyrrapp_social_db` | `id` (BIGSERIAL), `follower_user_id` (BIGINT) | Sever physical FKs to `users` and `companies` |
| `candidate_job_matches`, `recommendation_activities`, `user_learning_objectives`, `user_saved_jobs` | `recommendation` | `hyrrapp-recommendation-service` | `hyrrapp_rec_db` | `id` (BIGSERIAL), `candidate_id` (BIGINT), `job_id` (BIGINT) | Sever cross-domain joins; maintained via Kafka event streams |
| `billing_plans`, `company_subscriptions`, `billing_invoices`, `payment_records` | `billing` | `hyrrapp-billing-service` (Already Extracted) | `hyrrapp_billing_db` | `id` (BIGSERIAL), `company_tenant_id` (BIGINT) | Already isolated with logical foreign keys |
| `notification_events`, `notification_preferences`, `webhook_deliveries`, `email_delivery_records` | `notification`, `email`, `webhook` | `hyrrapp-notification-service` (Already Extracted) | `hyrrapp_notif_db` | `id` (BIGSERIAL), `recipient_email` (VARCHAR 255) | Already isolated with logical foreign keys |
| `super_admin_audit_logs`, `moderation_reports`, `feature_flags`, `integration_instances` | `superadmin`, `automation`, `featureflag`, `integration` | `hyrrapp-governance-service` | `hyrrapp_gov_db` | `id` (BIGSERIAL), `event_ref` (VARCHAR 128) | Zero physical foreign keys (Append-only SHA-256 hash chain) |
| `user_search_history`, `saved_searches`, `feature_analytics_events` | `search`, `analytics` | `hyrrapp-search-service` | `hyrrapp_search_db` / Elasticsearch 8 | `id` (BIGSERIAL), `user_id` (BIGINT) | Pure projections from event stream |

---

## 3. Detailed Entity Decoupling Blueprint (Before vs After)

### Case Study: Job Application Entity
**Before (Coupled Monolith Entity):**
```java
// MONOLITH: High coupling, physical database FK constraint
@Entity
@Table(name = "job_applications")
public class JobApplication {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    private JobPosting job; // HARD DEPENDENCY on JobPosting entity

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false)
    private User candidate; // HARD DEPENDENCY on IAM User entity
}
```

**After (Microservices Decoupled Entity):**
```java
// MICROSERVICES: Completely autonomous, scalar identifiers
@Entity
@Table(name = "job_applications")
public class JobApplication {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId; // SCALAR IDENTIFIER: zero coupling to jobs database

    @Column(name = "candidate_id", nullable = false)
    private Long candidateId; // SCALAR IDENTIFIER: zero coupling to iam database
}
```

---

## 4. Database Migration Management

1. **Current State:** 
   - Monolith uses `schema.sql` (baseline schema executed on startup with `^^^` delimiter) plus 67 manual SQL scripts in `src/main/resources/db/manual/`.
   - Extracted billing and notification services define independent `schema.sql` files in their respective `src/main/resources/` directories.
2. **Target State (Flyway Versioned Migrations per Service):**
   - Each microservice repository owns its dedicated `src/main/resources/db/migration/` directory containing Flyway scripts (`V1_0__initial_schema.sql`, `V1_1__outbox_and_inbox.sql`).
   - No shared migration repository or shared SQL files.
