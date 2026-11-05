# HUSP Security Scope and Asset Inventory

## 1. Scope Definition
This document catalogs the complete security boundary, data classifications, threat surfaces, and digital assets encompassed by the Hirr Unified Search Platform (HUSP) security audit under **Module 58**.

## 2. Protected Data Assets & Sensitivity Classification
| Asset Name | Data Classification | Sensitivity Level | Description / Key Fields | Protection Mechanism |
| :--- | :--- | :--- | :--- | :--- |
| **Candidate Profiles** | PII / Confidential | CRITICAL | Full name, email, phone number, work history, resume snippets. | RBAC (`ROLE_RECRUITER`), snippet PII redaction (`[REDACTED_EMAIL]`, `[REDACTED_PHONE]`). |
| **Recruitment Documents** | Tenant Confidential | CRITICAL | Internal evaluation notes, offer letters, resume files. | Strict tenant boundary enforcement, company-isolated indexes/routing. |
| **Job Postings** | Public / External | LOW | Job title, description, skills, location, compensation range. | Public domain access, company verification. |
| **Company Profiles** | Public / External | LOW | Company name, overview, logo URL, verified badge. | Public domain access. |
| **Search Queries & Clicks** | Pseudonymized Telemetry | HIGH | Query hash, normalized query length, entity type, click position. | Zero raw query text, zero candidate emails, bounded low-cardinality metrics. |
| **Security Credentials** | Restricted System Secrets | RESTRICTED | Database passwords, JWT signing secret, Redis auth, Kafka certs. | Spring Vault / environment variables; strictly excluded from logs and DTOs. |

## 3. Threat Surfaces and Trust Boundaries
```mermaid
flowchart TD
    Client[Web / Mobile Clients] -->|HTTPS + JWT Bearer| Gateway[API Gateway / Ingress]
    Gateway -->|Forwarded Headers| Controller[Search REST Controllers]
    Controller -->|Authentication Context| SecurityFilter[SearchJwtAuthenticationFilter]
    SecurityFilter -->|Principal Context| AuthzService[SearchAuthorizationService]
    AuthzService -->|Enforced Query Bounds| SearchEngine[OpenSearch Client]
    AuthzService -->|Tenant Key Cache| CacheLayer[Redis Cache Service]
    CDC[Debezium / PostgreSQL CDC] -->|CDC Events| Kafka[Kafka Event Backbone]
    Kafka -->|Tenant Validated Events| Indexer[Search Index Sync Service]
    Indexer -->|Document Upsert| SearchEngine
```

## 4. Security Inventory & Control Coverage
1. **Public Ingress**: `/api/v1/search/jobs/**`, `/api/v1/search/companies/**`. Open for public discovery; rate-limited and query-bounded.
2. **Authenticated Ingress**: `/api/v1/search/candidates/**`, `/api/v1/search/documents/**`. Strict role assertions (`ROLE_RECRUITER`, `ROLE_ADMIN`).
3. **Admin Ingress**: `/api/v1/search/admin/**`. Strict administrative assertion (`hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')`).
4. **Internal State Storage**: PostgreSQL (System of Record), OpenSearch (Derived Indices), Redis (Disposable Cache), Kafka (CDC Stream).

