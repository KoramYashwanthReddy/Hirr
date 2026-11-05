# MODULE 09: KNOWN GAPS AND BLOCKERS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 09 — Company and Organization Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This report documents architectural dependencies, non-blocking technical debt, and upstream integration prerequisites identified during the implementation of Module 09. All gaps have been triaged and mapped to subsequent modules in the 60-module HUSP roadmap.

---

## 2. Technical Gap & Upstream Dependency Matrix

| ID | Description | Severity | Roadmap Module Owner | Mitigation / Current Status |
| :--- | :--- | :--- | :--- | :--- |
| **GAP-09-01** | **Outbox CDC & Event Pipeline**: Live Kafka event consumption (`company.created`, `company.updated`) for asynchronous index updates is not yet connected. | Medium | Module 12 (Search Ingestion Pipeline Architecture) & Module 14 (Kafka CDC Outbox Consumers) | Materialized read-replica `CompanySearchProjection` provides immediate baseline for batch ingestion and backfill. |
| **GAP-09-02** | **Historical Bulk Backfill**: Mass-synchronization tool to backfill legacy PostgreSQL `companies` records into `hirrapp_companies_v1`. | Medium | Module 15 (Search Index Backfill and Historical Data Synchronization) | Schema validation and provisioning components are verified and ready for Module 15 batch worker invocation. |
| **GAP-09-03** | **Live Active Job Requisition Rollup**: `activeJobsCount` currently reflects projection snapshots rather than a real-time reactive trigger from job posting status changes. | Low | Module 18 (Real-Time Search Ingestion Synchronization) | Scheduled reconciliation queries update the projection table until real-time event triggers are landed in Phase 3. |
| **GAP-09-04** | **Dedicated Company Search REST Endpoints**: Public endpoints (`/api/v1/search/companies`) for query execution, auto-complete, and faceted filtering. | Low | Module 24 (Unified Search Query API) & Module 28 (Faceted Search API) | Schema, analyzers, and indices are fully prepared for query builder integration in Phase 4. |

---

## 3. Blockers

* **Zero Critical Blockers**: No architectural or technical blockers impede proceeding to **Module 10: Recruitment Content and Document Search Index**.
* All dependencies, tests, schema definitions, and mappings are fully verified and committed.

