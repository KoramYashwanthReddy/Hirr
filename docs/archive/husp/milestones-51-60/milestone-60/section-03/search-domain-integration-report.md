# Search Domain Integration Report

## 1. Domain Coverage
HUSP integrates 5 canonical search domains across recruitment workflows:
1. **Job Requisitions (`JOB`)**: Active and archived job postings, compensation, locations, skills, departments.
2. **Candidate Profiles (`CANDIDATE`)**: Candidate resumes, skills, titles, experience, education.
3. **Companies (`COMPANY`)**: Employer profiles, industries, sizes, headquarters, verified badges.
4. **Recruitment Documents (`DOCUMENT`)**: Interview notes, evaluation forms, offer letters, resumes.
5. **Universal Search (`UNIVERSAL`)**: Blended, multi-domain search across authorized entities.

## 2. Domain Access & Field Exposure Matrix
| Domain | Public Access | Candidate Access | Recruiter Access | Admin Access | Sensitive Fields Protected |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **JOB** | Allowed | Allowed | Allowed | Allowed | Internal recruiter notes, unapproved salary bands |
| **CANDIDATE** | Denied (401) | Denied (403) | Allowed | Allowed | Personal emails & phone numbers (redacted for non-recruiters) |
| **COMPANY** | Allowed | Allowed | Allowed | Allowed | Billing details, subscription tier |
| **DOCUMENT** | Denied (401) | Denied (403) | Tenant-only | Allowed | Cross-company documents strictly isolated |
| **UNIVERSAL** | Public entities | Public entities | All authorized | All entities | Blended query planner applies entity-level security filters |

## 3. Cross-Domain Blending & Deduplication
* In Universal Search, results are blended using normalized relevance scores.
* Deterministic tie-breaking (recency + primary key) prevents ordering jitter across pages.
* Duplicate representations of entities across multiple matches are consolidated.

## 4. Domain Integration Verdict
* **Status**: **PASS**
* All 5 search domains are fully integrated, role-authorized, and protected against cross-domain data leakage.

