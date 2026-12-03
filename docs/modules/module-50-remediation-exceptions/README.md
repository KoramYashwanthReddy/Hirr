# HIAM Module 50 — Access Remediation, Governance Exceptions & Risk Acceptance

## Overview

Module 50 (`com.hyrrapp.common.iam.remediation`) completes Phase 10 by providing centralized remediation case management, time-bound governance exceptions with compensating controls, formal risk acceptance workflows, and independent closure verification.

## Persistence (`V1_33__iam_remediation_exceptions_module_50.sql`)

- `iam_remediation_cases`: Tracks cases from `OPEN` → `PLAN_SUBMITTED` → `PLAN_APPROVED` → `EXECUTED` → `VERIFIED_CLOSED` (or `ESCALATED` / `EXECUTION_BLOCKED` / `REOPENED`), enforcing `chk_remediation_no_self_approve` and `chk_remediation_no_self_verify`.
- `iam_governance_exceptions`: Tracks policy exceptions (`REQUESTED` → `APPROVED` / `ACTIVE` → `EXPIRED` / `REVOKED`), prohibiting protected permissions, requiring compensating controls + evidence references, and requiring fresh approval on renewals.
- `iam_risk_acceptances`: Tracks residual risk acceptances (`PENDING_APPROVAL` → `ACCEPTED` / `REJECTED`) with independent approval (`chk_risk_acceptance_no_self_approval`); never grants permissions or overrides mandatory controls.
- `iam_remediation_history`: Append-only audit trail protected by `trg_iam_remediation_history_immutable` (`42501`).

## API Endpoints (`/api/v1/iam/remediation`)

- `GET /dashboard`, `GET /cases`, `POST /cases`, `POST /cases/from-finding/{findingId}`
- `POST /cases/{id}/{submit-plan|approve-plan|execute|verify|reopen}`, `GET /cases/{id}/history`
- `GET /exceptions`, `POST /exceptions`, `POST /exceptions/{id}/{decide|renew|revoke}`
- `GET /risk-acceptances`, `POST /risk-acceptances`, `POST /risk-acceptances/{id}/decide`

## Frontend Routes

- `/system-admin/security/remediation-governance`
- `/security-admin/remediation-governance`
- `/audit-admin/remediation-governance` (read-only)
- `/compliance-admin/remediation-governance` (read-only)
- `/app/system-admin/security/remediation-governance`

## Phase 10 Integrated Readiness (Modules 46–50)

- **Implementation Readiness:** `READY`
- **Production Activation Readiness:** `NO-GO` until `IAM-R1`..`IAM-R6` are resolved and PostgreSQL integration tests (`V1_29`–`V1_33`) run in CI.
