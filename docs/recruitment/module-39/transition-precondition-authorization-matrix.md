# Transition Precondition & Authorization Matrix

## 1. Overview

This document specifies the authorization requirements (RBAC), multi-tenant ownership constraints, and prerequisites that govern each recruitment lifecycle transition in HirrApp.

---

## 2. Precondition & Authorization Rules

| Entity / Transition | Target State | Required Roles / Actor | Tenant Ownership Check | Prerequisite Entity State / Business Checks |
| :--- | :--- | :--- | :--- | :--- |
| **Job Posting: Publish** | `ACTIVE` / `PUBLISHED` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Job `companyId` must match authenticated caller tenant | Job title, description, department, and location must be non-null and valid. |
| **Job Posting: Close** | `CLOSED` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Job `companyId` must match authenticated caller tenant | Current state must be `ACTIVE` or `PAUSED`. |
| **Job Posting: Archive** | `ARCHIVED` | `COMPANY_ADMIN`, `COMPANY_OWNER` | Job `companyId` must match authenticated caller tenant | Current state must be `ACTIVE` or `CLOSED`. |
| **Job Posting: Restore** | `DRAFT` | `COMPANY_ADMIN`, `COMPANY_OWNER` | Job `companyId` must match authenticated caller tenant | Current state must be `ARCHIVED`. |
| **Application: Review / Shortlist** | `UNDER_REVIEW`, `SHORTLISTED` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | Application job must belong to caller company | Application must not be in a terminal state (`HIRED`, `REJECTED`, `WITHDRAWN`). |
| **Application: Reject** | `REJECTED` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | Application job must belong to caller company | Rejection reason is mandatory and must contain at least 3 characters. |
| **Application: Withdraw** | `WITHDRAWN` | `CANDIDATE` (Owner Only) | Candidate ID must match authenticated principal | Can only be withdrawn if not already in terminal state. Company members cannot withdraw on behalf of candidate. |
| **Application: Hire** | `HIRED` | `COMPANY_ADMIN`, `COMPANY_OWNER`, `SUPER_ADMIN` | Application job must belong to caller company | Candidate must have accepted offer and verified pre-hire checks. Standard recruiters cannot directly force `HIRED` without admin role. |
| **Interview: Schedule** | `SCHEDULED` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | Application must belong to caller company | Interviewer must have active membership in company; scheduled time must be in future. |
| **Interview: Reschedule** | `RESCHEDULED` | `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER` | Interview company must match caller company | Interview cannot be in terminal status `COMPLETED` or `CANCELLED`. |
| **Interview: Complete** | `COMPLETED` | `INTERVIEWER`, `RECRUITER` | Interview company must match caller company | Feedback record can be submitted; status transitions to `COMPLETED`. |
| **Hiring Decision: Record** | `APPROVED` / `REJECTED` | `HIRING_MANAGER`, `RECRUITER`, `COMPANY_ADMIN` | Target application belongs to caller company | Application must have completed screening/interviews. |
| **Job Offer: Draft** | `DRAFT` | `RECRUITER`, `COMPANY_ADMIN` | Application belongs to caller company | Application must have an `APPROVED` `HiringDecision`. Salary and title must be valid. |
| **Job Offer: Submit for Approval** | `PENDING_APPROVAL` | `RECRUITER` | Offer belongs to caller company | Draft offer must be complete with positive compensation amount. |
| **Job Offer: Approve** | `APPROVED` | `COMPANY_ADMIN`, `COMPANY_OWNER`, designated approver | Offer belongs to caller company | Approver cannot approve if already rejected or if required approval tier is higher. |
| **Job Offer: Deliver** | `DELIVERED` | `RECRUITER`, `COMPANY_ADMIN` | Offer belongs to caller company | Offer must be `APPROVED`. Delivery requires an idempotency key to prevent double-sends. |
| **Job Offer: Accept** | `ACCEPTED` | `CANDIDATE` (Target Candidate Only) | Offer candidate ID must match authenticated candidate | Offer must be in `DELIVERED` status and current timestamp < expiration timestamp. |
| **Pre-Hire: Initiate** | `IN_PROGRESS` | System / `RECRUITER` / `COMPANY_ADMIN` | Offer belongs to caller company | Offer must be `ACCEPTED`. |
| **Pre-Hire: Confirm Final Hire** | `COMPLETED` | `COMPANY_ADMIN`, `COMPANY_OWNER`, `SUPER_ADMIN` | Pre-hire workflow belongs to caller company | Pre-hire readiness status must be `READY_FOR_FINAL_CONFIRMATION` (all mandatory cases verified or waived). |

