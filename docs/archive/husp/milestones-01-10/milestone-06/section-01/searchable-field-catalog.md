# MODULE 06: SEARCHABLE FIELD CATALOG

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 06 — Canonical Search Document Model and Entity Registry  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Job Requisition Field Catalog (`entityType = JOB`)

| Field Name | Search Capability | Filter Capability | Sort Capability | Display Safe | Data Type |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `title` | Full-Text (Boost 3.0) | No | No | Yes | String |
| `companyName` | Full-Text (Boost 2.0) | Yes (Exact) | No | Yes | String |
| `description` | Full-Text (Boost 1.0) | No | No | Yes (Snippet) | Text |
| `skills` | Full-Text (Boost 2.5) | Yes (Multi-Match) | No | Yes | String (Comma) |
| `location` | Full-Text (Boost 1.5) | Yes (Exact/Prefix) | No | Yes | String |
| `workMode` | No | Yes (Exact) | No | Yes | Enum |
| `employmentType` | No | Yes (Exact) | No | Yes | Enum |
| `experienceLevel`| No | Yes (Exact) | No | Yes | Enum |
| `salaryMin` | No | Yes (Range) | Yes (Asc) | Yes | Integer |
| `salaryMax` | No | Yes (Range) | Yes (Desc) | Yes | Integer |
| `currency` | No | Yes (Exact) | No | Yes | String |
| `postedAt` | No | Yes (Date Range) | Yes (Desc) | Yes | DateTime |
| `applicantCount` | No | Yes (Range) | Yes (Desc) | Yes | Integer |

---

## 2. Candidate Profile Field Catalog (`entityType = CANDIDATE`)

| Field Name | Search Capability | Filter Capability | Sort Capability | Display Safe | Data Type |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `fullName` | Full-Text (Boost 3.0) | No | No | Role-Gated | String |
| `headline` | Full-Text (Boost 2.0) | No | No | Yes | String |
| `skills` | Full-Text (Boost 2.5) | Yes (Multi-Match) | No | Yes | String (Comma) |
| `location` | Full-Text (Boost 1.5) | Yes (Exact) | No | Yes | String |
| `currentCompany` | Full-Text (Boost 1.0) | Yes (Exact) | No | Yes | String |
| `experienceYears`| No | Yes (Range) | Yes (Desc) | Yes | Integer |
| `avatarUrl` | No | No | No | Yes | String (URL) |
| `publicProfile` | No | Mandatory Filter | No | Internal | Boolean |
| `searchable` | No | Mandatory Filter | No | Internal | Boolean |

---

## 3. Company Field Catalog (`entityType = COMPANY`)

| Field Name | Search Capability | Filter Capability | Sort Capability | Display Safe | Data Type |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `name` | Full-Text (Boost 3.0) | Yes (Prefix) | Yes (Alphabetical) | Yes | String |
| `industry` | Full-Text (Boost 1.5) | Yes (Exact) | No | Yes | String |
| `location` | Full-Text (Boost 1.5) | Yes (Exact) | No | Yes | String |
| `description` | Full-Text (Boost 1.0) | No | No | Yes (Snippet) | Text |
| `sizeRange` | No | Yes (Exact) | No | Yes | String |
| `activeJobsCount`| No | Yes (Range) | Yes (Desc) | Yes | Integer |
| `verified` | No | Mandatory Filter | No | Yes (Badge) | Boolean |

