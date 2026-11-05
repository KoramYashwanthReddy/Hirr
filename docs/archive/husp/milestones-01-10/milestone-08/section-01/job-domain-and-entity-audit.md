# MODULE 08: JOB DOMAIN AND ENTITY AUDIT

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 08 — Jobs and Job Requisition Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This audit establishes the authoritative domain models, database schema, lifecycle rules, and downstream projections governing job opportunities and requisitions in HirrApp. HUSP treats PostgreSQL as the single source of truth; OpenSearch represents an index-optimized derived representation.

---

## 2. Authoritative Domain Tables vs. Projections

| Layer | Component / Location | Entity / Projection | Ownership & Mutability |
| :--- | :--- | :--- | :--- |
| **Authoritative Core** | PostgreSQL (`job_postings`) | Canonical Job Postings | Authoritative system of record for job requisitions, compensation, work mode, and lifecycle status. |
| **Authoritative Core** | PostgreSQL (`companies`) | Canonical Company Entity | Authoritative employer identity (`id`, `name`, `industry`, `verification_status`). |
| **Lifecycle Controls** | PostgreSQL (`V76_1`, `V77_1`) | Temporal & Approval Columns | `status`, `approval_status`, `published_at`, `expires_at`, `closed_at`, `paused_at`. |
| **Projection Layer** | `services/hyrrapp-search-service` | `JobSearchProjection` (`search_job_projections`) | Materialized read replica aggregating job postings and company metadata for search ingestion. |
| **Search Engine Layer** | `services/hyrrapp-search-service` | `SearchDocumentEnvelope` / OpenSearch index `hirrapp_jobs_v1` | Derived, search-optimized inverted index with strict dynamic mapping and full-text analyzers. |

---

## 3. Job Field Audit

| Field Name | Authoritative Source | Projection Field | Index Status | Classification & Privacy |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `job_postings.id` | `id` | Indexed (`sourceId`) | Public primary key |
| `title` | `job_postings.title` | `title` | Indexed (`title`) | Display-safe job title |
| `companyName` | `job_postings.company` / `companies.name` | `companyName` | Indexed (`attributes.companyName`) | Public employer name |
| `companyId` | `job_postings.company_id` | `companyId` | Indexed (`companyId`) | Multi-tenant partition key |
| `location` | `job_postings.location` | `location` | Indexed (`attributes.location`) | Geographical job location |
| `workMode` | `job_postings.work_mode` | `workMode` | Indexed (`attributes.workMode`) | `REMOTE`, `HYBRID`, `ONSITE` |
| `employmentType` | `job_postings.employment_type` | `employmentType` | Indexed (`attributes.employmentType`) | `FULL_TIME`, `CONTRACT`, etc. |
| `experienceLevel` | `job_postings.experience_level` | `experienceLevel` | Indexed (`attributes.experienceLevel`)| `ENTRY_LEVEL`, `SENIOR`, etc. |
| `department` | `job_postings.department` | `department` | Indexed (`attributes.department`) | Organizational department |
| `skills` | `job_postings.skills` | `skills` | Indexed (`attributes.skills`, `skillsText`)| Normalized skill keywords |
| `salaryMin` / `salaryMax` | `job_postings.salary_min` / `max` | `salaryMin` / `salaryMax` | Indexed (`attributes.salaryMin`/`Max`)| Numeric range filter |
| `currency` | `job_postings.currency` | `currency` | Indexed (`attributes.currency`) | ISO currency code (default: `INR`) |
| `description` | `job_postings.description` | `description` | Indexed (`content`) | Full-text role description |
| `status` | `job_postings.status` | `status` | Indexed (`attributes.status`) | `ACTIVE`, `DRAFT`, `CLOSED`, etc. |
| `postedAt` | `job_postings.published_at` | `postedAt` | Indexed (`sourceUpdatedAt`) | Publication timestamp |
| `approvalNotes` | `job_postings.approval_notes` | Excluded from projection | **PROHIBITED** | Confidential internal hiring note |
| `approvedBy` | `job_postings.approved_by` | Excluded from projection | **PROHIBITED** | Internal recruiter username |
| `closeReason` | `job_postings.close_reason` | Excluded from projection | **PROHIBITED** | Internal withdrawal reason |

---

## 4. Architectural Invariants Verified

* **Zero Duplication**: Search documents derive from read-replica projections without altering primary business data.
* **Separation of Concerns**: Requisitions representing internal headcount or draft requisitions are barred from public search visibility.
* **Strict Minimization**: Internal approval notes and recruiter communications are excluded at the mapper and validator boundary.

