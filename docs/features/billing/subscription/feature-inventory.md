# MODULE 56: COMPREHENSIVE SUBSCRIPTION FEATURE INVENTORY & ENTITLEMENT REGISTRY

## 1. Executive Summary
This document establishes the canonical, authoritative inventory of platform features, capabilities, and distinct usage metrics across HirrApp Modules 01 through 55 under the Centralized Subscription Feature Catalog & Entitlement Registry (Module 56).

The registry acts as the centralized dictionary for what a capability is, its structural validation schema, default configuration, prerequisite dependencies, audience target, and associated quota metrics. It operates strictly without AI heuristics, ranking, or synthetic scorecards.

---

## 2. Distinct Application Usage Metrics Architecture

Section 8 of Module 56 mandates distinct metric accounting separating candidate-side application lifecycles from company-side management and active concurrent limits:

| Metric Key | Display Name | Unit | Type | Aggregation | Description |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `candidate.applications.total_submitted` | Total Submitted Applications | applications | `EVENT_COUNT` | `SUM` | Cumulative job applications submitted by candidate |
| `candidate.applications.active_concurrent` | Active Concurrent Applications | applications | `GAUGE` | `LAST` | Current non-terminal applications (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`) |
| `recruiter.applications.managed_total` | Total Managed Applications | applications | `EVENT_COUNT` | `SUM` | Total applications processed in company hiring pipeline |
| `company.jobs.posted_total` | Total Created Job Postings | postings | `EVENT_COUNT` | `SUM` | Cumulative job listings published by company |
| `company.jobs.active_concurrent` | Active Hosted Job Postings | postings | `GAUGE` | `LAST` | Currently open and published job listings |
| `candidate.resumes.saved_versions` | Saved Resume Variants | resumes | `GAUGE` | `LAST` | Number of tailored CV variants stored by candidate |
| `recruiter.talent_pools.saved_count` | Saved Recruiter Talent Pools | pools | `GAUGE` | `LAST` | Custom candidate talent pools created |
| `recruiter.talent_pools.members_count` | Total Talent Pool Members | candidates | `GAUGE` | `LAST` | Candidate profiles saved into talent pools |
| `recruiter.seats.active_count` | Active Recruiter Seats | seats | `GAUGE` | `LAST` | Provisioned recruiter and hiring manager seats |

---

## 3. Comprehensive Feature Inventory (Modules 01 to 55)

### Category: Core Platform & Authentication (Modules 01–12)
1. **`platform.auth.basic`**: Standard Authentication & User Profiles
   - *Classification*: `MANDATORY_PLATFORM` (Protected from disabling)
   - *Type*: `BOOLEAN`
   - *Audience*: `ALL`
   - *Dependencies*: None
   - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`, `ENTERPRISE`
2. **`platform.auth.mfa`**: Multi-Factor Authentication (MFA/2FA)
   - *Classification*: `SECURITY_CRITICAL` (Protected from disabling)
   - *Type*: `BOOLEAN`
   - *Audience*: `ALL`
   - *Dependencies*: `platform.auth.basic`
   - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`, `ENTERPRISE`
3. **`platform.company.profiles`**: Verified Employer Profile & Branding
   - *Classification*: `SUBSCRIPTION_CONTROLLED`
   - *Type*: `BOOLEAN`
   - *Audience*: `COMPANY`
   - *Dependencies*: `platform.auth.basic`
   - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`, `ENTERPRISE`
4. **`platform.audit.compliance_logs`**: Enterprise Audit Logging & Retention
   - *Classification*: `COMPLIANCE_CRITICAL`
   - *Type*: `STRUCTURED_CONFIG` (`retentionDays`, `exportFormat`)
   - *Audience*: `ALL`
   - *Dependencies*: None
   - *Supported Plans*: `PRO`, `PREMIUM`, `ENTERPRISE`
5. **`admin.superadmin.management`**: Super Admin Governance Workspace
   - *Classification*: `INTERNAL_ADMINISTRATIVE`
   - *Type*: `BOOLEAN`
   - *Audience*: `ALL`
   - *Dependencies*: `platform.auth.basic`
   - *Supported Plans*: `ENTERPRISE`

### Category: Candidate Services (Modules 13–18, 46–53)
6. **`candidate.applications.submission`**: Candidate Job Application Submissions
   - *Classification*: `SUBSCRIPTION_CONTROLLED`
   - *Type*: `NUMERIC_LIMIT` (Min: 1, Max: 10000, Allow Unlimited: true)
   - *Audience*: `INDIVIDUAL_USER`
   - *Dependencies*: `platform.auth.basic`
   - *Usage Metric*: `candidate.applications.total_submitted`
   - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`
7. **`candidate.applications.active_concurrency`**: Active Concurrent Applications Concurrency Limit
   - *Classification*: `SUBSCRIPTION_CONTROLLED`
   - *Type*: `NUMERIC_LIMIT` (Min: 1, Max: 500, Allow Unlimited: true)
   - *Audience*: `INDIVIDUAL_USER`
   - *Dependencies*: `candidate.applications.submission`
   - *Usage Metric*: `candidate.applications.active_concurrent`
   - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`
8. **`candidate.resume.variants`**: Custom Resume Variants Storage
   - *Classification*: `SUBSCRIPTION_CONTROLLED`
   - *Type*: `NUMERIC_LIMIT` (Min: 1, Max: 50, Allow Unlimited: true)
   - *Audience*: `INDIVIDUAL_USER`
   - *Dependencies*: `platform.auth.basic`
   - *Usage Metric*: `candidate.resumes.saved_versions`
   - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`
9. **`candidate.salary.transparency`**: Salary Transparency & Offer Comparison (Module 47)
   - *Classification*: `SUBSCRIPTION_CONTROLLED`
   - *Type*: `BOOLEAN`
   - *Audience*: `INDIVIDUAL_USER`
   - *Dependencies*: `platform.auth.basic`
   - *Supported Plans*: `PRO`, `PREMIUM`
10. **`candidate.response.commitments`**: Employer Response Commitments SLA Tracking (Module 48)
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `INDIVIDUAL_USER`
    - *Dependencies*: `candidate.applications.submission`
    - *Supported Plans*: `PRO`, `PREMIUM`
11. **`candidate.career.passport`**: Candidate Career Passport & Application Kit (Module 50)
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `INDIVIDUAL_USER`
    - *Dependencies*: `platform.auth.basic`
    - *Supported Plans*: `PRO`, `PREMIUM`
12. **`candidate.application.planner`**: Application Priority & Deadline Planner (Module 51)
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `INDIVIDUAL_USER`
    - *Dependencies*: `candidate.applications.submission`
    - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`
13. **`candidate.interview.practice`**: Interview Prep Library & Practice Tracker (Module 52)
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `INDIVIDUAL_USER`
    - *Dependencies*: `platform.auth.basic`
    - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`
14. **`candidate.career.analytics`**: Career Progress & Outcome Analytics (Module 53)
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `INDIVIDUAL_USER`
    - *Dependencies*: `candidate.applications.submission`
    - *Supported Plans*: `PRO`, `PREMIUM`

### Category: Recruiter Workspace & Job Management (Modules 13–25)
15. **`recruiter.jobs.active_concurrency`**: Active Hosted Job Postings Quota
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `NUMERIC_LIMIT` (Min: 1, Max: 1000, Allow Unlimited: true)
    - *Audience*: `COMPANY`
    - *Dependencies*: `platform.company.profiles`
    - *Usage Metric*: `company.jobs.active_concurrent`
    - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`, `ENTERPRISE`
16. **`recruiter.jobs.posting_total`**: Total Job Postings Created Per Cycle
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `NUMERIC_LIMIT` (Min: 1, Max: 5000, Allow Unlimited: true)
    - *Audience*: `COMPANY`
    - *Dependencies*: `recruiter.jobs.active_concurrency`
    - *Usage Metric*: `company.jobs.posted_total`
    - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`, `ENTERPRISE`
17. **`recruiter.seats.team_capacity`**: Recruiter & Hiring Team Seats Quota
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `NUMERIC_LIMIT` (Min: 1, Max: 500, Allow Unlimited: true)
    - *Audience*: `COMPANY`
    - *Dependencies*: `platform.company.profiles`
    - *Usage Metric*: `recruiter.seats.active_count`
    - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`, `ENTERPRISE`
18. **`recruiter.applications.pipeline_management`**: Candidate Pipeline & Applicant Management
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `COMPANY`
    - *Dependencies*: `recruiter.jobs.active_concurrency`
    - *Usage Metric*: `recruiter.applications.managed_total`
    - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`, `ENTERPRISE`
19. **`recruiter.fair_hiring.blind_screening`**: Fair Hiring Blind Screening & Bias Guardrails (Module 49)
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `COMPANY`
    - *Dependencies*: `recruiter.applications.pipeline_management`
    - *Supported Plans*: `PRO`, `PREMIUM`, `ENTERPRISE`

### Category: Talent Sourcing & Rediscovery (Module 54)
20. **`recruiter.talent_pools.basic`**: Recruiter Talent Pools & Cohort Management
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `NUMERIC_LIMIT` (Min: 1, Max: 200, Allow Unlimited: true)
    - *Audience*: `COMPANY`
    - *Dependencies*: `recruiter.applications.pipeline_management`
    - *Usage Metric*: `recruiter.talent_pools.saved_count`
    - *Supported Plans*: `PRO`, `PREMIUM`, `ENTERPRISE`
21. **`recruiter.talent_pools.rediscovery`**: Advanced Candidate Rediscovery Filters
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `COMPANY`
    - *Dependencies*: `recruiter.talent_pools.basic`
    - *Supported Plans*: `PREMIUM`, `ENTERPRISE`

### Category: Interview Calibration & Scoring (Modules 20–25, 55)
22. **`interview.evaluation.structured_scorecards`**: Structured Rubrics & Scorecard Evaluations
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `COMPANY`
    - *Dependencies*: `recruiter.applications.pipeline_management`
    - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`, `ENTERPRISE`
23. **`interview.evaluation.calibration_workspace`**: Collaborative Hiring Calibration & Consensus Workspace (Module 55)
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `COMPANY`
    - *Dependencies*: `interview.evaluation.structured_scorecards`
    - *Supported Plans*: `PRO`, `PREMIUM`, `ENTERPRISE`
24. **`interview.scheduling.automated_coordination`**: Calendar Synchronization & Multi-Interviewer Scheduling
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `COMPANY`
    - *Dependencies*: `recruiter.applications.pipeline_management`
    - *Supported Plans*: `PRO`, `PREMIUM`, `ENTERPRISE`

### Category: Analytics & Reporting (Modules 30–36)
25. **`analytics.reporting.standard`**: Standard Recruitment Pipeline Analytics
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `COMPANY`
    - *Dependencies*: `recruiter.applications.pipeline_management`
    - *Supported Plans*: `FREE`, `PRO`, `PREMIUM`, `ENTERPRISE`
26. **`analytics.reporting.advanced_cohort`**: Advanced Cohort Retention & SLA Analytics
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `BOOLEAN`
    - *Audience*: `COMPANY`
    - *Dependencies*: `analytics.reporting.standard`
    - *Supported Plans*: `PREMIUM`, `ENTERPRISE`

### Category: Integrations & API
27. **`integration.webhooks.realtime`**: Real-time Outbound Webhook Subscriptions
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `STRUCTURED_CONFIG` (`maxEndpoints`, `retryPolicy`)
    - *Audience*: `COMPANY`
    - *Dependencies*: `platform.company.profiles`
    - *Supported Plans*: `PREMIUM`, `ENTERPRISE`
28. **`integration.api.rest_access`**: Public REST API Keys & Integration Access
    - *Classification*: `SUBSCRIPTION_CONTROLLED`
    - *Type*: `NUMERIC_LIMIT` (Min: 100, Max: 1000000, Allow Unlimited: true)
    - *Audience*: `COMPANY`
    - *Dependencies*: `platform.company.profiles`
    - *Usage Metric*: `api_requests`
    - *Supported Plans*: `ENTERPRISE`

---

## 4. Architectural Separation & Next Modules
- **Module 56 (Current)**: Authoritative registry and dictionary (*What is a feature, its schema, defaults, dependencies, metrics*).
- **Module 57 (Next)**: Plan Builder (*What each plan grants based on Module 56 registry*).
- **Module 58**: Dynamic Entitlement Enforcement (*Runtime evaluation and gatekeeping*).
- **Module 59**: Audit & Propagation (*Distributed sync and revision history*).
- **Module 60**: Usage Diagnostics & End-to-End Certification (*Usage consumption tracking and platform-wide validation*).

