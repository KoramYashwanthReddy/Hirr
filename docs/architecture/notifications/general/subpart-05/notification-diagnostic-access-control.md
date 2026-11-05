# Notification Diagnostic Access Control & Privacy Architecture

## 1. Executive Summary

This document specifies the authorization models, role boundaries, and privacy protection controls governing diagnostic and explainability endpoints across the HirrApp Notification and Email Microservices architecture, implemented in **Module 32**.

---

## 2. Role-Based Access Control (RBAC) Matrix

| Endpoint | Permitted Roles | Scope Restriction | Sensitive Data Exposure |
| :--- | :--- | :--- | :--- |
| `GET /api/v1/notifications/{id}/explanation` | Authenticated Recipient | `userId == notification.userId` AND `tenantId == notification.tenantId` | Sanitized non-technical explanation only; internal policy keys and security rule details omitted. |
| `POST /api/v1/notifications/{id}/feedback` | Authenticated Recipient | `userId == notification.userId` AND `tenantId == notification.tenantId` | Capped, sanitized feedback comment; bound to recipient ID. |
| `GET /api/v1/notifications/{id}/feedback` | Authenticated Recipient | `userId == notification.userId` AND `tenantId == notification.tenantId` | Recipient's own feedback record only. |
| `GET /api/v1/admin/notification-decisions/audit` | `ADMIN`, `SUPERADMIN`, `SUPER_ADMIN`, `INTERNAL_SERVICE` | Scoped to caller `tenantId` (Super Admin can inspect all) | Full reason codes, policy keys, and channel exclusion maps. |
| `GET /api/v1/admin/notification-decisions/{decisionId}` | `ADMIN`, `SUPERADMIN`, `SUPER_ADMIN`, `INTERNAL_SERVICE` | Scoped to caller `tenantId` (Super Admin can inspect all) | Complete decision metadata, reason codes, and matched policy versions. |
| `GET /api/v1/admin/notification-quality/metrics` | `ADMIN`, `SUPERADMIN`, `SUPER_ADMIN`, `INTERNAL_SERVICE` | Scoped to caller `tenantId` (Super Admin can inspect all) | Aggregated stage counts and quality rates. |
| `GET /api/v1/admin/notification-feedback` | `ADMIN`, `SUPERADMIN`, `SUPER_ADMIN`, `INTERNAL_SERVICE` | Scoped to caller `tenantId` (Super Admin can inspect all) | Paginated tenant recipient feedback records. |

---

## 3. Data Sanitization and Masking Rules

1. **Zero Secret Logging**:
   - Authentication tokens, passwords, and API credentials are never written to `notification_decision_audits` or `notification_feedbacks`.
2. **User-Facing Masking**:
   - The recipient endpoint `GET /api/v1/notifications/{id}/explanation` hides internal policy keys (`matchedPolicyKey`), rule versions, and specific suppression engine internal identifiers.
   - For mandatory security events, user-facing text states: *"Important account security notification."*
3. **Cross-Tenant Guardrails**:
   - Attempting to inspect another tenant's notification, feedback, or decision audit results in an immediate `403 Forbidden` (`AccessDeniedException`), logging an audit warning without revealing the target entity's existence.

