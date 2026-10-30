# Module 15 — Requirements Traceability Matrix

## 1. Overview

This document maps all business and architectural requirements for Module 15 (Applicant Tracking System & Recruitment Pipeline Management) to concrete repository classes, methods, and verification test cases.

---

## 2. Traceability Matrix

| Req ID | Requirement Description | Implementation Component & Class | Specific Method / Property | Verification Test Case |
| :--- | :--- | :--- | :--- | :--- |
| **R15-01** | Reuse Canonical Application Record | `JobApplication.java` & `JobApplicationRepository.java` | Standard entity fields (`status`, `companyId`, `jobId`, `assignedRecruiterId`) | `testSearchApplicationsSuccess` |
| **R15-02** | Multi-Attribute ATS Search & Filter | `AtsApplicationSpecification.java` & `AtsServiceImpl.java` | `searchApplications(AtsApplicationSearchCriteria, userEmail)` | `testSearchApplicationsSuccess` |
| **R15-03** | Stable Sorting and Pagination | `AtsServiceImpl.java` | `buildPageable(...)`, sort whitelist, secondary sort `id DESC` | `testSearchApplicationsSuccess` |
| **R15-04** | Authoritative Lifecycle Delegation | `RecruitmentPipelineServiceImpl.java` & `AtsServiceImpl.java` | `applicationLifecycleEngine.executeTransition(...)` | `testExecuteBulkStatusTransitionPartialSuccess` |
| **R15-05** | Recruiter Assignment & Unassignment | `AtsServiceImpl.java` & `RecruitmentPipelineServiceImpl.java` | `assignRecruiter(...)`, `unassignRecruiter(...)` | `testAssignRecruiterSuccess`, `testUnassignRecruiterSuccess` |
| **R15-06** | Bulk Status Transitions | `AtsServiceImpl.java` | `executeBulkStatusTransition(...)` | `testExecuteBulkStatusTransitionPartialSuccess` |
| **R15-07** | Bulk Recruiter Assignment | `AtsServiceImpl.java` | `executeBulkRecruiterAssignment(...)` | `testBulkRecruiterAssignment` |
| **R15-08** | Real-Time Operational Metrics | `AtsServiceImpl.java` & `JobApplicationRepository.java` | `getPipelineMetrics(...)` | `testGetPipelineMetricsCompanyWide` |
| **R15-09** | Multi-Tenant Isolation & IDOR Guards | `ApplicationRecruiterAuthorization.java` & `AtsServiceImpl.java` | `authorizeCompany(...)`, `authorizeApplication(...)` | `testSearchApplicationsUnauthorizedCompanyFails` |
| **R15-10** | Recruiter ATS Workspace UI | `applications.html`, `applications.js`, `applications.api.js` | Status tabs, debounced search, bulk actions toolbar, metrics bar | Manual verification & API integration |
| **R15-11** | Zero Destructive DDL / DB Preservation | PostgreSQL port 5432 & schema migrations | Non-destructive derived JPA queries | Build success & test runs |

