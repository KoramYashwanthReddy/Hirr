# Module 17 — Findings and Severity Model

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 17 — Search Data Validation and Source-to-Index Consistency  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Severity Taxonomy

Module 17 establishes a 5-tier severity classification model:

| Severity | Operational Meaning | Exemplary Findings |
| :--- | :--- | :--- |
| **`CRITICAL`** | Confirmed tenant-isolation violation or prohibited sensitive-field / secret exposure | `RULE_TENANT_ISOLATION_MISMATCH`, `RULE_PRIVACY_PROHIBITED_FIELD`, `RULE_TENANT_UNAPPROVED_INDEX_TARGET` |
| **`HIGH`** | Confirmed source/index corruption, missing eligible document, or ineligible document retained | `RULE_CONSISTENCY_MISSING_DOCUMENT`, `RULE_ELIGIBILITY_INELIGIBLE_DOCUMENT_INDEXED`, `RULE_CONSISTENCY_TITLE_MISMATCH` |
| **`MEDIUM`** | Stale document, missing non-critical required field, or minor schema defect | `RULE_SCHEMA_REQUIRED_FIELD_MISSING`, `RULE_CONSISTENCY_STALE_DOCUMENT`, `RULE_SCHEMA_INVALID_VERSION` |
| **`LOW`** | Non-critical schema observation or cluster mapping query warning | `RULE_SCHEMA_OPTIONAL_MISMATCH`, `RULE_MAPPING_CLUSTER_INSPECTION_FAILED` |
| **`INFORMATIONAL`**| Contextual note or coverage limitation that does not establish an error | OpenSearch cluster offline in test simulation mode |

---

## 2. Finding Categories

- **`SCHEMA`:** Structural envelope compliance, required field checks, schema versions.
- **`MAPPING`:** Index mapping properties, alias definitions, strict dynamic mappings.
- **`CONSISTENCY`:** Field value parity between PostgreSQL source and OpenSearch document.
- **`ELIGIBILITY`:** Compliance with domain publishing and lifecycle rules.
- **`TENANT_ISOLATION`:** Tenancy boundaries, companyId consistency, canonical routing.
- **`PRIVACY`:** Prohibited field protection, zero-leakage masking, profile visibility.
- **`IDENTITY`:** Canonical document ID formatting, source reference integrity.

