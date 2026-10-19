# HirrApp Subscription Platform — Module 04: API & UI Integration

## 1. REST API Endpoints

### A. Public Plan Catalog Endpoints (`PlanCatalogController`)
Base Path: `/api/v1/plans`

| Method | Endpoint | Authorization | Description |
|---|---|---|---|
| `GET` | `/` | Public | Returns available active plans (`List<SubscriptionPlanEntity>`), backward-compatible with existing frontend clients. |
| `GET` | `/catalog` | Public | Returns full public catalog with published version details (`List<PlanDefinitionDto>`), filtered by audience (`COMPANY`, `INDIVIDUAL_USER`). Drafts and retired versions are excluded. |
| `GET` | `/{code}` | Public | Returns single plan offering with its active published version details. |

### B. Administrative Plan Versioning Endpoints (`SuperAdminBillingController`)
Base Path: `/api/super-admin/billing`  
Authorization: Requires `hasAnyRole('ADMIN', 'SUPER_ADMIN')`

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/plans/catalog` | Retrieves all plan definitions with full version trees. |
| `GET` | `/plans/{id}/definition` | Retrieves specific plan definition with its active published version. |
| `GET` | `/plans/{id}/versions` | Retrieves complete revision history of all versions (`DRAFT`, `PUBLISHED`, `RETIRED`, `ARCHIVED`) for a plan. |
| `GET` | `/plans/versions/{versionId}` | Retrieves specific plan version details and immutability flags. |
| `POST` | `/plans/{id}/versions` | Creates a new `DRAFT` version for a plan with custom commercial terms. |
| `POST` | `/plans/versions/{versionId}/clone` | Clones a version's terms into a new `DRAFT` with an incremented version number. |
| `PUT` | `/plans/versions/{versionId}` | Updates editable fields on a `DRAFT` version (rejects if `PUBLISHED` or `RETIRED`). |
| `POST` | `/plans/versions/{versionId}/publish` | Validates and publishes a draft version, retiring any previous active version. |
| `POST` | `/plans/versions/{versionId}/retire` | Retires a published version from active sale. |
| `POST` | `/plans/versions/{versionId}/archive` | Permanently archives a draft or retired version. |

---

## 2. Super Admin Billing Console Integration

The Super Admin Billing interface ([`index.html`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/superadmin/billing/index.html)):
* Displays active version badges (e.g. `v1 (PUBLISHED)`, `v2 (DRAFT)`).
* Exposes "New Version Draft", "Clone Version", and "Publish Version" actions in the plan management panel.
* Enforces UI guard rails: published commercial terms (price, interval, currency, trial days) are rendered read-only, prompting administrators to clone into a new draft revision to modify terms.
