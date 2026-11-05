# MODULE 11: EXISTING MULTI-TENANT ARCHITECTURE AUDIT

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 11 — Multi-Tenant Search Index Design and Lifecycle Management  
**Date**: November 2026  

---

## 1. Executive Summary

This architecture audit investigates the multi-tenant data organization, tenancy models, and isolation mechanisms across the HirrApp enterprise recruitment platform and the Hirr Unified Search Platform (HUSP). It clarifies the distinct operational layers governing business tenants, organizations, user accounts, and OpenSearch index structures.

---

## 2. HirrApp Authoritative Multi-Tenancy Model

HirrApp employs a **shared database, shared schema architecture with row-level tenant partitioning** in PostgreSQL:

| Architectural Concept | Real-World Representation | Authoritative Location | Multi-Tenancy Role |
| :--- | :--- | :--- | :--- |
| **Business Tenant** | Employer / Organization entity | `companies` table | Top-level tenant container for jobs, applications, hiring pipelines, and billing. |
| **User Account** | Individual user (Candidate / Recruiter / Admin) | `users` table | Global or company-affiliated identity authenticated via Spring Security JWT. |
| **Membership / Affiliation** | Recruiter or hiring manager relationship | `company_members` / JWT `company_id` claim | Connects a user account to a company tenant context. |
| **Owning Entity** | Job requisition or application document | `company_id` column on domain tables | Discriminator column establishing authoritative data ownership. |

---

## 3. Physical vs. Logical Separation Distinction

To prevent architectural ambiguity, HUSP explicitly defines and separates these concepts:

1. **Business Tenant**: The legal corporate customer (e.g., *TechCorp Solutions*, `company_id = 42`).
2. **Company / Organization**: The authoritative employer record stored in PostgreSQL.
3. **User Account**: A candidate or employee who may or may not belong to a company.
4. **Search Document Owning Entity**: The `companyId` metadata field present on tenant-scoped search envelopes (`SearchDocumentEnvelope.companyId`).
5. **OpenSearch Logical Index Family**: A domain-specific collection (`CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`).
6. **OpenSearch Index Alias**: A decoupled abstraction layer (`hirrapp_jobs_read`, `hirrapp_jobs_write`) routing search and ingestion traffic.
7. **Physical Index Generation**: The immutable, versioned underlying OpenSearch index (e.g., `hirrapp_jobs_v1`).

---

## 4. Current HUSP Index Baseline (Modules 07–10)

Inspection of Modules 07 through 10 reveals four established index families:

| Family | Physical Index | Read Alias | Write Alias | Schema Version | Tenancy Posture |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **CANDIDATE** | `hirrapp_candidates_v1` | `hirrapp_candidates_read` | `hirrapp_candidates_write` | 1 | Global with profile visibility flags (`public_profile`, `searchable`). |
| **JOB** | `hirrapp_jobs_v1` | `hirrapp_jobs_read` | `hirrapp_jobs_write` | 1 | Tenant-scoped (`companyId`) with public vs internal visibility. |
| **COMPANY** | `hirrapp_companies_v1` | `hirrapp_companies_read` | `hirrapp_companies_write` | 1 | Self-referential tenant root (`companyId = sourceId`). |
| **DOCUMENT**| `hirrapp_documents_v1` | `hirrapp_documents_read` | `hirrapp_documents_write` | 1 | Tenant-scoped (`companyId`) with strict privacy gating. |

---

## 5. Architectural Gap Identified

Prior to Module 11, each index family managed its own provisioner independently without a centralized lifecycle coordinator, formal state transition machine, destructive-operation safeguards, or standardized tenant-context validation. Module 11 resolves these gaps without altering the verified index contracts.

