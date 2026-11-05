# MODULE 09: COMPANY DOMAIN AND ENTITY AUDIT

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 09 — Company and Organization Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This domain and entity audit establishes the authoritative data models, schema contracts, organizational lifecycle states, and projection boundaries governing employers and organizations in HirrApp. In accordance with HUSP core architectural principles, PostgreSQL serves as the immutable system of record for corporate entities, while OpenSearch provides a read-optimized, index-backed projection strictly filtered for search discoverability.

---

## 2. Authoritative Domain Tables vs. Projections

| Layer | Component / Location | Entity / Projection | Ownership & Mutability |
| :--- | :--- | :--- | :--- |
| **Authoritative Core** | PostgreSQL (`companies`) | Canonical Company Entity | Authoritative system of record for corporate profiles, legal registration, industry taxonomy, verification badges, and operational status. |
| **Verification & Compliance** | PostgreSQL (`company_verifications`) | Compliance & Audit Records | Authoritative store for tax IDs, corporate registration documents, GSTIN/CIN records, and compliance officer reviews. Strictly isolated from search. |
| **Projection Layer** | `services/hyrrapp-search-service` | `CompanySearchProjection` (`search_company_projections`) | Materialized read replica aggregating public and internal company attributes for fast, non-blocking ingestion. |
| **Search Engine Layer** | `services/hyrrapp-search-service` | `SearchDocumentEnvelope` / OpenSearch index `hirrapp_companies_v1` | Derived, search-optimized inverted index with strict dynamic mapping, custom analyzers, and status-driven visibility controls. |

---

## 3. Comprehensive Company Field Audit

| Field Name | Authoritative Source | Projection Field | Index Target | Classification & Handling |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `companies.id` | `id` | `sourceId` | Unique primary key; seeds deterministic ID `company:{id}`. |
| `name` | `companies.name` | `name` | `title` (`title.raw`) | Organization business name; analyzed with `company_name_analyzer`. |
| `industry` | `companies.industry` | `industry` | `attributes.industry` | Keyword normalized with `company_keyword_normalizer`. |
| `location` | `companies.location` | `location` | `attributes.location` (`location.raw`) | Organization headquarters or primary operating region. |
| `description` | `companies.description` | `description` | `content` | Full-text profile, mission statement, and corporate overview. |
| `website` | `companies.website` | `website` | `attributes.website` | Official web portal URI; normalized keyword. |
| `sizeRange` | `companies.size_range` | `sizeRange` | `attributes.sizeRange` | Employee count band (e.g., `1-10`, `500-1000`, `10000+`). |
| `logoUrl` | `companies.logo_url` | `logoUrl` | `attributes.logoUrl` | CDN asset link; stored in document but unindexed (`"index": false`). |
| `activeJobsCount` | Aggregated from `job_postings` | `activeJobsCount` | `attributes.activeJobsCount` | Live requisition counter; defaults to `0`. |
| `verified` | `companies.is_verified` | `verified` | `attributes.verified` | Trust verification badge; dictates public searchability. |
| `status` | `companies.status` | `status` | `attributes.status` | Operational status (`ACTIVE`, `PENDING`, `SUSPENDED`, `DELETED`). |
| `updatedAt` | `companies.updated_at` | `updatedAt` | `sourceUpdatedAt` | ISO 8601 temporal checkpoint for CDC ordering. |
| `gstin` / `cin` / `taxId` | `companies.tax_id` | Excluded | **PROHIBITED** | Sensitive financial and legal registration identifier. |
| `bankAccount` | `companies.bank_details` | Excluded | **PROHIBITED** | Corporate payroll / banking information. |
| `verificationNotes` | `company_verifications.notes` | Excluded | **PROHIBITED** | Internal trust & safety compliance remarks. |
| `invitationToken` | `company_invites.token` | Excluded | **PROHIBITED** | Cryptographic invitation and onboarding secrets. |

---

## 4. Architectural Invariants Enforced

1. **PostgreSQL Authoritative Hegemony**: Search documents are strictly read-only projections. Search ingestion never modifies `companies` or related tables.
2. **Explicit Verification Barrier**: Only verified, active organizations are visible in public candidate and anonymous search streams.
3. **Strict Minimization**: Corporate tax identifiers, banking credentials, and internal compliance review notes are barred by mapping validator invariants.

