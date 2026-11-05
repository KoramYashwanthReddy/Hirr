# Lifecycle State Transition Matrix

## 1. Overview

This document defines the complete state transition graphs for all recruitment domain aggregates in HirrApp:
1. **Job Posting**
2. **Application**
3. **Interview**
4. **Hiring Decision**
5. **Job Offer**
6. **Pre-Hire Verification Workflow**

---

## 2. Job Posting Transition Matrix

| From \ To | DRAFT | PUBLISHED | ACTIVE | PAUSED | CLOSED | ARCHIVED |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **DRAFT** | — | **ALLOWED** | **ALLOWED** | FORBIDDEN | FORBIDDEN | FORBIDDEN |
| **PUBLISHED** | FORBIDDEN | — | FORBIDDEN | **ALLOWED** | **ALLOWED** | FORBIDDEN |
| **ACTIVE** | FORBIDDEN | FORBIDDEN | — | **ALLOWED** | **ALLOWED** | **ALLOWED** |
| **PAUSED** | FORBIDDEN | FORBIDDEN | **ALLOWED** | — | **ALLOWED** | FORBIDDEN |
| **CLOSED** | FORBIDDEN | FORBIDDEN | **ALLOWED** | FORBIDDEN | — | **ALLOWED** |
| **ARCHIVED** | **ALLOWED** | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | — |

*Notes:*
- **Restoration Rule**: An `ARCHIVED` job posting may only transition to `DRAFT` for review and updates before reactivation. Direct jump from `ARCHIVED` to `ACTIVE` or `PUBLISHED` is strictly rejected.
- **Forbidden Transitions**: Trigger `InvalidJobStatusTransitionException`.

---

## 3. Application Lifecycle Transition Matrix

| From \ To | SUBMITTED | UNDER_REVIEW | SHORTLISTED | SCREENING | INT_SCHED | INT_COMPL | OFFER_PEND | OFFER_EXT | OFFER_ACC | PRE_HIRE | HIRED | REJECTED | WITHDRAWN |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **SUBMITTED** | — | **YES** | **YES** | **YES** | NO | NO | NO | NO | NO | NO | NO | **YES** | **YES** |
| **UNDER_REVIEW** | NO | — | **YES** | **YES** | **YES** | NO | NO | NO | NO | NO | NO | **YES** | **YES** |
| **SHORTLISTED** | NO | NO | — | **YES** | **YES** | NO | NO | NO | NO | NO | NO | **YES** | **YES** |
| **SCREENING** | NO | NO | NO | — | **YES** | NO | NO | NO | NO | NO | NO | **YES** | **YES** |
| **INT_SCHED** | NO | NO | NO | NO | — | **YES** | NO | NO | NO | NO | NO | **YES** | **YES** |
| **INT_COMPL** | NO | NO | NO | NO | **YES** | — | **YES** | **YES** | NO | NO | NO | **YES** | **YES** |
| **OFFER_PEND** | NO | NO | NO | NO | NO | NO | — | **YES** | NO | NO | NO | **YES** | **YES** |
| **OFFER_EXT** | NO | NO | NO | NO | NO | NO | NO | — | **YES** | NO | NO | **YES** | **YES** |
| **OFFER_ACC** | NO | NO | NO | NO | NO | NO | NO | NO | — | **YES** | **YES** | **YES** | **YES** |
| **PRE_HIRE** | NO | NO | NO | NO | NO | NO | NO | NO | NO | — | **YES** | **YES** | **YES** |
| **HIRED** | NO | NO | NO | NO | NO | NO | NO | NO | NO | NO | — | NO | NO |
| **REJECTED** | NO | NO | NO | NO | NO | NO | NO | NO | NO | NO | NO | — | NO |
| **WITHDRAWN** | NO | NO | NO | NO | NO | NO | NO | NO | NO | NO | NO | NO | — |

*Key Policies:*
- **Terminal States**: `HIRED`, `REJECTED`, `WITHDRAWN` have no outgoing transitions. Any transition attempt throws `InvalidApplicationStatusTransitionException`.
- **Rejection Precondition**: Mandatory `rejectionReason` with length >= 3.
- **Withdrawal Precondition**: Actor must be candidate owner (`isCandidateOwner == true`).
- **Hiring Precondition**: Actor must possess elevated administrative permissions (`COMPANY_ADMIN`, `COMPANY_OWNER`, or `SUPER_ADMIN`).

---

## 4. Interview Lifecycle Transition Matrix

| From \ To | SCHEDULED | CONFIRMED | IN_PROGRESS | COMPLETED | CANCELLED | RESCHEDULED |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **SCHEDULED** | — | **ALLOWED** | **ALLOWED** | **ALLOWED** | **ALLOWED** | **ALLOWED** |
| **CONFIRMED** | FORBIDDEN | — | **ALLOWED** | **ALLOWED** | **ALLOWED** | **ALLOWED** |
| **IN_PROGRESS** | FORBIDDEN | FORBIDDEN | — | **ALLOWED** | **ALLOWED** | FORBIDDEN |
| **COMPLETED** | FORBIDDEN | FORBIDDEN | FORBIDDEN | — | FORBIDDEN | FORBIDDEN |
| **CANCELLED** | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | — | FORBIDDEN |
| **RESCHEDULED**| **ALLOWED** | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | — |

*Rescheduling Policy:*
- Once an interview is in `COMPLETED` or `CANCELLED` status, rescheduling is strictly prohibited and throws `InvalidInterviewStatusTransitionException`.

---

## 5. Job Offer Transition Matrix

| From \ To | DRAFT | PENDING_APPROVAL | APPROVED | DELIVERED | ACCEPTED | REJECTED | EXPIRED | CANCELLED |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **DRAFT** | — | **ALLOWED** | **ALLOWED** | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | **ALLOWED** |
| **PENDING_APPROVAL** | **ALLOWED** | — | **ALLOWED** | FORBIDDEN | FORBIDDEN | **ALLOWED** | FORBIDDEN | **ALLOWED** |
| **APPROVED** | FORBIDDEN | FORBIDDEN | — | **ALLOWED** | FORBIDDEN | FORBIDDEN | FORBIDDEN | **ALLOWED** |
| **DELIVERED** | FORBIDDEN | FORBIDDEN | FORBIDDEN | — | **ALLOWED** | **ALLOWED** | **ALLOWED** | **ALLOWED** |
| **ACCEPTED** | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | — | FORBIDDEN | FORBIDDEN | FORBIDDEN |
| **REJECTED** | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | — | FORBIDDEN | FORBIDDEN |
| **EXPIRED** | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | — | FORBIDDEN |
| **CANCELLED** | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | FORBIDDEN | — |

*Eligibility & Response Policies:*
- Offer drafting requires an `APPROVED` `HiringDecision` for the target application.
- Delivery generates a unique tracking record with idempotent replay protection.
- Candidate acceptance/rejection can only execute when status is `DELIVERED` and expiration date has not elapsed.
- Terminal states (`ACCEPTED`, `REJECTED`, `EXPIRED`, `CANCELLED`) reject candidate response with `InvalidOfferStatusTransitionException`.

---

## 6. Pre-Hire Verification Workflow Matrix

| From \ To | NOT_STARTED | IN_PROGRESS | READY_FOR_FINAL_CONFIRMATION | COMPLETED |
| :--- | :---: | :---: | :---: | :---: |
| **NOT_STARTED** | — | **ALLOWED** | FORBIDDEN | FORBIDDEN |
| **IN_PROGRESS** | FORBIDDEN | — | **ALLOWED** | FORBIDDEN |
| **READY_FOR_FINAL_CONFIRMATION** | FORBIDDEN | FORBIDDEN | — | **ALLOWED** |
| **COMPLETED** | FORBIDDEN | FORBIDDEN | FORBIDDEN | — |

*Readiness Invariant:*
- Transition to `READY_FOR_FINAL_CONFIRMATION` is computed dynamically based on child verification cases: all mandatory verification cases must be either `VERIFIED` or `WAIVED`.
- Final hiring confirmation transitions workflow to `COMPLETED` and simultaneously updates the linked Application to `HIRED`.

