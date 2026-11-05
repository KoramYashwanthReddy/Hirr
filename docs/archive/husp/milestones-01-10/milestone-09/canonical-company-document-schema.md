# MODULE 09: CANONICAL COMPANY DOCUMENT SCHEMA

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 09 — Company and Organization Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This specification defines the canonical schema structure for company and organization search documents indexed into the Hirr Unified Search Platform. All company records conform to the universal `SearchDocumentEnvelope` contract with `SearchEntityType.COMPANY`, enforcing rigid dynamic mapping constraints, strongly typed attributes, and strict schema versioning.

---

## 2. Canonical Document Envelope JSON Specification

```json
{
  "id": "company:2001",
  "entityType": "COMPANY",
  "sourceId": 2001,
  "schemaVersion": 1,
  "title": "Acme Cloud Solutions",
  "content": "Acme Cloud Solutions Cloud Computing Hyderabad, India Leading provider of enterprise cloud infrastructure and modern search platforms.",
  "visibility": "PUBLIC",
  "tenantId": "default",
  "companyId": "2001",
  "sourceUpdatedAt": "2026-11-01T21:00:00Z",
  "indexedAt": "2026-11-01T21:05:00Z",
  "attributes": {
    "industry": "Cloud Computing",
    "location": "Hyderabad, India",
    "website": "https://acmecloud.example.com",
    "sizeRange": "500-1000",
    "logoUrl": "https://cdn.example.com/acme.png",
    "activeJobsCount": 24,
    "verified": true,
    "status": "ACTIVE"
  }
}
```

---

## 3. Schema Property Matrix

| Field | JSON Type | OpenSearch Type | Constraints & Governance |
| :--- | :--- | :--- | :--- |
| `id` | `string` | `keyword` | Deterministic format: `company:{sourceId}`. Required. |
| `entityType` | `string` | `keyword` | Constant: `"COMPANY"`. Validated by enum `SearchEntityType.COMPANY`. |
| `sourceId` | `number` | `long` | Authoritative PostgreSQL primary key. Required. |
| `schemaVersion` | `integer` | `integer` | Current version: `1`. Guaranteed backward compatibility. |
| `title` | `string` | `text` + `keyword` | Organization legal or trade name. Sub-field `raw` for sorting. |
| `content` | `string` | `text` | Search corpus concatenating name, industry, location, and description. |
| `visibility` | `string` | `keyword` | Enum: `PUBLIC`, `COMPANY_INTERNAL`, `DELETED`. |
| `tenantId` | `string` | `keyword` | Platform partition identifier (defaults to `"default"`). |
| `companyId` | `string` | `keyword` | String representation of `sourceId`; company is its own organization root. |
| `sourceUpdatedAt`| `string` | `date` | Timestamp of last modification in authoritative store. |
| `indexedAt` | `string` | `date` | Timestamp when HUSP ingested the record. |
| `attributes` | `object` | `object` | Strongly-typed nested dictionary with `"dynamic": "strict"`. |

---

## 4. Strict Dynamic Mapping Validation Rules

1. **Root Dynamic Constraint**: The root mapping explicitly sets `"dynamic": "strict"`. Any unmapped top-level JSON property immediately causes OpenSearch to reject the document.
2. **Attributes Dynamic Constraint**: The nested `"attributes"` object explicitly sets `"dynamic": "strict"`. Adding ad-hoc or unapproved attributes produces an indexing error.
3. **Sensitive Attribute Rejection**: The `CompanyIndexMappingValidator` scans all attribute keys before transmission and halts indexing if restricted tokens (e.g. `gstin`, `cin`, `taxid`, `bankaccount`) are detected.

