# MODULE 10: PRIVACY AND DATA MINIMIZATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 10 — Recruitment Content and Document Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This standard defines the corporate privacy, regulatory data minimization, and sensitive attribute exclusion boundaries governing the recruitment content and document search index. In compliance with GDPR, India DPDP Act, and enterprise security standards, all raw file paths, internal storage keys, credentials, compliance review notes, and private hiring discussions are strictly excluded from the search engine.

---

## 2. Prohibited Fields & Exclusion Invariants

The `DocumentIndexMappingValidator` enforces strict rejection of sensitive fields:

| Category | Prohibited Field Tokens | Risk Justification |
| :--- | :--- | :--- |
| **Storage & Infrastructure** | `storagereference`, `storagecredentials`, `filepath` | Raw S3 bucket paths, object keys, or filesystem directories expose internal server architecture and storage topology. |
| **Verification & Recruiter Notes** | `verificationnotes`, `privatenotes`, `internalcomments` | Internal recruiter observations, compliance failure reasons, or background check details are strictly confidential. |
| **Credentials & Secrets** | `password`, `hash`, `secret`, `token`, `jwt` | Authentication tokens, presigned URLs, and encryption keys. |
| **Direct Contact PII** | `phone`, `phonenumber`, `email`, `personalemail` | Personal phone numbers or email addresses of candidates or hiring managers. |
| **Identity & Financial** | `taxid`, `gstin`, `cin`, `pan`, `ssn`, `ein`, `bankaccount` | Government IDs, tax identification numbers, and banking details. |
| **Offer Terms & Screening** | `salaryoffer`, `screeninganswers`, `interviewfeedback` | Private compensation figures and raw screening interview logs. |

---

## 3. Defense-in-Depth Implementation Layers

1. **Projection Query Boundary**:
   * `RecruitmentDocumentSearchProjection` deliberately queries only the 16 approved metadata fields (`id`, `title`, `documentCategory`, `companyId`, `candidateId`, `applicationId`, `ownerId`, `originalFilename`, `mimeType`, `fileSize`, `fileChecksum`, `verificationStatus`, `isActive`, `isPublic`, `contentSummary`, `updatedAt`).
   * `storageReference` and `verificationNotes` from `application_documents` are intentionally omitted.

2. **Mapper Sanitization Layer**:
   * `RecruitmentDocumentSearchDocumentMapper` constructs the `SearchDocumentEnvelope` with only approved attributes.

3. **Validator Security Invariant**:
   * Prior to serialization, `DocumentIndexMappingValidator.validateDocument(envelope)` scans all attribute keys against `PROHIBITED_FIELDS`.
   * Detection of any restricted token throws a `java.lang.SecurityException` and immediately halts indexing.

4. **Strict Dynamic Mapping**:
   * `"dynamic": "strict"` at both root and attribute levels causes OpenSearch to reject payloads containing unmapped attributes.

