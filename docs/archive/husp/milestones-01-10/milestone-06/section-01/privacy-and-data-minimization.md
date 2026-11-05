# MODULE 06: PRIVACY AND DATA MINIMIZATION POLICY

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 06 — Canonical Search Document Model and Entity Registry  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Data Minimization Invariants

In compliance with enterprise data privacy standards (GDPR, CCPA/CPRA, and India DPDP Act), search documents must contain **only the minimum data strictly necessary for search discovery, faceted navigation, and result rendering**:

1. **Strictly Prohibited Fields (Never Indexed in Search Documents)**:
   - Account passwords, salt hashes, and credential tokens.
   - Bank accounts, payment methods, billing transaction details.
   - Government identification numbers (Aadhaar, SSN, PAN, Tax IDs).
   - Sensitive personal health or biometric data.
   - Private candidate communication logs, confidential interview scores.
2. **Restricted Contact Details**:
   - Candidate direct phone numbers and personal email addresses are **excluded** from search document text and attributes.
   - Recruiters view contact details only after unlocking or receiving an explicit application via the primary Recruitment/Application workflow.
3. **Right to Be Forgotten / Erasure**:
   - When a user deletes their profile or revokes search visibility (`publicProfile = false`), the search projection is immediately updated and an eviction command is propagated to OpenSearch.

---

## 2. PII Sanitization at Mapper Boundary

The domain mappers (`JobSearchDocumentMapper`, `CandidateSearchDocumentMapper`, `CompanySearchDocumentMapper`) enforce field filtering at the mapping boundary:
- Explicit whitelist of attributes added via `envelope.addAttribute(key, value)`.
- Generic object graph serialization (`objectMapper.convertValue(entity)`) is forbidden to prevent accidental exposure of newly added database columns.

