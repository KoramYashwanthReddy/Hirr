# HirrApp Module 08 — Open Decisions & Risk Register

**Document Reference:** `docs/architecture/recruitment/module-08/module-08-open-decisions-and-risk-register.md`  
**Module ID:** Module 08  
**Module Name:** Recruitment API Contracts, Event Schemas & Frontend Integration Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal API Architect & Systems Integration Lead  

---

## 1. Upstream Decision Register Status & Final Confirmation

All eight foundational business decisions established in **Module 02** (`REC-001` through `REC-008`) have been reviewed, verified, and strictly incorporated into the Module 08 API and event contract architecture. 

**There are ZERO (0) unresolved product questions or unapproved business rules.**

| Decision ID | Decision Title & Scope | Architectural Implementation in Module 08 Contracts | Status |
| :--- | :--- | :--- | :---: |
| **REC-001** | 90-Day Reapplication Cooldown | Enforced in `OP-APP-01` (`POST /api/v1/applications/jobs/{id}/apply`). Returns `429 Too Many Requests` or `400 Bad Request` with `REC_ERR_COOLDOWN_ACTIVE` if candidate applied within 90 days. | **CONFIRMED & LOCKED** |
| **REC-002** | Candidate-Initiated Withdrawal | Enforced in `OP-APP-02` (`POST /api/v1/applications/{id}/withdraw`). Permits withdrawal from non-terminal states and fires `recruitment.application.withdrawn.v1` event to cancel scheduled interviews. | **CONFIRMED & LOCKED** |
| **REC-003** | Two-Person Hiring Decision Rule | Enforced across `OP-DEC-01` (Recording) and `OP-DEC-02` (Two-person approval by Company Admin/Owner). Disallows self-approval by hiring manager. | **CONFIRMED & LOCKED** |
| **REC-004** | Blind Screening & Candidate Masking | Enforced in Security Matrix Section 4. Jackson serializers mask candidate name, demographics, and photos from interviewers prior to scorecard submission. | **CONFIRMED & LOCKED** |
| **REC-005** | Immutable Scorecard Submission | Enforced in `OP-EVAL-02`. Scorecards transition to `SUBMITTED` and become strictly immutable; corrections require administrative review with audit notes. | **CONFIRMED & LOCKED** |
| **REC-006** | Formal Offer Expiration & Response | Enforced in `OP-OFF-01` through `OP-OFF-03`. Requires ISO-8601 start and expiry dates, digital signature on acceptance, and auto-expiration cron task. | **CONFIRMED & LOCKED** |
| **REC-007** | Pre-Hire Verification Gate | Enforced in `OP-PRE-01` & `OP-PRE-02`. Application cannot transition to `HIRED` until background and credential verification cases are marked `CLEARED`. | **CONFIRMED & LOCKED** |
| **REC-008** | Candidate Transparency vs Redaction | Enforced in `OP-CND-01` & `OP-CND-02`. Provides user-facing progress milestones while strictly redacting internal reviewer notes and scorecard scores. | **CONFIRMED & LOCKED** |

---

## 2. Technical Risk Register & Architectural Mitigations

| Risk ID | Risk Description | Severity | Probability | Impact Analysis | Mitigation Strategy |
| :--- | :--- | :---: | :---: | :--- | :--- |
| **RSK-08-01** | **Frontend Legacy URL Traffic During Cutover** | Medium | High | Lingering frontend JS calling `/api/applications` instead of `/api/v1/applications`. | Implement dual-routing `@RequestMapping` aliases in controllers; inject RFC 8594 `Deprecation` & `Sunset` headers; enforce 6-month deprecation window. |
| **RSK-08-02** | **Outbox Queue Saturation Under High Load** | High | Low | Bursts of application submissions filling `outbox_events` faster than poller can publish. | Partition `outbox_events` by month; use `SKIP LOCKED` batch queries; implement background purger for `PUBLISHED` events older than 7 days. |
| **RSK-08-03** | **Clock Skew in Distributed Microservices** | Medium | Medium | Inconsistent timestamps across nodes causing misleading event sequences. | Rely on monotonic `entityVersion` numbers as the primary state ordering gate rather than wall-clock timestamps; enforce NTP sync across clusters. |
| **RSK-08-04** | **Lost Updates on High-Volume Recruiter Kanban** | High | Medium | Multiple recruiters dragging candidate cards simultaneously, overwriting notes or status. | Enforce mandatory `expectedVersion` check on `POST /pipeline/move`. Return HTTP 409 Conflict with current server state on mismatch. |
| **RSK-08-05** | **Frontend Silent Failure Masking Defect** | High | High | Existing `screening.api.js` and `offers.api.js` catch blocks return hardcoded static data when backend fails. | Refactor frontend API clients in Modules 09 & 10 to eliminate static mock catches and propagate errors to UI toast notifications. |
| **RSK-08-06** | **Float/Double Rounding Drift in Offer Salaries** | High | Low | Using floating-point types for executive compensation causing penny rounding errors. | Enforce string `BigDecimal` representation and ISO-4217 currency codes across all offer request and response contracts. |
| **RSK-08-07** | **Inadvertent PII Leakage in Event Payloads** | High | Low | Publishing raw candidate contact info or salary numbers on shared Kafka/Redis topics. | Enforce strict CloudEvents payload schema rules; omit PII and compensation from broadcast events; retrieve sensitive data via authenticated REST. |

---

## 3. Downstream Readiness Assessment

Module 08 concludes Phase 1 (Foundational Architecture & Specification). With all API contracts, event schemas, error envelopes, and integration patterns canonicalized, the project has zero design blockers and is 100% prepared to begin **Phase 2 Implementation** starting with **Module 09 — Recruitment Database Schema, Tables & Constraints**.

---

**Next Artifact:** `module-08-completion-report.md`

