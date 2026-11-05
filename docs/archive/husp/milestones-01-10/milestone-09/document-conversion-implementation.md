# MODULE 09: DOCUMENT CONVERSION IMPLEMENTATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 09 — Company and Organization Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This document reviews the implementation of `CompanySearchDocumentMapper`, which transforms authoritative projection models (`CompanySearchProjection`) into canonical search document envelopes (`SearchDocumentEnvelope`) adhering to Module 09 specifications.

---

## 2. Component Architecture

```
CompanySearchProjection (JPA Entity / Materialized View)
         │
         ▼
CompanySearchDocumentMapper
  ├── 1. Validates Non-Null Source and ID
  ├── 2. Generates Deterministic Document ID: company:{id}
  ├── 3. Compiles Full-Text Corpus (Name, Industry, Location, Description)
  ├── 4. Resolves Lifecycle Visibility (PUBLIC, COMPANY_INTERNAL, DELETED)
  ├── 5. Applies Null-Safe Default Fallbacks
  └── 6. Populates Explicit Document Attributes
         │
         ▼
SearchDocumentEnvelope (Validated Canonical Document)
```

---

## 3. Core Implementation Highlights

### 1. Document Identity & Tenant Scoping
```java
String docId = SearchDocumentId.of(SearchEntityType.COMPANY, company.getId()).getValue();
```
* `sourceId` and `companyId` are set to `company.getId()`.

### 2. Status-to-Visibility Resolution
```java
private SearchVisibility resolveVisibility(String status, boolean verified) {
    if ("DELETED".equals(status) || "ARCHIVED".equals(status)) {
        return SearchVisibility.DELETED;
    }
    if (verified && "ACTIVE".equals(status)) {
        return SearchVisibility.PUBLIC;
    }
    return SearchVisibility.COMPANY_INTERNAL;
}
```

### 3. Null-Safe Default Handling
* **Company Title**: If null or blank, defaults safely to `"Unnamed Organization"`.
* **Attributes**: Null values for `industry`, `location`, `website`, `sizeRange`, and `logoUrl` default to empty strings `""` to satisfy strict typing without throwing null errors.
* **Active Jobs Count**: Defaults to `0`.
* **Verified**: Defaults to `false` if null.
* **Status**: Defaults to `"ACTIVE"` if null.

### 4. Self-Validation Invariant
Before returning the envelope, `CompanySearchDocumentMapper` calls:
```java
envelope.validate();
```
This guarantees that any malformed envelope is caught at the mapper boundary before reaching the transmission pipeline.

