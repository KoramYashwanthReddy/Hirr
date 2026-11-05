# Module 22 — Filter Field and Operator Registry

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 22 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Approved Filter Registry (`SearchFilterFieldRegistry`)

| Public Filter Key | Applicable Entities | OpenSearch Field | Value Type | Allowed Operators | Enum / Bounds Constraints |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `workMode` | `JOB` | `attributes.workMode` | `KEYWORD_ENUM` | `EQ`, `IN` | `REMOTE`, `HYBRID`, `ON_SITE` |
| `employmentType` | `JOB` | `attributes.employmentType` | `KEYWORD_ENUM` | `EQ`, `IN` | `FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP` |
| `experienceLevel` | `JOB` | `attributes.experienceLevel` | `KEYWORD_ENUM` | `EQ`, `IN` | `ENTRY`, `MID`, `MID_LEVEL`, `SENIOR`, `LEAD`, `EXECUTIVE` |
| `location` | `JOB`, `COMPANY`, `CANDIDATE` | `attributes.location` | `STRING` | `EQ`, `IN` | `1..150` chars, no DSL braces |
| `department` | `JOB` | `attributes.department` | `STRING` | `EQ`, `IN` | `1..150` chars, no DSL braces |
| `skills` | `JOB`, `CANDIDATE` | `attributes.skills` | `STRING` | `EQ`, `IN` | `1..150` chars, no DSL braces |
| `company` | `JOB` | `attributes.companyName` | `STRING` | `EQ`, `IN` | `1..150` chars, no DSL braces |
| `companyId` | `JOB`, `DOCUMENT` | `companyId` | `LONG_ID` | `EQ`, `IN` | Positive integer (`> 0`), tenant-checked for `DOCUMENT` |
| `salaryMin` | `JOB` | `attributes.salaryMax` | `INTEGER` | `EQ`, `GTE`, `LTE` | `0..100,000,000`, `salaryMin <= salaryMax` |
| `salaryMax` | `JOB` | `attributes.salaryMin` | `INTEGER` | `EQ`, `GTE`, `LTE` | `0..100,000,000`, `salaryMin <= salaryMax` |
| `easyApply` | `JOB` | `attributes.easyApply` | `BOOLEAN` | `EQ` | `true` / `false` |
| `status` | `JOB`, `COMPANY` | `attributes.status` | `KEYWORD_ENUM` | `EQ` | `ACTIVE` (cannot override active-only visibility) |
| `industry` | `COMPANY` | `attributes.industry` | `STRING` | `EQ`, `IN` | `1..150` chars |
| `sizeRange` | `COMPANY` | `attributes.sizeRange` | `STRING` | `EQ`, `IN` | `1..150` chars |
| `verified` | `COMPANY` | `attributes.verified` | `BOOLEAN` | `EQ` | `true` / `false` |
| `experienceYears` | `CANDIDATE` | `attributes.experienceYears` | `INTEGER` | `EQ`, `GTE`, `LTE` | `0..100,000,000` |
| `publicProfile` | `CANDIDATE` | `attributes.publicProfile` | `BOOLEAN` | `EQ` | `true` / `false` |
| `searchable` | `CANDIDATE` | `attributes.searchable` | `BOOLEAN` | `EQ` | `true` / `false` |
| `documentCategory` | `DOCUMENT` | `attributes.documentCategory` | `STRING` | `EQ`, `IN` | `1..150` chars |
| `verificationStatus` | `DOCUMENT` | `attributes.verificationStatus` | `STRING` | `EQ`, `IN` | `1..150` chars |
| `mimeType` | `DOCUMENT` | `attributes.mimeType` | `STRING` | `EQ`, `IN` | `1..150` chars |
| `candidateId` | `DOCUMENT` | `attributes.candidateId` | `LONG_ID` | `EQ`, `IN` | Positive integer (`> 0`) |
| `applicationId` | `DOCUMENT` | `attributes.applicationId` | `LONG_ID` | `EQ`, `IN` | Positive integer (`> 0`) |
| `isActive` | `DOCUMENT` | `attributes.isActive` | `BOOLEAN` | `EQ` | `true` / `false` |

