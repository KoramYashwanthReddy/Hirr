# HirrApp Module 48 — Candidate Application Transparency & Response Commitments

## 1. Executive Summary
Module 48 implements the **Candidate Application Transparency & Response Commitments** subsystem for HirrApp. Designed as a cornerstone trust and candidate-experience differentiator, this module delivers:
- **Canonical Status Human Explanations**: Mappings of internal application statuses (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`) into transparent, human-readable status explanations and expected next steps.
- **Structured Employer Response Commitments**: Commitments (`APPLICATION_SCREENING`, `INTERVIEW_FEEDBACK`, `FINAL_DECISION`, `OFFER_DELIVERY`, `GENERAL_UPDATE`) established by recruiters with expected response dates and candidate-visible rationales.
- **Decoupling Invariant**: Overdue commitments calculate `OVERDUE` status for candidate transparency and operational alerting without ever mutating or corrupting canonical `JobApplication.status`.
- **Chronological Candidate Timeline**: Public milestone events (submission, review start, scheduling, offers, commitments) presented without leaking confidential reviewer evaluations, private scores, or internal notes.
- **Full Slide-Over Drawer & Dedicated Detail Page**: In-place sliding panel on the applications dashboard and synchronized full page view matching HirrApp's design system.

## 2. Directory Structure
```
docs/recruitment/module-48/
├── README.md                                  # Subsystem overview & directory guide
├── existing-implementation-audit.md           # Baseline audit of existing application models & UI
├── application-transparency-model.md          # Domain model, status explanations & next steps
├── response-commitment-rules.md               # Commitment lifecycle, overdue rules & decoupling
├── api-contracts.md                           # Candidate & Recruiter REST API contracts
├── database-and-migrations.md                 # V112_1 DDL migration, indexes, integrity
├── security-and-privacy.md                    # Access control, candidate ownership & confidentiality
├── frontend-integration.md                    # In-place drawer & full-page candidate UI details
├── notification-and-operations.md             # SLA tracking, reminders & operational monitoring
├── test-results.md                            # JUnit automated verification test suite evidence
├── defect-and-risk-register.md                # Identified risks, mitigations, and resolution
└── completion-report.md                       # Module 48 delivery sign-off & readiness
```

