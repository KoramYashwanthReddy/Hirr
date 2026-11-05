# Module 65 — Canonical Filter Metadata Registry

## 1. Registry Invariants & Governance
The `DynamicFilterMetadataRegistry` serves as the authoritative, server-governed source of truth for all filterable attributes across HirrApp's search domains.

## 2. Supported Domain Specifications

### A. JOB Domain
| Field | Value Type | Supported Operators | Multi-Select | Privileged |
| :--- | :--- | :--- | :--- | :--- |
| `title` | TEXT | EQUALS, CONTAINS, STARTS_WITH, EXACT_PHRASE | No | No |
| `skills` | MULTI_VALUE | CONTAINS_ALL, CONTAINS_ANY, EXCLUDES, EQUALS | Yes | No |
| `experience` | NUMERIC | EQUALS, GREATER_THAN_OR_EQUAL, LESS_THAN_OR_EQUAL, BETWEEN | No | No |
| `experienceMin` | NUMERIC | EQUALS, GREATER_THAN_OR_EQUAL, LESS_THAN_OR_EQUAL | No | No |
| `location` | LOCATION | EQUALS, CONTAINS, STARTS_WITH, WITHIN | No | No |
| `workMode` | ENUM | EQUALS, CONTAINS_ANY, EXCLUDES | Yes | No |
| `employmentType` | ENUM | EQUALS, CONTAINS_ANY, EXCLUDES | Yes | No |
| `experienceLevel`| ENUM | EQUALS, CONTAINS_ANY, EXCLUDES | Yes | No |
| `company` | TEXT | EQUALS, CONTAINS, STARTS_WITH | No | No |
| `department` | TEXT | EQUALS, CONTAINS, STARTS_WITH | No | No |
| `salaryMin` | NUMERIC | EQUALS, GREATER_THAN_OR_EQUAL, BETWEEN | No | **Yes (Recruiter/Admin)** |
| `salaryMax` | NUMERIC | EQUALS, LESS_THAN_OR_EQUAL, BETWEEN | No | **Yes (Recruiter/Admin)** |
| `postedDate` | DATE | EQUALS, AFTER, BEFORE, BETWEEN, >=, <= | No | No |
| `easyApply` | BOOLEAN | EQUALS, IS_TRUE, IS_FALSE | No | No |
| `status` | ENUM | EQUALS, CONTAINS_ANY | Yes | No |

### B. CANDIDATE Domain
| Field | Value Type | Supported Operators | Privileged |
| :--- | :--- | :--- | :--- |
| `skills` | MULTI_VALUE | CONTAINS_ALL, CONTAINS_ANY, EXCLUDES, EQUALS | No |
| `experience` | NUMERIC | EQUALS, >=, <=, BETWEEN | No |
| `location` | LOCATION | EQUALS, CONTAINS, STARTS_WITH | No |
| `headline` | TEXT | CONTAINS, STARTS_WITH | No |
| `noticePeriod` | NUMERIC | <=, EQUALS | **Yes (Recruiter/Admin)** |
| `salaryExpectation` | NUMERIC | <=, BETWEEN | **Yes (Recruiter/Admin)** |
| `candidateStatus` | ENUM | EQUALS, CONTAINS_ANY | **Yes (Recruiter/Admin)** |

### C. COMPANY Domain
| Field | Value Type | Supported Operators | Privileged |
| :--- | :--- | :--- | :--- |
| `name` | TEXT | EQUALS, CONTAINS, STARTS_WITH | No |
| `industry` | TEXT | EQUALS, CONTAINS_ANY | No |
| `location` | LOCATION | EQUALS, CONTAINS | No |
| `sizeRange` | ENUM | EQUALS, CONTAINS_ANY | No |
| `verified` | BOOLEAN | EQUALS | No |
| `activeJobsCount` | NUMERIC | >=, EQUALS | No |

### D. DOCUMENT Domain
| Field | Value Type | Supported Operators | Privileged |
| :--- | :--- | :--- | :--- |
| `title` | TEXT | EQUALS, CONTAINS, STARTS_WITH | No |
| `documentCategory` | ENUM | EQUALS, CONTAINS_ANY | No |
| `createdAt` | DATE | >=, <=, BETWEEN | No |

