# Module 42: Recruitment Performance & Workload Inventory

## 1. Executive Summary
This document provides an end-to-end performance inventory of every critical recruitment operation in HirrApp, categorizing endpoints, typical payload sizes, underlying PostgreSQL tables, authorization requirements, tenant partitioning, and associated performance bottlenecks and risks.

---

## 2. Comprehensive Workflow Inventory

### 2.1 Candidate & Application Workflows
| Workflow / Operation | Endpoint / Component | Method | Tables Involved | Auth & Tenant Scope | Bottleneck / Contention Risk |
|---|---|---|---|---|---|
| **Candidate Application Submission** | `/api/v1/applications/jobs/{jobId}` | POST | `job_applications`, `job_postings`, `job_application_submission_ledger`, `application_status_history`, `outbox_events` | Candidate (`ROLE_USER`); scoped to candidate | Multi-entity transactional write; row lock on `JobPosting`; outbox event serialization |
| **Candidate Application Listing** | `/api/v1/applications/my-applications` | GET | `job_applications`, `job_postings` | Candidate (`ROLE_USER`); filtered by `user_id` | Unbounded list growth; missing composite `(user_id, created_at)` indexes; entity vs DTO over-fetching |
| **Application Detail View** | `/api/v1/applications/{id}` | GET | `job_applications`, `user_documents`, `job_form_versions` | Candidate or Recruiter; tenant verified | Lazy loading exceptions on detached user or company entities |
| **Recruitment Pipeline Board** | `/api/v1/recruiter/applications/pipeline` | GET | `job_applications`, `recruitment_stages`, `interviews`, `candidate_evaluations` | Recruiter (`ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`); scoped to `company_id` | **Historical N+1 bottleneck**: iterating applications to query interviews and evaluations (resolved via batching) |
| **Application Stage Transition** | `/api/v1/recruiter/applications/{id}/transition` | POST | `job_applications`, `application_status_history`, `outbox_events` | Recruiter; scoped to `company_id` | Optimistic lock failures (`@Version`); outbox delivery enqueuing latency |

---

### 2.2 Interviews & Evaluations
| Workflow / Operation | Endpoint / Component | Method | Tables Involved | Auth & Tenant Scope | Bottleneck / Contention Risk |
|---|---|---|---|---|---|
| **Company Interview Schedule** | `/api/v1/interviews` | GET | `interviews`, `job_applications`, `users` | Recruiter; scoped to `company_id` | Deep pagination latency; large result sets; join overhead on application and candidate |
| **Interviewer Slot Booking** | `/api/v1/interviews/schedule` | POST | `interviews`, `interview_assignments`, `outbox_events` | Recruiter; scoped to `company_id` | Date range overlap queries under concurrent booking contention |
| **Evaluation Scorecard Submission** | `/api/v1/interviews/{id}/evaluations` | POST | `candidate_evaluations`, `interview_evaluations`, `interview_eval_items` | Interviewer; scoped to `interview_id` | Form validation overhead; synchronous calculation of scorecard scores |

---

### 2.3 Job Offers & Final Hiring
| Workflow / Operation | Endpoint / Component | Method | Tables Involved | Auth & Tenant Scope | Bottleneck / Contention Risk |
|---|---|---|---|---|---|
| **Job Offer Creation & Delivery** | `/api/v1/recruitment/offers` | POST | `job_offers`, `job_applications`, `outbox_events` | Recruiter / Hiring Manager; scoped to `company_id` | Compensation boundary validation; PDF generation overhead |
| **Job Offer Querying** | `/api/v1/recruitment/offers` | GET | `job_offers`, `job_applications` | Recruiter / Hiring Manager; scoped to `company_id` | Filter by `OfferStatus` across large tenant datasets |
| **Candidate Offer Response** | `/api/v1/user/offers/{id}/respond` | POST | `job_offers`, `job_applications`, `outbox_events` | Candidate; scoped to candidate user | Race condition between expiry cron and acceptance (mitigated by `@Version`) |

---

### 2.4 Recruitment Analytics & Reporting
| Workflow / Operation | Endpoint / Component | Method | Tables Involved | Auth & Tenant Scope | Bottleneck / Contention Risk |
|---|---|---|---|---|---|
| **Recruitment Funnel Analytics** | `/api/recruiter/analytics/funnel` | GET | `job_applications`, `interviews`, `job_offers`, `recruitment_analytics_daily_metrics` | Recruiter / Admin; scoped to `company_id` | **Historical bottleneck**: in-memory streaming of unpaged company applications (resolved with targeted indexed queries) |
| **Daily Metric Rollup** | `RecruitmentAnalyticsBatchJob` | Batch Cron | `recruitment_analytics_daily_metrics` | System worker; tenant partitioned | Table scans over large historical date ranges |

---

### 2.5 Infrastructure & Asynchronous Operations
| Workflow / Operation | Component | Method | Tables Involved | Risk & Performance Characteristics |
|---|---|---|---|---|
| **Transactional Outbox Polling** | `ReliableOutboxEventPublisher` | Scheduled Worker | `outbox_events` | Row contention between polling workers (mitigated by `FOR UPDATE SKIP LOCKED`) |
| **Consumer Inbox Deduplication** | `RecruitmentConsumerCoordinator` | Event Listener | `consumer_inbox` | Unique constraint lease contention on high-throughput event spikes |
| **Redis Cache-Aside** | `RecruitmentCacheService` | Service Aspect | In-Memory / Redis standalone | Serialization latency; cache stampede on TTL expiration |
| **Database Connection Pool** | HikariCP (`HyrrApp`) | Connection Pool | PostgreSQL 16 on port 5432 | Connection starvation under sudden traffic bursts (> 20 concurrent threads) |

