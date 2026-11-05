# MODULE 09: PRIVACY AND DATA MINIMIZATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 09 — Company and Organization Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This standard defines the corporate privacy, regulatory data minimization, and sensitive attribute exclusion boundaries governing the company search index. In compliance with enterprise data governance (ISO 27001, SOC 2, GDPR), all financial, tax, compliance, and credential fields are strictly barred from the search engine.

---

## 2. Prohibited Fields & Exclusion Invariants

The `CompanyIndexMappingValidator` enforces a zero-tolerance policy against prohibited attributes. The following tokens are barred both from OpenSearch schema mappings and from indexed document attributes:

| Category | Prohibited Field Tokens | Risk Justification |
| :--- | :--- | :--- |
| **Tax & Corporate Registration** | `taxid`, `gstin`, `cin`, `pan`, `ssn`, `ein` | Official national tax identifiers and corporate registration codes are strictly confidential. |
| **Financial & Banking** | `bankaccount`, `billingnotes`, `accountnumber` | Corporate banking, payment methods, and invoice records must never be exposed to search infrastructure. |
| **Compliance & Verification** | `verificationnotes`, `incorporationcertificate` | Internal risk scores, compliance audit notes, and legal filings uploaded during verification review. |
| **Authentication & Tokens** | `password`, `hash`, `secret`, `token`, `jwt`, `invitationtoken` | Credentials, invite links, and signing tokens. |
| **Direct Contact PII** | `phone`, `phonenumber`, `email`, `personalemail` | Personal phone numbers or private emails of corporate executives and recruiters. |

---

## 3. Defense-in-Depth Implementation Layers

1. **Projection Query Boundary**:
   * `CompanySearchProjection` deliberately queries only the 10 public/operational attributes (`id`, `name`, `industry`, `location`, `description`, `website`, `sizeRange`, `logoUrl`, `activeJobsCount`, `verified`, `status`, `updatedAt`).
   * Compliance and financial tables (`company_verifications`, `billing_accounts`) are never joined.

2. **Mapper Sanitization Layer**:
   * `CompanySearchDocumentMapper` constructs the `SearchDocumentEnvelope` with only approved attributes. Unmapped properties are omitted entirely.

3. **Validator Security Invariant**:
   * Prior to serialization, `CompanyIndexMappingValidator.validateDocument(envelope)` scans all attribute keys case-insensitively against `PROHIBITED_FIELDS`.
   * Detection of any banned token immediately throws `java.lang.SecurityException` and aborts indexing.

4. **OpenSearch Strict Dynamic Mapping**:
   * `"dynamic": "strict"` at both root and attribute levels causes OpenSearch to reject any payload containing unmapped fields.

