# HIAM Module 49 — Centralized Enterprise Compliance Governance

## Overview

Module 49 (`com.hyrrapp.common.iam.compliance`) provides centralized compliance policy versioning, regulatory framework control mapping (`ISO_27001`, `SOC_2`, `GDPR`, `DPDP_ACT`, `CUSTOM`), tamper-evident evidence collection/validation, independent control effectiveness assessments, legal-hold/retention enforcement, and audited evidence package exports.

## Persistence (`V1_32__iam_compliance_governance_module_49.sql`)

- `iam_compliance_policies`: Versioned policy registry with independent approval (`approved_by <> owner_id`).
- `iam_compliance_controls`: Framework mappings distinguishing `CONFIGURED`, `IMPLEMENTED`, `VERIFIED`, and `UNVERIFIED` states.
- `iam_compliance_evidence`: Automated (`IAM_REGISTRY`, `GRANT_BOUNDARY`, `TEMPORAL_M43`, `PAM_M44`, `SOD_M45`, `JML_M46`, `CERTIFICATION_M47`, `ACCESS_RISK_M48`) and manual evidence with `SHA-256` digest verification, `chk_compliance_evidence_no_self_validation`, and `trg_iam_compliance_evidence_protect` (`42501` on tampering validated payloads or deleting under legal hold/active retention).
- `iam_compliance_assessments`: Idempotent effectiveness assessments failing closed to `GAP_OPEN` / `UNVERIFIED` when evidence is missing/outdated/tampered or `IAM-R1`..`IAM-R6` recovery blockers remain open.
- `iam_compliance_audit_history`: Append-only audit trail protected by `trg_iam_compliance_history_immutable` (`42501`).

## API Endpoints (`/api/v1/iam/compliance`)

- `GET /dashboard`, `GET /policies`, `POST /policies`, `POST /policies/{id}/approve`
- `GET /controls`, `POST /controls`, `GET /controls/{id}/export`, `GET /controls/{id}/history`
- `GET /evidence`, `POST /evidence/collect`, `POST /evidence/submit`, `POST /evidence/{id}/validate`, `POST /evidence/{id}/legal-hold`, `DELETE /evidence/{id}`
- `POST /assessments`

## Frontend Routes

- `/system-admin/security/compliance-governance`
- `/security-admin/compliance-governance`
- `/audit-admin/compliance-governance` (read-only)
- `/compliance-admin/compliance-governance`
- `/app/system-admin/security/compliance-governance`
