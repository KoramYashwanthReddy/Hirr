# HirrApp Canonical Data Ownership Matrix

## 1. Architectural Invariants

1. **Single-Writer Principle:** Each business table in HirrApp is owned by exactly one authoritative domain and service. No other service or module may execute SQL `INSERT`, `UPDATE`, or `DELETE` statements against an entity owned outside its domain boundary.
2. **Soft Foreign-Key References:** Cross-domain relationships are stored as raw scalar identifiers (`userId`, `companyId`, `jobId`, `applicationId`) rather than JPA `@ManyToOne` entity references. This eliminates physical foreign-key coupling across target schema boundaries.
3. **Public Contract Encapsulation:** Public REST endpoints and event messages expose decoupled Data Transfer Objects (DTOs), never raw Hibernate entities.
4. **Zero Persistence in Common:** `hyrrapp-common` contains zero JPA entities or repository interfaces.

---

## 2. Canonical Ownership Matrix

| Domain Code | Canonical Domain Name | Target Schema | Authoritative Tables | Authoritative Write Service | Primary Read Interfaces | Migration Owner | Migration Risk | Status |
|---|---|---|---|---|---|---|---|---|
| **IAM** | Identity & Access Management | `iam` | `users`, `refresh_tokens`, `user_credentials` | `UserService`, `RefreshTokenService` | `UserQueryService`, Internal User REST API | Monolith (`V19_1`+) | CRITICAL | **ACTIVE** |
| **COMPANY_TENANT** | Company & Tenant Management | `company` | `companies`, `company_members`, `company_profile_...` | `CompanyManagementService`, `CompanyMemberService` | `CompanyQueryService`, Internal Company REST API | Monolith (`V62_1`+, `V65_1`) | CRITICAL | **ACTIVE** |
| **JOB_MANAGEMENT** | Job Postings & Categories | `jobs` | `job_postings`, `job_categories`, `job_templates` | `CompanyJobService` | `JobSearchService`, Public Job API | Monolith (`V66_1`) | HIGH | **ACTIVE** |
| **CANDIDATE_PROFILE** | Candidate Profiles & Resumes | `candidate` | `user_profiles`, `resumes`, `skills_catalogue` | `UserProfileService`, `ResumeService` | `ProfileQueryService`, Public Profile API | Monolith (`V62_1`+, `V67_1`) | MEDIUM | **ACTIVE** |
| **APPLICATION_PIPELINE** | Job Application Lifecycle | `application` | `job_applications`, `application_status_history`, `cumulative_application_ledger` | `JobApplicationService`, `ApplicationPipelineService` | `ApplicationQueryService`, Recruiter Workflow API | Monolith (`V68_1`+, `V74_1`) | HIGH | **ACTIVE** |
| **INTERVIEW_CALENDAR** | Interview & Scheduling | `interview` | `interviews`, `calendar_events`, `interview_feedback` | `InterviewService`, `CalendarService` | `InterviewQueryService`, Calendar Sync API | Monolith (`V29_1`+, `V55_1`) | MEDIUM | **ACTIVE** |
| **RECOMMENDATION** | Recommendation & Match Engine | `recommendation` | `candidate_job_matches`, `recommendation_activities`, `user_learning_objectives` | `RecommendationEngineService` | `RecommendationQueryService`, Feed API | Monolith (`V45_1`+) | LOW | **ACTIVE** |
| **BILLING_ENTITLEMENT (Core)** | Commercial Plans & Invoicing | `billing` | `billing_subscription_plans`, `billing_invoices`, `billing_payment_transactions` | `InvoiceService`, `SubscriptionPlanService` | `BillingQueryService`, Invoicing API | Monolith (`V61_1`+, `V70_1`) | HIGH | **ACTIVE** |
| **BILLING_SERVICE (Extracted)** | Isolated Microservice Billing | `billing` (Target isolated DB) | `billing_plans`, `company_subscriptions`, `billing_invoices`, `payment_records` | `BillingService` (`hyrrapp-billing-service`) | `/internal/billing/**`, `/api/v1/billing/**` | `hyrrapp-billing-service/schema.sql` | HIGH | **EXTRACTED** |
| **NOTIFICATION (Core)** | In-App Notifications & Preferences | `notification` | `notifications`, `notification_preferences` | `NotificationService` | `NotificationQueryService`, SSE/WebSocket API | Monolith (`V21_1`) | MEDIUM | **ACTIVE** |
| **NOTIFICATION_SERVICE (Extracted)** | Outbound Delivery & Webhooks | `notification` (Target isolated DB) | `notification_events`, `webhook_deliveries` | `NotificationDeliveryService` (`hyrrapp-notification-service`) | `/internal/notification/**`, `/api/v1/notifications/**` | `hyrrapp-notification-service/schema.sql` | MEDIUM | **EXTRACTED** |
| **GOVERNANCE_AUDIT** | Platform Audit & Security | `governance` | `super_admin_audit_logs`, `security_events` | `SuperAdminAuditLogService` | `AuditLogQueryService`, Admin API | Monolith (`V71_1`+, `V72_1`) | LOW | **ACTIVE** |
| **ANALYTICS_METERING** | Usage Analytics & Metrics | `analytics` | `feature_analytics_events`, `metric_snapshots` | `FeatureAnalyticsService` | `MetricsQueryService`, BI Reporting API | Monolith (`V72_3`) | LOW | **ACTIVE** |

---

## 3. Discovered Table Collision Analysis & Resolution

### The `billing_invoices` Collision Finding

During the Module 03 audit, ripgrep verification confirmed that both the core monolith and the extracted `hyrrapp-billing-service` declare an entity mapping to a table named `billing_invoices`:

1. **Monolith Definition (`src/main/resources/schema.sql` line 1645):**
   ```sql
   CREATE TABLE IF NOT EXISTS billing_invoices (
       id BIGSERIAL PRIMARY KEY,
       invoice_number VARCHAR(128) NOT NULL UNIQUE,
       billing_account_id BIGINT,
       billing_event_type VARCHAR(100),
       business_event_id VARCHAR(128),
       idempotency_key VARCHAR(128),
       total_amount NUMERIC(12, 2),
       taxable_subtotal NUMERIC(12, 2),
       credits_applied NUMERIC(12, 2),
       seller_legal_name VARCHAR(150),
       document_hash VARCHAR(64),
       status VARCHAR(50) NOT NULL
   );
   ```

2. **Extracted Service Definition (`services/hyrrapp-billing-service/src/main/resources/schema.sql` line 23):**
   ```sql
   CREATE TABLE IF NOT EXISTS billing_invoices (
       id BIGSERIAL PRIMARY KEY,
       invoice_number VARCHAR(128) NOT NULL UNIQUE,
       company_id BIGINT NOT NULL,
       amount_inr INT NOT NULL,
       status VARCHAR(50) NOT NULL,
       paid_at TIMESTAMP WITHOUT TIME ZONE,
       receipt_url VARCHAR(512)
   );
   ```

### Resolution Strategy

To prevent destructive schema overwriting or runtime SQL column errors:
1. **Isolated Database / Target Schema:** `hyrrapp-billing-service` must connect to its own dedicated database (`hyrrapp_billing`) or target PostgreSQL schema (`searchpath=billing`). It must never execute `schema.sql` against the monolith's `public` schema.
2. **Staged Transition:** During the migration period, the monolith communicates with the billing service via the internal HMAC-signed API (`/internal/billing/entitlements/{companyId}`) rather than querying the database directly.
3. **Eventual Deprecation:** Once full billing functionality is verified in the extracted microservice, the monolith's legacy `billing_invoices` table will be archived and migrated.

---

## 4. Cross-Domain Access Rules

```mermaid
graph TD
    subgraph IAM_Domain["IAM Domain (Schema: iam)"]
        UsersTable[(users)]
    end

    subgraph Company_Domain["Company Domain (Schema: company)"]
        CompaniesTable[(companies)]
    end

    subgraph Jobs_Domain["Jobs Domain (Schema: jobs)"]
        JobsTable[(job_postings)]
    end

    subgraph Application_Domain["Application Domain (Schema: application)"]
        ApplicationsTable[(job_applications)]
    end

    subgraph Billing_Domain["Billing Domain (Schema: billing)"]
        BillingTable[(billing_invoices)]
    end

    %% Access rules
    UsersTable -.->|Soft FK: user_id| ApplicationsTable
    CompaniesTable -.->|Soft FK: company_id| JobsTable
    JobsTable -.->|Soft FK: job_id| ApplicationsTable
    CompaniesTable -.->|Soft FK: company_id| BillingTable

    %% Prohibitions
    Jobs_Domain x-.-x|DIRECT SQL WRITE FORBIDDEN| UsersTable
    Application_Domain x-.-x|DIRECT SQL WRITE FORBIDDEN| CompaniesTable
    Billing_Domain x-.-x|DIRECT SQL WRITE FORBIDDEN| UsersTable
```
