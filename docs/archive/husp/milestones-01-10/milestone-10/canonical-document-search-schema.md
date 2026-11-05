# MODULE 10: CANONICAL DOCUMENT SEARCH SCHEMA

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 10 — Recruitment Content and Document Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This specification defines the canonical schema structure for recruitment documents, file attachments, and content metadata indexed into the Hirr Unified Search Platform. All documents conform to the universal `SearchDocumentEnvelope` contract with `SearchEntityType.DOCUMENT`, enforcing strict dynamic mapping, strong attribute typing, and schema versioning.

---

## 2. Canonical Document Envelope JSON Specification

```json
{
  "id": "document:8001",
  "entityType": "DOCUMENT",
  "sourceId": 8001,
  "schemaVersion": 1,
  "title": "Staff Systems Architect Hiring Rubric",
  "content": "Staff Systems Architect Hiring Rubric APPLICATION_ATTACHMENT Architect_Rubric_2026.pdf Official hiring evaluation rubric and technical competencies for Staff Architect positions.",
  "visibility": "PUBLIC",
  "tenantId": "default",
  "companyId": "99",
  "sourceUpdatedAt": "2026-11-01T21:00:00Z",
  "indexedAt": "2026-11-01T21:15:00Z",
  "attributes": {
    "documentCategory": "APPLICATION_ATTACHMENT",
    "originalFilename": "Architect_Rubric_2026.pdf",
    "mimeType": "application/pdf",
    "fileSize": 1048576,
    "fileChecksum": "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
    "verificationStatus": "VERIFIED",
    "candidateId": 3050,
    "applicationId": 450,
    "ownerId": 12,
    "isActive": true,
    "isPublic": true
  }
}
```

---

## 3. Schema Property Matrix

| Property | JSON Type | OpenSearch Type | Constraints & Governance |
| :--- | :--- | :--- | :--- |
| `id` | `string` | `keyword` | Deterministic format: `document:{sourceId}`. Required. |
| `entityType` | `string` | `keyword` | Constant: `"DOCUMENT"`. Validated by `SearchEntityType.DOCUMENT`. |
| `sourceId` | `number` | `long` | Authoritative PostgreSQL primary key. Required. |
| `schemaVersion` | `integer` | `integer` | Current version: `1` (`DocumentIndexDefinition.SCHEMA_VERSION`). |
| `title` | `string` | `text` + `keyword` | Document title / descriptive name. Sub-field `raw` for sorting. |
| `content` | `string` | `text` | Search corpus concatenating title, category, filename, and content summary. |
| `visibility` | `string` | `keyword` | Enum: `PUBLIC`, `COMPANY_INTERNAL`, `DELETED`. |
| `tenantId` | `string` | `keyword` | Multi-tenant partition key (defaults to `"default"`). |
| `companyId` | `string` | `keyword` | Owning company identifier for multi-tenant isolation. |
| `sourceUpdatedAt`| `string` | `date` | Timestamp of last modification in authoritative store. |
| `indexedAt` | `string` | `date` | Timestamp when HUSP ingested the record. |
| `attributes` | `object` | `object` | Strongly-typed nested dictionary with `"dynamic": "strict"`. |

---

## 4. Strict Dynamic Mapping Validation Rules

1. **Root Dynamic Constraint**: The root mapping enforces `"dynamic": "strict"`. Any unmapped top-level JSON property causes OpenSearch to reject the document.
2. **Attributes Dynamic Constraint**: The nested `"attributes"` object enforces `"dynamic": "strict"`. Unregistered properties cannot silently expand the index.
3. **Data Minimization & Sensitive Property Rejection**: Any prohibited attribute (such as `storageReference`, `verificationNotes`, `password`, `taxId`) immediately triggers a `SecurityException` during envelope validation.

