# HIAM Module 48 — Centralized Access-Risk Detection & Remediation

## Overview

Module 48 (`com.hyrrapp.common.iam.risk`) provides centralized, evidence-backed access-risk detection, policy-driven scanning, telemetry-aware triage, and maker-checker remediation across platform and company tenants without introducing parallel authorization authorities.

## Architecture & Persistence (`V1_31__iam_access_risk_detection_module_48.sql`)

- **`iam_risk_detection_policies`**: Explicit detection policies (`EXCESSIVE_PRIVILEGE`, `UNUSED_PERMISSION`, `INACTIVE_ACCOUNT`, `ORPHANED_ASSIGNMENT`, `TERMINATED_MEMBERSHIP`, `PRIVILEGE_ACCUMULATION`, `UNNECESSARY_PRIVILEGED`, `EXPIRED_STALE_AUTHORITY`). Enforces `chk_risk_policy_no_auto_remediation` (`auto_remediation_enabled = FALSE`).
- **`iam_access_risk_scans`**: Scheduled (`AccessRiskScheduler`, lock `IAM_ACCESS_RISK_SCAN_PROCESSOR`) and on-demand idempotent scans (`idempotency_key` unique index).
- **`iam_access_risk_findings`**: Deduplicated findings (`uk_risk_finding_open_fingerprint` on `finding_fingerprint` for open statuses) with `telemetry_status` (`SUFFICIENT`, `INSUFFICIENT_TELEMETRY`, `NOT_APPLICABLE`), optimistic locking (`version`), and lifecycle states (`SUSPECTED` → `VERIFIED` / `INVESTIGATING` → `REMEDIATION_PENDING` → `REMEDIATION_APPROVED` / `REMEDIATION_BLOCKED` → `REMEDIATED` / `RESOLVED_FALSE_POSITIVE` / `REOPENED`).
- **`iam_access_risk_history`**: Append-only audit trail protected by PostgreSQL trigger `trg_iam_access_risk_history_immutable` (raises SQLSTATE `42501` on `UPDATE`, `DELETE`, `TRUNCATE`).

## Security & Fail-Closed Guarantees

1. **No Automatic Revocation**: `auto_remediation_enabled` is forced `FALSE`; execution requires `VERIFIED` → `REMEDIATION_APPROVED` → `executeRemediation` with maker-checker separation (`approvedBy != executorId != principalId`).
2. **Telemetry Honesty**: Findings lacking runtime usage telemetry or interactive `lastLoginAt` telemetry are marked `INSUFFICIENT_TELEMETRY` (`SUSPECTED`) and blocked from remediation approval until manually verified.
3. **Service Account Exclusion**: `svc-*`, `service-*`, `worker-*`, and `breakglass-*` identities are excluded from interactive inactivity detection when `excludeServiceAccounts = true`.
4. **Read-Only Oversight**: `AUDIT_ADMIN` and `COMPLIANCE_ADMIN` are blocked on all mutating endpoints via `@PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")` and rendered in `readOnly` mode in `SystemAdminAccessRiskPage`.
5. **Preserved Controls**: `Policy V1.0.0` delegation disabled, `REDIS_ENABLED=false`, and existing `NO-GO` controls remain unchanged.

## API Endpoints (`[api-route-redacted]`)

- `GET /dashboard`, `GET /policies`, `POST /policies`
- `GET /scans`, `POST /scans`
- `GET /findings`, `GET /findings/{id}/history`
- `POST /findings/{id}/{assign|verify|request-remediation|approve-remediation|execute-remediation|false-positive|reopen}`

## Frontend Routes

- `/system-admin/security/access-risk`
- `/security-admin/access-risk`
- `/audit-admin/access-risk` (read-only)
- `/compliance-admin/access-risk` (read-only)
- `/app/system-admin/security/access-risk`
