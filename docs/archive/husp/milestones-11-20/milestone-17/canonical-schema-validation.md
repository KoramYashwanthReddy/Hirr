# Module 17 — Canonical Schema Validation

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 17 — Search Data Validation and Source-to-Index Consistency  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Schema Validation Architecture

Canonical schema validation is implemented in `CanonicalSchemaValidator.java`. It verifies that every search document conforms to the canonical envelope requirements and domain-specific rules defined in `SearchEntityRegistry` (Module 06).

```
                      +------------------------------------------+
                      |         SearchDocumentEnvelope           |
                      +--------------------+---------------------+
                                           |
                   +-----------------------+-----------------------+
                   |                       |                       |
            Envelope Invariants     Deterministic Identity    Domain Required Fields
            - entityType != null    - id == entityType:sourceId - JOB: companyName, status
            - sourceId > 0                                    - CANDIDATE: fullName, headline
            - title != blank                                  - COMPANY: name, industry
            - schemaVersion >= 1                              - DOCUMENT: documentCategory
            - visibility != null
```

---

## 2. Invariant Rules and Diagnostic Codes

| Rule Identifier | Checked Condition | Failure Severity | Failure Category | Diagnostic Outcome |
| :--- | :--- | :--- | :--- | :--- |
| **`RULE_SCHEMA_NULL_DOCUMENT`** | Document envelope is null | `CRITICAL` | `SCHEMA` | Envelope null pointer error |
| **`RULE_SCHEMA_MISSING_ENTITY_TYPE`** | `entityType == null` | `CRITICAL` | `SCHEMA` | Unclassified entity type |
| **`RULE_SCHEMA_INVALID_SOURCE_ID`** | `sourceId == null \|\| sourceId <= 0` | `CRITICAL` | `SCHEMA` | Invalid source identifier |
| **`RULE_IDENTITY_DETERMINISTIC_ID_MISMATCH`** | `id != entityType:sourceId` | `HIGH` | `IDENTITY` | Non-canonical document identifier |
| **`RULE_SCHEMA_INVALID_VERSION`** | `schemaVersion < 1` | `MEDIUM` | `SCHEMA` | Invalid schema version |
| **`RULE_SCHEMA_MISSING_TITLE`** | `title == null \|\| title.isBlank()` | `HIGH` | `SCHEMA` | Blank or null searchable title |
| **`RULE_SCHEMA_REQUIRED_FIELD_MISSING`** | Missing mandatory domain attribute | `HIGH` / `MEDIUM` | `SCHEMA` | Required field missing from envelope |

---

## 3. Domain Required Fields

- **`JOB`:** Mandatory attributes include `companyId` (tenant ID), `companyName`, and `status`.
- **`CANDIDATE`:** Mandatory attributes include `fullName`, `headline`, and `location`.
- **`COMPANY`:** Mandatory attributes include `name` and `industry`.
- **`DOCUMENT`:** Mandatory attributes include `companyId`, `originalFilename`, and `documentCategory`.

