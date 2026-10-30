# Module 15 — Application Search, Filtering, and Pagination

## 1. Overview

Efficient application discovery is a cornerstone of an enterprise ATS. Module 15 implements robust backend search, multi-attribute filtering, deterministic sorting, and safe pagination using Spring Data JPA Specifications and composite PostgreSQL indexes.

---

## 2. Search Specification Architecture

Dynamic filtering is implemented in `com.hyrrapp.modules.application.specification.AtsApplicationSpecification`.

### 2.1 Keyword Search Predicate
When a search term is provided, the query evaluates an `OR` condition across multiple columns:
```java
cb.or(
    cb.like(cb.lower(root.get("candidateNameSnapshot")), "%" + term + "%"),
    cb.like(cb.lower(root.get("candidateEmailSnapshot")), "%" + term + "%"),
    cb.like(cb.lower(root.get("jobTitle")), "%" + term + "%"),
    cb.equal(root.get("id"), parsedNumericId) // If term is numeric or HIR-####
)
```

### 2.2 Multi-Attribute Filters
- **Tenant Scope**: `root.get("companyId").equal(companyId)` (always applied as an mandatory root predicate).
- **Job ID**: `root.get("jobId").equal(criteria.getJobId())`.
- **Canonical Status**: `root.get("status").equal(criteria.getStatus())`.
- **Assignment**:
  - `unassignedOnly == true`: `root.get("assignedRecruiterId").isNull()`
  - `assignedRecruiterId != null`: `root.get("assignedRecruiterId").equal(id)`
- **Date Ranges**:
  - Submission range: `root.get("createdAt") BETWEEN fromDate AND toDate`
  - Activity range: `root.get("updatedAt") BETWEEN updatedFromDate AND updatedToDate`

---

## 3. Sorting & Deterministic Pagination

### 3.1 Allowed Sort Fields
To prevent SQL injection and invalid column references, sorting is restricted to a strictly validated whitelist:
- `createdAt` (default)
- `updatedAt`
- `appliedDate`
- `status`
- `jobTitle`
- `candidateNameSnapshot`

### 3.2 Secondary Deterministic Sort
To prevent records from shifting between pages when timestamp values are identical, `AtsServiceImpl` enforces a secondary sort on primary key `id DESC`:
```java
Sort.by(direction, sortProperty).and(Sort.by(Sort.Direction.DESC, "id"))
```

### 3.3 Bounded Page Sizes
- Default page size: `20`
- Minimum page size: `1`
- Maximum page size: `100` (requests requesting > 100 are capped to 100).
- Negative page indexes default to `0`.

