# Recruitment Analytics Architecture

## 1. Architectural Overview

Module 35 establishes a high-performance, enterprise-grade analytics, reporting, and read-model subsystem for the HirrApp recruitment platform. The architecture separates operational transactional processing (OLTP) from high-throughput reporting queries using asynchronous event-driven projections and pre-aggregated read models.

```
                    Domain Lifecycle Events (Modules 24 - 34)
                                    │
                                    ▼
                     Transactional Outbox & Inbox
                                    │
                                    ▼
               RecruitmentAnalyticsProjectionConsumer
                                    │
                                    ▼
       ┌─────────────────────────────────────────────────────────┐
       │   recruitment_analytics_daily_metrics (Read Model)      │
       │   - Sub-millisecond daily rollups                       │
       │   - O(1) time-series aggregations                       │
       └─────────────────────────────────────────────────────────┘
                                    │
               ┌────────────────────┴────────────────────┐
               ▼                                         ▼
   Canonical Live Aggregation               Pre-Aggregated Trend Engine
   (JobApplication, JobOffer,               (Daily Metric Read Models)
    Interview, Evaluation)                               │
               │                                         │
               └────────────────────┬────────────────────┘
                                    ▼
                  RecruitmentAdvancedAnalyticsService
                                    │
           ┌────────────────────────┼────────────────────────┐
           ▼                        ▼                        ▼
   Recruitment Analytics     Recruiter Dashboard      Safe Report Exports
   REST APIs (/v1/...)       APIs (/api/recruiter)    (Audited via Mod 33)
```

## 2. Core Subsystems

1. **Transactional Event Consumers**: Ingest domain events (`APPLICATION_CREATED`, `STAGE_CHANGED`, `JOB_OFFER_ACCEPTED`, `FINAL_HIRING_CONFIRMED`) via the Consumer Inbox (`hyrrapp-recruitment.analytics-projection`).
2. **Pre-Aggregated Read Models**: The `recruitment_analytics_daily_metrics` table stores materialized daily metrics per company.
3. **Statistical Duration Calculator**: Computes arithmetic means alongside median and 75th/90th percentiles to avoid skewness from recruitment outliers.
4. **Data Governance & Masking**: Strictly masks sensitive compensation data based on caller role (`COMPANY_ADMIN`, `COMPANY_OWNER`, `SUPER_ADMIN`).
5. **Audited Export Pipeline**: Every report export is logged in the Module 33 immutable audit ledger.

