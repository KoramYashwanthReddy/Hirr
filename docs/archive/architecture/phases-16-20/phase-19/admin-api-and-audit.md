# Module 19 — Admin API & Audit Specification

## 1. Implemented Endpoints (`EmailTemplateStudioController`)

Base paths: `/api/v1/admin/email-template-studio` and `/api/admin/email-template-studio`.

| Method | Endpoint | Access Level | Description |
|---|---|---|---|
| `GET` | `/templates` | Super Admin / Read-Only Auditor | Paginated list & search by `search`, `family`, `locale`, `status` |
| `GET` | `/templates/{templateKey}/locales/{locale}` | Super Admin / Read-Only Auditor | Full template metadata, active/draft versions, synthetic sample fixture, and test-send posture |
| `GET` | `/templates/{templateKey}/locales/{locale}/versions` | Super Admin / Read-Only Auditor | Immutable version history ordered newest first |
| `GET` | `/templates/{templateKey}/locales/{locale}/versions/{versionNumber}` | Super Admin / Read-Only Auditor | Specific immutable version snapshot |
| `GET` | `/templates/{templateKey}/locales/{locale}/compare` | Super Admin / Read-Only Auditor | Safe field-by-field diff between `baseVersion` and `targetVersion` |
| `POST` | `/templates/{templateKey}/locales/{locale}/validate` | Super Admin / Read-Only Auditor | Validates candidate draft against Module 18 contracts |
| `POST` | `/templates/{templateKey}/locales/{locale}/preview` | Super Admin / Read-Only Auditor | Side-effect-free HTML + plain-text preview via Module 18 |
| `POST` / `PUT` | `/templates/{templateKey}/locales/{locale}/drafts` | Super Admin Write Only | Creates a new immutable draft version (`VALIDATED` / `VALIDATION_FAILED`) without changing active version |
| `POST` | `/templates/{templateKey}/locales/{locale}/publish` | Super Admin Write Only | Atomically publishes a validated version with `expectedLockVersion` and mandatory `changeReason` |
| `POST` | `/templates/{templateKey}/locales/{locale}/rollback/{targetVersion}` | Super Admin Write Only | Re-validates historical `targetVersion` and activates a new immutable version derived from it |
| `POST` | `/templates/{templateKey}/locales/{locale}/test-send` | Super Admin Write Only | Validates and processes a controlled test-send request to an allowlisted recipient |
| `GET` | `/audit-events` | Super Admin / Read-Only Auditor | Retrieves studio publication, rollback, draft, and test-send audit trail |
| `GET` | `/test-send-posture` | Super Admin / Read-Only Auditor | Reports live test-send configuration and recipient allowlist |

---

## 2. Authorization & Role Matrix

- **Unauthenticated**: `401 Unauthorized`
- **`USER` (Candidate/Standard User)**: `403 Forbidden`
- **`COMPANY_ADMIN`**: `403 Forbidden` (global platform email templates cannot be viewed or modified by tenant company admins)
- **`ADMIN_READONLY` / `AUDITOR`**: `200 OK` on read/preview/validate endpoints; `403 Forbidden` on `drafts`, `publish`, `rollback`, and `test-send`
- **`SUPERADMIN` / `SUPER_ADMIN` / `ADMIN`**: Full read and write studio access

