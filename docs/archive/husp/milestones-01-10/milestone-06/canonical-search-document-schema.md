# MODULE 06: CANONICAL SEARCH DOCUMENT SCHEMA

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 06 — Canonical Search Document Model and Entity Registry  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Document Envelope Architecture

The `SearchDocumentEnvelope` provides a uniform, versionable, and polymorphic container for all searchable entities across HUSP:

```json
{
  "id": "job:101",
  "entityType": "JOB",
  "sourceId": 101,
  "companyId": 42,
  "schemaVersion": 1,
  "title": "Senior Java 21 Engineer",
  "content": "Senior Java 21 Engineer TechCorp Global Bengaluru India Information Technology Java Spring Boot Kafka OpenSearch",
  "visibility": "PUBLIC",
  "sourceUpdatedAt": "2026-11-01T12:00:00",
  "indexedAt": "2026-11-01T20:38:00",
  "attributes": {
    "workMode": "REMOTE",
    "employmentType": "FULL_TIME",
    "experienceLevel": "SENIOR",
    "salaryMin": 2000000,
    "salaryMax": 3000000,
    "currency": "INR",
    "easyApply": true,
    "status": "ACTIVE",
    "applicantCount": 5
  }
}
```

---

## 2. Field Specification & Data Classifications

| Field Name | Type | Required | Description | Privacy Tier | Search / Filter / Sort |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `id` | String | Yes | Deterministic document ID (`{type}:{sourceId}`) | Public | Filter (ID lookup) |
| `entityType` | Enum | Yes | Canonical entity type (`JOB`, `CANDIDATE`, `COMPANY`) | Public | Filter / Aggregation |
| `sourceId` | Long | Yes | Primary key in authoritative source service | Public | Filter |
| `companyId` | Long | No | Owning employer tenant ID (null for independent) | Tenant | Filter / Isolation |
| `schemaVersion` | Integer | Yes | Document structure version (baseline: 1) | Metadata | Filter (migration) |
| `title` | String | Yes | Primary human-readable display title | Public | Full-Text Search / Display |
| `content` | String | Yes | Aggregated text representation for relevance matching | Public | Full-Text Search Only |
| `visibility` | Enum | Yes | `PUBLIC`, `COMPANY_INTERNAL`, `PRIVATE`, `DELETED` | Security | Mandatory Security Filter |
| `sourceUpdatedAt` | DateTime | No | Timestamp of last modification in source database | Operational | Sort / Freshness Scoring |
| `indexedAt` | DateTime | Yes | Timestamp of document indexing into search engine | Operational | Sort / Ingestion Audit |
| `attributes` | Map | Yes | Domain-specific structured attributes | Domain-Vetted | Filter / Facet / Sort |

