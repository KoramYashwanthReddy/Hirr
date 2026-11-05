# Module 37 — Cache Ownership and Data Classification

## 1. Overview

A critical requirement of an enterprise distributed cache architecture is establishing unambiguous data ownership and strict data classification rules. This document specifies which service owns each cached resource, the canonical persistence layer, and security restrictions governing what data may or may not be placed into Redis.

---

## 2. Canonical Data Ownership Matrix

| Domain | Service Owner | Canonical PostgreSQL Table(s) | Cache Policy Namespace | Eviction Rights |
|:---|:---|:---|:---|:---|
| **Subscriptions & Pricing** | `billing-service` | `subscription_plans`, `subscription_prices` | `hirr:billing:v1` | Exclusive to `billing-service` and Super Admin |
| **User Subscriptions** | `billing-service` | `subscriptions`, `subscription_invoices` | `hirr:billing:v1:tenant:{id}` | Exclusive to `billing-service` |
| **Job Postings** | `recruitment-service` | `jobs`, `job_skills` | `hirr:recruitment:v1` | Exclusive to `recruitment-service` |
| **Candidate Applications** | `recruitment-service` | `job_applications`, `application_stages` | `hirr:recruitment:v1:tenant:{id}` | Exclusive to `recruitment-service` |
| **Recommendation Results** | `recommendation-service` | `recommendation_runs`, `recommendation_scores` | `hirr:recommendation:v1` | Exclusive to `recommendation-service` |
| **User Profiles** | `user-service` | `users`, `user_profiles` | `hirr:user:v1` | Exclusive to `user-service` |
| **Company Profiles** | `company-service` | `companies`, `company_locations` | `hirr:company:v1` | Exclusive to `company-service` |
| **Notification Settings** | `notification-service` | `user_notification_preferences` | `hirr:notification:v1` | Exclusive to `notification-service` |

---

## 3. Data Classification and Cache Eligibility

```mermaid
flowchart TD
    Data[Data Item to Cache] --> CheckPII{Contains Passwords, Tokens, Secrets, SSN, Credit Cards?}
    CheckPII -- YES --> Prohibit[PROHIBIT CACHING / FAIL CLOSED]
    CheckPII -- NO --> CheckTenant{Belongs to Single Tenant?}
    CheckTenant -- YES --> TenantScoped[Store under hirr:svc:dom:v1:tenant:id:key]
    CheckTenant -- NO --> GlobalScoped[Store under hirr:svc:dom:v1:global:key]
```

### 3.1 Prohibited Data Categories (Never Cached in Redis)
1. **Raw Passwords & Credentials**: User plaintext passwords, bcrypt hashes, PBKDF2 hashes.
2. **Payment Instrument Details**: Primary Account Numbers (PANs), card CVVs, bank account tokens.
3. **Cryptographic Keys**: JWT private signing keys, symmetric AES encryption keys, webhook secrets.
4. **Sensitive Personal Identifiable Information (SPII)**: National ID numbers, tax IDs, passport copies.

### 3.2 Permitted Data Categories (Safe for Redis Caching)
1. **Public Catalog Metadata**: Published subscription tiers, feature flags, public job postings.
2. **Aggregated Statistics**: Candidate counts per pipeline stage, dashboard metrics, recommendation scores.
3. **Session Revocation Markers**: SHA-256 hashes of revoked JWT tokens (`hirr:blacklist:jwt:{hash}`).
4. **Rate Limit Counters**: Integer counters with fixed TTL windows.

---

## 4. Architectural Rules
- **Rule 37-DOC-01**: No cross-service writes to foreign cache namespaces. Service A must never write directly to `hirr:billing:*` if Service A is not `billing-service`.
- **Rule 37-DOC-02**: All cross-service cache invalidation must occur through domain events published to the transactional outbox (`CACHE_INVALIDATION_TRIGGERED`).
- **Rule 37-DOC-03**: The database layer is authoritative. If an inconsistency between Redis and PostgreSQL is detected, Redis is always evicted and re-read from PostgreSQL.

