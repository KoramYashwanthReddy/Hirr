# Module 53 — Candidate Application Outcome & Career Progress Analytics

## Executive Overview
**Module 53: Candidate Application Outcome & Career Progress Analytics** delivers a dedicated, secure, and responsive candidate-facing analytics workspace within HirrApp. Candidates gain actionable, empirical transparency into their application lifecycles, milestone progression, interview outcomes, response-time metrics, and period comparisons without reliance on black-box AI estimations or opaque scores.

### Key Capabilities
1. **Canonical Progression Metrics**: Overview cards reporting Total Applications, Pipeline Active Count, Response Rate, Interview Conversion Rate, Offer Rate, and Offer Acceptance Rate.
2. **5-Stage Funnel Visualization**: Monotonically constrained pipeline tracking progression across Applied -> Screening -> Interview -> Offer -> Hired, including stage drop-off and conversion rates from previous milestones.
3. **Response-Time & Velocity Analytics**: Empirical calculation of days from application creation to first employer milestone, median and average days, and distribution across 5 buckets (<3d, 3-7d, 8-14d, 15-30d, >30d).
4. **Interview Breakdown & Practice Integration**: Aggregated round types (Technical, Video, System Design, HR), completion percentages, average interview duration, and integrated practice hours from Module 52.
5. **Period-over-Period Velocity Comparison**: Directional comparison between current and prior periods with safe zero-denominator protections.
6. **Application Drill-Down**: Interactive modal allowing candidates to view their own filtered applications behind any funnel stage or metric.
7. **RFC 4180 CSV Export with Formula Injection Guardrails**: Sanitized spreadsheet download protecting against formula execution attacks (`=`, `+`, `-`, `@`, `\t`, `\r`).
8. **Subscription Entitlements Integration**: Free tier access to 90-day lookbacks; Pro/Premium unlocking custom date ranges, deep historical comparison, and raw CSV exports via `CANDIDATE_CAREER_ANALYTICS` and `CANDIDATE_CAREER_ANALYTICS_ADVANCED`.
9. **Zero-AI Compliance**: Strictly rule-based, deterministic arithmetic. No synthetic hiring predictions, AI candidate scoring, or black-box rating algorithms.
10. **Recruiter Privacy Preservation**: Confidential recruiter scorecards, private ratings, and deliberative interviewer feedback remain completely isolated and inaccessible.

---

## Architecture Diagram
```
                     +---------------------------------------------+
                     |        Candidate Browser / Workspace        |
                     |  /app/user/analytics/analytics.html         |
                     +----------------------+----------------------+
                                            |
                                            | REST API (JWT Authenticated)
                                            v
                     +---------------------------------------------+
                     |    CandidateCareerAnalyticsController       |
                     |       /api/v1/candidates/analytics/**       |
                     +----------------------+----------------------+
                                            |
                                            | Service Layer
                                            v
                     +---------------------------------------------+
                     |     CandidateCareerAnalyticsServiceImpl     |
                     +---+------------------+------------------+---+
                         |                  |                  |
           +-------------+      +-----------+-----------+      +------------+
           v                    v                       v                   v
+--------------------+ +--------------------+ +--------------------+ +--------------------+
|  JobApplication    | | ApplicationStatus  | |     Interview      | |      JobOffer      |
|     Repository     | |     History Repo   | |     Repository     | |     Repository     |
+--------------------+ +--------------------+ +--------------------+ +--------------------+
           \                    |                       |                   /
            \                   |                       |                  /
             v                  v                       v                 v
            +-------------------------------------------------------------+
            |              PostgreSQL 18 ("HyrrApp" Database)             |
            |   job_applications, application_status_history,             |
            |   interviews, job_offers, candidate_analytics_preferences   |
            +-------------------------------------------------------------+
```

