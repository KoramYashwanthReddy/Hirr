# MODULE 10: DOCUMENT CONVERSION IMPLEMENTATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 10 — Recruitment Content and Document Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This document reviews the implementation of `RecruitmentDocumentSearchDocumentMapper`, which converts authoritative projection models (`RecruitmentDocumentSearchProjection`) into canonical search document envelopes (`SearchDocumentEnvelope`) adhering to Module 10 specifications.

---

## 2. Component Architecture

```
RecruitmentDocumentSearchProjection (JPA Entity / View)
         │
         ▼
RecruitmentDocumentSearchDocumentMapper
  ├── 1. Validates Non-Null Source and ID
  ├── 2. Generates Deterministic Document ID: document:{id}
  ├── 3. Compiles Full-Text Content Corpus (Title, Category, Filename, Summary)
  ├── 4. Resolves Lifecycle Visibility (PUBLIC, COMPANY_INTERNAL, DELETED)
  ├── 5. Applies Null-Safe Default Fallbacks
  └── 6. Populates Explicit Document Attributes
         │
         ▼
SearchDocumentEnvelope (Validated Canonical Document)
```

---

## 3. Core Implementation Highlights

### 1. Document Identity & Multi-Tenancy
```java
String docId = SearchDocumentId.of(SearchEntityType.DOCUMENT, doc.getId()).getValue();
```
* `sourceId` tracks the document ID (`doc.getId()`).
* `companyId` designates the owning employer for tenancy isolation.

### 2. Status-to-Visibility Resolution
```java
private SearchVisibility resolveVisibility(boolean active, boolean isPublic, String verificationStatus) {
    if (!active) {
        return SearchVisibility.DELETED;
    }
    if (isPublic && "VERIFIED".equals(verificationStatus)) {
        return SearchVisibility.PUBLIC;
    }
    return SearchVisibility.COMPANY_INTERNAL;
}
```

### 3. Null-Safe Default Handling
* **Title**: Defaults to `originalFilename` if title is blank; if both are absent, defaults to `"Untitled Document"`.
* **Category**: Defaults to `"OTHER"`.
* **Mime Type**: Defaults to `"application/octet-stream"`.
* **File Size**: Defaults to `0L`.
* **Verification Status**: Defaults to `"UNVERIFIED"`.
* **Active**: Defaults to `true`.
* **Public**: Defaults to `false`.

### 4. Self-Validation Invariant
Before returning the envelope, `RecruitmentDocumentSearchDocumentMapper` calls:
```java
envelope.validate();
```
Catching any malformed envelope at the mapper boundary before reaching the transmission pipeline.

