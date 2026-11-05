# Module 23: Interview Evaluation, Scorecards & Structured Feedback Engine

## 1. Executive Summary

In enterprise recruitment platforms, interview evaluation must transform subjective interviewer sentiment into consistent, evidence-based, job-related hiring assessments. Disorganized evaluation processes lead to biased hiring decisions, lack of auditability, candidate leakage, and compliance exposure.

Module 23 implements the **Interview Evaluation, Scorecards & Structured Feedback Engine** in HirrApp, delivering:
1. **Configurable Scorecards**: Tailored rubric templates per interview round type (e.g. Technical, System Design, Behavioral, Recruiter Screen) with competency categories, clear rating guidance, and mandatory criteria definitions.
2. **Immutable Scorecard Versioning**: Version-pinned scorecards ensuring changes to active templates never retroactively distort historical evaluations.
3. **Structured Competency Evaluation & Evidence**: Standardized rating scales with mandatory written evidence constraints (e.g., minimum character length for technical justifications).
4. **Finite-State Evaluation Lifecycle**: Explicit transitions across `NOT_STARTED` $\to$ `DRAFT` $\to$ `SUBMITTED` (locked and immutable as per `REC-006`) with audited `REOPENED` and `SUPERSEDED` revision flows.
5. **Blind Review Isolation (`REC-006`)**: Interviewers cannot view peer scorecards or committee summaries until their own evaluation is submitted, eliminating peer bias.
6. **Multi-Tenant Authorization & Privacy**: Candidates are strictly forbidden from viewing confidential interview scorecards, and cross-company evaluation access is blocked at the service boundary.
7. **Module 24 Integration Contract**: Structured completion metrics (`NOT_EVALUATED`, `PARTIALLY_EVALUATED`, `FULLY_EVALUATED`), consensus recommendations, and deterministic score aggregation for subsequent hiring decision workflows.

---

## 2. High-Level System Architecture

```
                       ┌──────────────────────────────┐
                       │      Scorecard Engine        │
                       │   (Draft/Publish/Archive)    │
                       └──────────────┬───────────────┘
                                      │ Version Pinning
                                      ▼
┌──────────────────────┐       ┌──────────────────────────────┐
│  Interview Planning  │──────>│      InterviewEvaluation     │
│   & Assignment       │       │    (Interviewer Attributed)   │
│  (Modules 20 & 21)   │       └──────────────┬───────────────┘
└──────────────────────┘                      │
                                              ▼
                               ┌──────────────────────────────┐
                               │  REC-006 Blind Review Guard  │
                               │  (Peer Isolation / Lockdown) │
                               └──────────────┬───────────────┘
                                              │
                                              ▼
                               ┌──────────────────────────────┐
                               │  Module 24 Hiring Contract   │
                               │ (Consensus & Completeness)   │
                               └──────────────────────────────┘
```

---

## 3. Technology Stack & Design Alignment
- **Runtime**: Java 21 LTS with Spring Boot 3.5.
- **Persistence**: PostgreSQL 16+ via Spring Data JPA with zero destructive DDL.
- **Security**: Spring Security & JWT with strict role-based access (`ROLE_RECRUITER`, `ROLE_INTERVIEWER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`). Candidates (`ROLE_USER`) are denied access to internal scorecards.
- **Frontend**: Vanilla JavaScript client adapter `interview-evaluation.api.js` (zero external frontend build dependencies).
- **Ethics & Fairness**: Pure deterministic calculations with explicit, job-related rubrics. **Strictly NO AI-generated candidate scoring or automated hiring decisions.**

