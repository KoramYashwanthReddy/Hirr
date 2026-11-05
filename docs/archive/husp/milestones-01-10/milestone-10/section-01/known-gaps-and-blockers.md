# MODULE 10: KNOWN GAPS AND BLOCKERS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 10 — Recruitment Content and Document Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This report documents architectural dependencies, non-blocking technical debt, and upstream integration prerequisites identified during the implementation of Module 10. All items have been triaged and mapped to subsequent modules in the 60-module HUSP roadmap.

---

## 2. Technical Gap & Upstream Dependency Matrix

| ID | Description | Severity | Roadmap Module Owner | Mitigation / Current Status |
| :--- | :--- | :--- | :--- | :--- |
| **GAP-10-01** | **Outbox CDC Document Ingestion**: Kafka event consumers for `document.uploaded`, `document.verified`, and `document.deleted` are not yet active. | Medium | Module 12 (Search Ingestion Pipeline Architecture) & Module 14 (Kafka CDC Outbox Consumers) | Read replica `RecruitmentDocumentSearchProjection` provides immediate baseline for batch ingestion and backfill. |
| **GAP-10-02** | **Historical Document Backfill**: Mass-synchronization tool to backfill legacy `application_documents` into `hirrapp_documents_v1`. | Medium | Module 15 (Search Index Backfill and Historical Data Synchronization) | Document mapping, schema validation, and provisioner are ready for Module 15 batch worker invocation. |
| **GAP-10-03** | **Binary Full-Text Extraction / OCR Pipeline**: Full-text indexing currently operates on metadata and verified content summaries, not raw binary file parsing. | Low | Future Content Search Expansion (Phase 6) | High-fidelity metadata (`title`, `originalFilename`, `category`, `summary`) satisfies recruitment search requirements without introducing unstable OCR dependencies. |
| **GAP-10-04** | **Document Access Token Validation**: Server-side permission check ensuring that user holds valid JWT claims before retrieving document search hits. | Medium | Module 37 (Search Query Authorization and Data Redaction Engine) | Scoped metadata (`companyId`, `candidateId`, `applicationId`, `visibility`) is fully indexed in Module 10 to enable server-side filtering in Module 37. |

---

## 3. Blockers

* **Zero Critical Blockers**: No architectural or technical blockers impede proceeding to **Module 11: Multi-Tenant Search Index Design and Lifecycle Management**.
* All dependencies, tests, schema definitions, and mappings are fully verified and committed.

