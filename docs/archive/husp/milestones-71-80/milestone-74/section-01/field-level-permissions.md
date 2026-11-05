# Field-Level Export Permissions — HUSP Module 74

## 1. Permission Matrix

Exported candidate data is governed by strict role-based access controls. Permission to search does **not** grant automatic permission to export sensitive personal or evaluation data.

| Field Key | Category | Sensitivity | Standard User (`ROLE_USER`) | Recruiter / Admin (`ROLE_RECRUITER`, `ROLE_ADMIN`) |
|---|---|---|---|---|
| `name` | BASIC | Public | Exportable | Exportable |
| `headline` | BASIC | Public | Exportable | Exportable |
| `currentCompany` | EXPERIENCE | Public | Exportable | Exportable |
| `location` | BASIC | Public | Exportable | Exportable |
| `skills` | EXPERIENCE | Public | Exportable | Exportable |
| `experienceYears` | EXPERIENCE | Public | Exportable | Exportable |
| `connectionDegree` | BASIC | Public | Exportable | Exportable |
| `matchScore` | EVALUATION | Public | Exportable | Exportable |
| `email` | CONTACT | **Sensitive** | **Restricted / Masked (`[RESTRICTED]`)** | **Exportable (Audited)** |
| `phone` | CONTACT | **Sensitive** | **Restricted / Masked (`[RESTRICTED]`)** | **Exportable (Audited)** |
| `compensation` | EVALUATION | **Sensitive** | **Restricted / Masked (`[RESTRICTED]`)** | **Exportable (Audited)** |
| `notes` | EVALUATION | **Sensitive** | **Restricted / Masked (`[RESTRICTED]`)** | **Exportable (Audited)** |

---

## 2. Sensitive Action Auditing

Whenever a recruiter or administrative user exports sensitive fields (such as emails, phone numbers, or recruiter notes), a specific audit record with `action_type = SENSITIVE_FIELD_EXPORTED` is generated and recorded in both `search_export_audit_records` and `SuperAdminAuditLogService`.

