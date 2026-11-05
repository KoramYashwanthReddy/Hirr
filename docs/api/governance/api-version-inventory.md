# HirrApp API Version Inventory & Lifecycle Catalog

## 1. Overview

This document provides a comprehensive inventory of API endpoints, routing versions, lifecycle states, and successor mapping across all domain modules of **HirrApp** (`careertrack-backend`).

---

## 2. Inventory by Domain Service

### 2.1 Identity, Authentication & Profile
| Method | Route | Version | Lifecycle State | Successor Route | Description / Consumer |
|---|---|---|---|---|---|
| `POST` | `/api/auth/login` | `v0` | `ACTIVE` | `/api/v1/auth/login` (planned) | User authentication, returns JWT access & refresh tokens |
| `POST` | `/api/auth/refresh` | `v0` | `ACTIVE` | `/api/v1/auth/refresh` (planned) | JWT token rotation |
| `GET` | `/api/profile` | `v0` | `DEPRECATED` | `/api/v1/profile` | Legacy user profile retrieval |
| `GET` | `/api/v1/profile` | `v1` | `ACTIVE` | - | Canonical user profile with workspace context |
| `PUT` | `/api/v1/profile` | `v1` | `ACTIVE` | - | Update candidate/recruiter profile |

### 2.2 Jobs & Search Service
| Method | Route | Version | Lifecycle State | Successor Route | Description / Consumer |
|---|---|---|---|---|---|
| `GET` | `/api/jobs` | `v0` | `DEPRECATED` | `/api/v1/jobs` | Legacy public job listing |
| `POST` | `/api/jobs` | `v0` | `DEPRECATED` | `/api/v1/jobs` | Legacy job creation by recruiter |
| `GET` | `/api/v1/jobs` | `v1` | `ACTIVE` | - | Canonical public & filtered job listing |
| `POST` | `/api/v1/jobs` | `v1` | `ACTIVE` | - | Canonical job creation with schema validation |
| `GET` | `/api/v1/jobs/{id}` | `v1` | `ACTIVE` | - | Job details retrieval |
| `PUT` | `/api/v1/jobs/{id}` | `v1` | `ACTIVE` | - | Job posting update |
| `GET` | `/api/v1/jobs/search` | `v1` | `ACTIVE` | - | Advanced faceted search over jobs |
| `GET` | `/api/v1/candidates/search` | `v1` | `ACTIVE` | - | Recruiter candidate talent search |

### 2.3 Job Applications
| Method | Route | Version | Lifecycle State | Successor Route | Description / Consumer |
|---|---|---|---|---|---|
| `POST` | `/api/applications` | `v0` | `DEPRECATED` | `/api/v1/applications` | Legacy job application submission |
| `GET` | `/api/applications/{id}`| `v0` | `DEPRECATED` | `/api/v1/applications/{id}` | Legacy application status retrieval |
| `POST` | `/api/v1/applications` | `v1` | `ACTIVE` | - | Canonical job application submission |
| `POST` | `/api/v1/applications/service/apply` | `v1` | `ACTIVE` | - | Service-boundary application submission with transactional outbox |
| `GET` | `/api/v1/applications/service/jobs/{jobId}/applications` | `v1` | `ACTIVE` | - | Recruiter pipeline application list |

### 2.4 Interviews & Calendar Scheduling
| Method | Route | Version | Lifecycle State | Successor Route | Description / Consumer |
|---|---|---|---|---|---|
| `GET` | `/api/interviews` | `v0` | `DEPRECATED` | `/api/v1/interviews` | Legacy interview listing |
| `POST` | `/api/v1/interviews` | `v1` | `ACTIVE` | - | Schedule interview round |
| `GET` | `/api/v1/interviews/schedule` | `v1` | `ACTIVE` | - | Real-time calendar availability slots |
| `POST` | `/api/v1/interviews/{id}/feedback` | `v1` | `ACTIVE` | - | Interviewer scorecard submission |

### 2.5 Recommendation Engine & Career Intelligence
| Method | Route | Version | Lifecycle State | Successor Route | Description / Consumer |
|---|---|---|---|---|---|
| `GET` | `/api/v1/recommendations/jobs` | `v1` | `ACTIVE` | - | Candidate AI-recommended jobs |
| `GET` | `/api/v1/recommendations/candidates` | `v1` | `ACTIVE` | - | Recruiter talent match recommendations |
| `GET` | `/api/v1/career-intelligence/insights` | `v1` | `ACTIVE` | - | Market salary benchmarks & skill graphs |

### 2.6 ATS Integrations & Developer Portal
| Method | Route | Version | Lifecycle State | Successor Route | Description / Consumer |
|---|---|---|---|---|---|
| `GET` | `/api/v1/integrations/developer-portal/keys` | `v1` | `ACTIVE` | - | API key management for partners |
| `POST` | `/api/v1/integrations/developer-portal/keys` | `v1` | `ACTIVE` | - | Generate new scoped API key |
| `POST` | `/api/v1/webhooks/ats/{provider}` | `v1` | `ACTIVE` | - | Ingest ATS candidate & requisition events |

### 2.7 Super Admin Governance (Module 52)
| Method | Route | Version | Lifecycle State | Successor Route | Description / Consumer |
|---|---|---|---|---|---|
| `GET` | `/api/v1/admin/api-governance/endpoints` | `v1` | `ACTIVE` | - | Full registry metadata listing |
| `GET` | `/api/v1/admin/api-governance/deprecated`| `v1` | `ACTIVE` | - | Filtered list of deprecated/sunset/retired routes |
| `PUT` | `/api/v1/admin/api-governance/endpoints/{method}/state` | `v1` | `ACTIVE` | - | Dynamic lifecycle state transitions |
