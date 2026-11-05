# MODULE 11: TENANT LIFECYCLE OPERATIONS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 11 — Multi-Tenant Search Index Design and Lifecycle Management  
**Date**: November 2026  

---

## 1. Executive Summary

This operational guide defines how HUSP search indices respond to business tenant lifecycle events—including employer onboarding, account deactivation, tenant offboarding, and organizational reassignments.

---

## 2. Tenant Lifecycle Event Matrix

| Tenant Event | Authoritative Trigger | Search Index Action | Query & Visibility Impact |
| :--- | :--- | :--- | :--- |
| **Tenant Onboarding** | Company registration approved in PostgreSQL (`verified=true`). | Company entity indexed into `hirrapp_companies_v1`. | Instantly discoverable in public employer directory. No new physical index required. |
| **Job Posting Created** | Recruiter publishes job in `hyrrapp-jobs-service`. | Job document indexed into `hirrapp_jobs_v1` with `companyId`. | Discoverable by all candidates under that employer. |
| **Tenant Suspended** | Company flagged or billing overdue (`status='SUSPENDED'`). | Company and job documents updated with `visibility=COMPANY_INTERNAL`. | Immediately hidden from public search streams; accessible only to company admins. |
| **Tenant Offboarding** | Company account closed (`status='DELETED'`). | Documents updated to `visibility=DELETED` or tombstoned. | Excluded from all search queries. Physical index is **not** deleted. |
| **Reassignment** | Job requisition or candidate profile reassigned to another company. | Re-indexing with updated `companyId` executes as an atomic upsert on deterministic ID. | Prevents duplicate document creation under stale tenant ownership. |

---

## 3. High-Security Enterprise Onboarding (Virtual Namespace)

For premium enterprise customers requiring virtual isolation:
1. An explicit filtered alias can be created pointing to the shared index:
   ```json
   {
     "actions": [
       {
         "add": {
           "index": "hirrapp_jobs_v1",
           "alias": "hirrapp_jobs_tenant_42",
           "filter": { "term": { "companyId": 42 } }
         }
       }
     ]
   }
   ```
2. This provides dedicated logical query scoping without incurring the cluster shard tax of dedicated physical indices.

---

## 4. Failure Safety & Data Leakage Prevention

If tenant context is unavailable, invalid, or mismatched during query execution:
* The query pipeline **fails closed**, returning an empty result set or throwing `SecurityException`.
* Under no circumstance does search fall back to an unpartitioned cross-tenant query.

