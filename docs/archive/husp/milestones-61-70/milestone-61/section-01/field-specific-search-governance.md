# HUSP Module 61 — Field-Specific Search Governance

## 1. Governance Architecture

In enterprise recruitment search, allowing arbitrary field queries can lead to data leaks (e.g., searching by private internal candidate notes, SSN, salary bands, or system flags) or denial of service by triggering unindexed field scans.

HUSP enforces centralized field governance through `BooleanSearchFieldRegistry`.

---

## 2. Permitted Field Mappings & Domain Whitelist

| Entity Domain | User Field Alias | OpenSearch Target Field | Restricted To Role |
| :--- | :--- | :--- | :--- |
| **All Domains** | `title` | `title` | Public |
| **All Domains** | `location` | `location` | Public |
| **All Domains** | `company` | `company_name` | Public |
| **All Domains** | `category` | `category` | Public |
| **All Domains** | `type` | `entity_type` | Public |
| **CANDIDATE** | `skill` / `skills` | `skills` | Public |
| **CANDIDATE** | `experience` | `experience_level` | Recruiter, Admin |
| **CANDIDATE** | `education` | `education` | Recruiter, Admin |
| **JOB** | `department` | `department` | Public |
| **JOB** | `workmode` / `work_mode` | `work_mode` | Public |
| **JOB** | `skill` / `skills` | `skills` | Public |
| **JOB** | `experience` | `experience_level` | Public |
| **COMPANY** | `industry` | `industry` | Public |
| **DOCUMENT** | `doctype` / `doc_type` | `document_type` | Public |

---

## 3. Blacklisted & Protected Fields

The following fields are strictly blacklisted from user-initiated query predicates:
- `tenant_id` / `tenantId`
- `visibility`
- `deleted`
- `passwordHash` / `credential`
- `salary` / `compensation` (unless explicitly modeled in authorized facet filter)
- `internalNotes` / `interviewerFeedback`
- `auditTimestamp` / `version`

Any attempt to query these fields directly via `field:value` (e.g., `tenantId:123`, `deleted:false`) is rejected with a validation error indicating that the field qualifier is not supported.

