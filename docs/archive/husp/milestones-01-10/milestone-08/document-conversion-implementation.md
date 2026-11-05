# MODULE 08: DOCUMENT CONVERSION IMPLEMENTATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 08 — Jobs and Job Requisition Search Index  
**Date**: November 2026  

---

## 1. Mapper Architecture

The job document conversion pipeline is anchored by `JobSearchDocumentMapper` implementing `SearchDocumentMapper<JobSearchProjection>`.

### Class Responsibility
* **Authoritative Source**: `JobSearchProjection` (read replica from PostgreSQL `search_job_projections`).
* **Target Output**: Canonical `SearchDocumentEnvelope` typed as `SearchEntityType.JOB`.
* **Deterministic ID**: Formatted as `job:{id}` via `SearchDocumentId`.

---

## 2. Transformation & Normalization Rules

### A. Skill Tokenization & Deduplication
Raw skill strings (e.g. `"AWS, Zero Trust, OpenSearch; Kubernetes, AWS"`) undergo deterministic normalization:
1. Split by regex delimiter `[,;]+`
2. Individual tokens trimmed of leading/trailing whitespace
3. Empty tokens discarded
4. Deduplicated while preserving sequence order
5. Emitted as:
   - `attributes.skills`: Normalized List of tokens (`["AWS", "Zero Trust", "OpenSearch", "Kubernetes"]`) for keyword aggregation.
   - `attributes.skillsText`: Space-delimited string (`"AWS Zero Trust OpenSearch Kubernetes"`) for full-text BM25 matching.

### B. Title and Content Aggregation
* **Title**: `title` trimmed, defaulting to `"Untitled Position"` if absent or blank.
* **Content Aggregation**: Concatenates job title, company name, location, department, normalized skills, and full description into a unified searchable text corpus.

### C. Lifecycle-to-Visibility Mapping
```java
private SearchVisibility resolveVisibility(String status) {
    return switch (status) {
        case "ACTIVE", "PUBLISHED" -> SearchVisibility.PUBLIC;
        case "DRAFT", "PENDING_APPROVAL", "PAUSED", "CLOSED", "EXPIRED" -> SearchVisibility.COMPANY_INTERNAL;
        case "ARCHIVED", "DELETED", "WITHDRAWN" -> SearchVisibility.DELETED;
        default -> SearchVisibility.COMPANY_INTERNAL;
    };
}
```

### D. Safe Null Handling
Optional job properties (`location`, `workMode`, `employmentType`, `experienceLevel`, `department`, `salaryMin`, `salaryMax`) default safely without throwing `NullPointerException`. Defaults applied include `currency = "INR"`, `easyApply = false`, and `applicantCount = 0`.

