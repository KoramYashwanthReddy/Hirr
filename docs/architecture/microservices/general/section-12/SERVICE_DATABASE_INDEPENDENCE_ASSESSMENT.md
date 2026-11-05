# Service Database Independence Assessment

## Per-Service Database Boundary Readiness & Extraction Blocker Analysis

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 15 of 50 — Cross-Domain JPA Coupling Inventory  
**Status:** Baseline Final  

---

## 1. Service Database Feasibility Matrix

| Target Service | Target Schema Name | Owned Entities | Incoming Cross-JPA | Outgoing Cross-JPA | Mutating Cross-Writes | Extraction Blocker Level | Readiness for Mod 16/17 |
|---|---|---:|---:|---:|---:|---|---|
| **`hyrrapp-identity-service`** | `hyrrapp_iam_db` | 14 | 92 | 0 | 12 | **HIGH** (Target of 92 JPA refs) | Ready (Sever foreign inbound JPA) |
| **`hyrrapp-profile-service`** | `hyrrapp_profile_db` | 38 | 12 | 26 | 8 | **HIGH** (26 refs to IAM User) | Ready (Sever `@OneToOne User user`) |
| **`hyrrapp-company-service`** | `hyrrapp_company_db` | 24 | 18 | 6 | 7 | **BLOCKER** (CPL-01 `CompanyMember`) | Needs Module 16 scalar IDs |
| **`hyrrapp-job-service`** | `hyrrapp_jobs_db` | 31 | 14 | 4 | 5 | **HIGH** (SuperAdmin entity split) | Needs entity consolidation |
| **`hyrrapp-application-service`**| `hyrrapp_app_db` | 22 | 8 | 5 | 11 | **BLOCKER** (Cascade to Interview) | Needs cascade removal in Mod 16 |
| **`hyrrapp-interview-service`** | `hyrrapp_interview_db` | 18 | 2 | 3 | 4 | **BLOCKER** (CPL-04 to Application) | Needs scalar `applicationId` |
| **`hyrrapp-social-service`** | `hyrrapp_social_db` | 20 | 0 | 4 | 3 | **MEDIUM** (Scalar IDs already used) | Ready for extraction |
| **`hyrrapp-recommendation-svc`** | `hyrrapp_rec_db` | 16 | 0 | 8 | 2 | **MEDIUM** (Event-driven views) | Ready for Kafka projection |
| **`hyrrapp-billing-service`** | `hyrrapp_billing_db` | 12 | 0 | 0 | 0 | **EXTRACTED** (Zero JPA coupling) | 100% Isolated |
| **`hyrrapp-notification-service`**| `hyrrapp_notif_db` | 8 | 0 | 0 | 0 | **EXTRACTED** (Zero JPA coupling) | 100% Isolated |
| **`hyrrapp-governance-service`** | `hyrrapp_gov_db` | 22 | 2 | 2 | 9 | **HIGH** (Cross-domain audit writes)| Needs Outbox relay in Mod 18 |
| **`hyrrapp-search-service`** | `hyrrapp_search_db` | 6 | 0 | 2 | 0 | **LOW** (Read-only search queries) | Ready for ES indexing |

---

## 2. Single-Writer Violation Breakdown

The audit detected 61 repository write invocations where a service modifies data owned by another domain:
1. **Application modifying Recruiter / Interview tables**: `JobApplicationServiceImpl` directly updates `Interview` and `RecruiterTask` records.
2. **SuperAdmin modifying Company / Job tables**: `SuperAdminServiceImpl` updates `companies` and `job_postings` without routing through domain services.
3. **Auth modifying User Profile tables**: `AuthServiceImpl` initializes `user_profiles` inside registration transaction.
All 61 violations must be refactored to domain event publishing or internal service REST API calls.
