# API Specification — HUSP Module 74

## 1. Search Export Endpoints (`/api/v1/search/exports`)

| Method | Endpoint | Description | Auth Required |
|---|---|---|---|
| `GET` | `/api/v1/search/exports/fields` | Retrieve available export field definitions with role-based authorization status | Yes |
| `POST` | `/api/v1/search/exports/preview` | Preview sample export rows and estimated record count | Yes |
| `POST` | `/api/v1/search/exports` | Submit an asynchronous search export job (`202 Accepted`) | Yes |
| `GET` | `/api/v1/search/exports/{jobId}` | Retrieve job status, processed records, and progress percentage | Yes |
| `GET` | `/api/v1/search/exports` | List user's export jobs with optional `status` filter and pagination | Yes |
| `POST` | `/api/v1/search/exports/{jobId}/cancel` | Cancel an in-flight export job | Yes |

---

## 2. Search Report Management Endpoints (`/api/v1/search/reports`)

| Method | Endpoint | Description | Auth Required |
|---|---|---|---|
| `GET` | `/api/v1/search/reports` | List user's active reports with search query and pagination | Yes |
| `GET` | `/api/v1/search/reports/{reportId}` | Retrieve report metadata and download telemetry | Yes |
| `GET` | `/api/v1/search/reports/{reportId}/download` | Stream protected report file with `Content-Disposition` and `nosniff` | Yes |
| `DELETE` | `/api/v1/search/reports/{reportId}` | Delete report metadata and purge physical storage file | Yes |
| `GET` | `/api/v1/search/reports/audit` | Retrieve user's export audit logs with optional `actionType` filter | Yes |

