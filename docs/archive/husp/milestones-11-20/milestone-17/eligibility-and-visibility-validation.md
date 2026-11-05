# Module 17 — Eligibility and Visibility Validation

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 17 — Search Data Validation and Source-to-Index Consistency  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Domain Eligibility Verification

Under HUSP domain rules, not all records in PostgreSQL are eligible for search indexing:

- **Jobs:** Ineligible states include `DRAFT`, `ARCHIVED`, `EXPIRED`, and `DELETED`. Only active/published jobs may be indexed.
- **Candidates:** Candidate profiles marked with `publicProfile = false` or `searchable = false` are restricted.
- **Companies:** Suspended or deleted companies are excluded.
- **Recruitment Documents:** Unverified or inactive documents must not be exposed publicly.

---

## 2. Ineligible Document Retention Finding

When a source record is evaluated as ineligible (`isEligible() == false`) by `HistoricalDataExtractor`, the orchestrator queries OpenSearch:
- **Expected Status:** Document absent from index (404).
- **Actual Status (Violation):** Document present in OpenSearch index.
- **Finding:**
  - **Rule ID:** `RULE_ELIGIBILITY_INELIGIBLE_DOCUMENT_INDEXED`
  - **Severity:** `HIGH`
  - **Category:** `ELIGIBILITY`
  - **Remediation:** Purge obsolete document from OpenSearch write alias via delete.

---

## 3. Visibility Overexposure

If a candidate has explicitly opted out of public discovery (`publicProfile = false` or `searchable = false`), but the envelope specifies `SearchVisibility.PUBLIC`:
- **Finding:**
  - **Rule ID:** `RULE_PRIVACY_VISIBILITY_OVEREXPOSURE`
  - **Severity:** `HIGH`
  - **Category:** `PRIVACY`
  - **Remediation:** Set `visibility = PRIVATE` or exclude entity from indexing.

