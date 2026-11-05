# MODULE 06: DOMAIN AND SEARCHABLE ENTITY AUDIT

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 06 — Canonical Search Document Model and Entity Registry  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Authoritative Data Ownership & Non-Duplication Policy

HUSP establishes a strict separation between **authoritative business domain records** and **derived search representations**:
1. **Source of Truth Invariant**: Primary microservices (`hyrrapp-jobs-service`, `hyrrapp-profile-service`, `hyrrapp-company-service`, `hyrrapp-core-backend`) remain the sole authoritative systems of record for recruitment transactions.
2. **Derived Projections**: The search platform maintains denormalized projections (`search_job_projections`, `search_candidate_projections`, `search_company_projections`) strictly for query performance and indexing. Search documents are ephemeral and reproducible from primary sources.
3. **No Direct Business Mutations**: Search document indexing or scoring updates never write back to or alter authoritative transactional records.
4. **Zero Entity Class Duplication**: HUSP reuses existing primary identifiers (`jobId`, `userId`, `companyId`) to maintain unambiguous provenance across systems.

---

## 2. Audited Entity Domains & Search Scope

| Entity Domain | Authoritative Service | Current Implementation in Repo | Search Capability Status | Primary Key / Source ID |
| :--- | :--- | :--- | :--- | :--- |
| **Jobs & Requisitions** | `hyrrapp-jobs-service` | `JobSearchProjection` in search service, `Job` in monolith | **Active & Mapped** | `Long id` |
| **Candidates & Profiles**| `hyrrapp-profile-service` | `CandidateSearchProjection` in search service, `User/Profile` in monolith | **Active & Mapped** | `Long id` (User ID `userId`) |
| **Companies & Employers**| `hyrrapp-company-service` | `CompanySearchProjection` in search service, `Company` in monolith | **Active & Mapped** | `Long id` |
| **Recruitment Content** | `hyrrapp-core-backend` | Policy and guide templates in core backend | **Deferred to Module 10** | `Long id` |
| **Applications** | `hyrrapp-applications-service` | Applications microservice & core monolith | **Not in Public Search** | Governed by Recruiter Workflow |
| **Interviews** | `hyrrapp-interview-service` | Interview scheduling & video sessions | **Not in Public Search** | Internal Calendar/Interview Scope |

---

## 3. Privacy & Visibility Boundaries Discovered

1. **Jobs Visibility**:
   - `ACTIVE` jobs are publicly searchable by anonymous guests and all registered users.
   - `DRAFT`, `PAUSED`, or `CLOSED` jobs are restricted to internal recruiters of the owning company (`companyId`).
2. **Candidates Visibility**:
   - Only profiles with `publicProfile = true` and `searchable = true` may appear in broad search results.
   - Candidate search is restricted to verified recruiter roles (`RECRUITER`, `COMPANY_ADMIN`, `SUPER_ADMIN`).
   - Private contact information (passwords, phone numbers, email addresses) is stripped from search projections.
3. **Company Visibility**:
   - Verified companies (`verified = true`) with active status are publicly indexable.

