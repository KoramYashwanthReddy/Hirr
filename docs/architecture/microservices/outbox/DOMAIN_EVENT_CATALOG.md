# HirrApp Canonical Domain Event Catalog
## Authoritative Production Event Inventory (Module 22)

### 1. Catalog Overview
This catalog serves as the single source of truth for all domain events across the HirrApp distributed architecture.
All events adhere to the canonical `EventEnvelope<T>` standard and are partitioned according to their aggregate keys.

| Event Code | Event Type | Schema Ver | Owning Producer | Subscribing Consumers | Kafka Topic | Message Key | Data Sensitivity | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **EVT-JOB-002** | `job.published` | 1.0.0 | `hyrrapp-job-service` | `application-service`, `notification-service`, `billing-service` | `hyrrapp.jobs.lifecycle.v1` | `jobId` | INTERNAL | IMPLEMENTED_PUBLISHED |
| **EVT-JOB-003** | `job.form.version.published` | 1.0.0 | `hyrrapp-job-service` | `application-service` | `hyrrapp.jobs.forms.v1` | `formId` | INTERNAL | IMPLEMENTED_PUBLISHED |
| **EVT-APP-001** | `application.submitted` | 1.0.0 | `hyrrapp-application-service` | `notification-service`, `interview-service` | `hyrrapp.application.pipeline.v1` | `applicationId` | CONFIDENTIAL_PII | IMPLEMENTED_PUBLISHED |
| **EVT-APP-002** | `application.stage.changed` | 1.0.0 | `hyrrapp-application-service` | `notification-service`, `interview-service` | `hyrrapp.application.pipeline.v1` | `applicationId` | INTERNAL | IMPLEMENTED_PUBLISHED |
| **EVT-INT-001** | `interview.scheduled` | 1.0.0 | `hyrrapp-interview-service` | `application-service`, `notification-service` | `hyrrapp.interview.lifecycle.v1` | `interviewId` | CONFIDENTIAL_PII | IMPLEMENTED_PUBLISHED |
| **EVT-CMP-002** | `company.verified` | 1.0.0 | `hyrrapp-company-service` | `billing-service`, `job-service` | `hyrrapp.company.lifecycle.v1` | `companyId` | INTERNAL | IMPLEMENTED_PUBLISHED |
| **EVT-SUB-001** | `subscription.activated` | 1.0.0 | `hyrrapp-billing-service` | `company-service`, `job-service` | `hyrrapp.billing.lifecycle.v1` | `subscriptionId` | INTERNAL | IMPLEMENTED_PUBLISHED |
| **EVT-USR-001** | `user.registered` | 1.0.0 | `hyrrapp-identity-service` | `notification-service`, `company-service` | `hyrrapp.identity.lifecycle.v1` | `userId` | CONFIDENTIAL_PII | IMPLEMENTED_PUBLISHED |
| **EVT-NOT-001** | `notification.dispatched` | 1.0.0 | `hyrrapp-notification-service` | `analytics-service` | `hyrrapp.notifications.events.v1` | `notificationId` | INTERNAL | IMPLEMENTED_PUBLISHED |
| **EVT-LEG-001** | `job_posting_published` | 0.9.0 | `hyrrapp-job-service` | `notification-service` | `hyrrapp.jobs.lifecycle.v1` | `jobId` | INTERNAL | DEPRECATED |
| **EVT-PLN-001** | `search.index.updated` | 0.1.0 | `hyrrapp-search-service` | `analytics-service` | `hyrrapp.search.indexing.v1` | `documentId` | PUBLIC | PLANNED |
| **EVT-PLN-002** | `analytics.metric.recorded` | 0.1.0 | `hyrrapp-analytics-service` | *(None)* | `hyrrapp.analytics.events.v1` | `metricKey` | ANONYMIZED | PLANNED |

### 2. Status Definitions
* **IMPLEMENTED_PUBLISHED:** Active in production or active services; contracts strictly tested.
* **DEPRECATED:** Legacy event type; routing maintained with migration policy.
* **PLANNED:** Reserved in architecture roadmap; zero code dependencies until implemented.\n