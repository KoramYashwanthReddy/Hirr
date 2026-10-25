# Module 42 — Jobs Service Verification & Test Execution Guide

## Overview
This document outlines the testing commands, test classes, safety rules, and verification evidence for **Module 42 — Jobs Service Extraction, Lifecycle & Data Ownership**.

---

## 1. Safety Invariants
1. **Never Connect to PostgreSQL Port 5432**: All automated tests run under the `test` profile using in-memory H2 with `MODE=PostgreSQL`.
2. **Zero Cross-Service Direct Database Joins**: Verified via `JobsServiceArchitectureTest.testZeroCrossServiceForeignKeys()`.
3. **Optimistic Locking**: Every mutation must verify the `@Version` field to prevent silent concurrent overwrites.

---

## 2. Test Execution Commands

### A. Run Jobs Service Tests Independently
```bash
.\mvnw.cmd test -f services/pom.xml -pl hyrrapp-jobs-service
```
**Outcome**: 15 tests run, 0 failures, 0 errors, BUILD SUCCESS.

### B. Run Full Microservices Reactor Suite
```bash
.\mvnw.cmd test -f services/pom.xml
```
**Outcome**: 15 modules, 332 tests run, 0 failures, 0 errors, BUILD SUCCESS.

### C. Run Monolith Regression Tests
```bash
.\mvnw.cmd test "-Dtest=JobManagementAndDynamicFormEngineIntegrationTest,Module41EnterpriseSecurityIntegrationTest"
```
**Outcome**: 37 tests run, 0 failures, 0 errors, BUILD SUCCESS.

---

## 3. Test Suites Inventory

### `com.hyrrapp.jobs.architecture.JobsServiceArchitectureTest`
- `testZeroPort5432Access`: Scans all source and config files to assert zero references to the standard PostgreSQL port.
- `testZeroCrossServiceForeignKeys`: Scans entity classes to assert zero cross-domain JPA foreign key annotations (`@ManyToOne`, `@OneToMany`, etc.).

### `com.hyrrapp.jobs.Module42JobsServiceIntegrationTest`
- `testZeroPortSafety`: Confirms clean isolated database context.
- `testCreateJobDraftSuccess`: Recruiter creates job in DRAFT; asserts version=0, status=DRAFT, audit event logged.
- `testCreateJobValidationFailure`: Validates rejection of blank title/description with HTTP 400.
- `testPublicDiscoveryIsolation`: Confirms only PUBLISHED and ACTIVE jobs appear in public searches; DRAFT/PAUSED jobs are masked.
- `testMultiTenantIsolationAndAntiIDOR`: Cross-tenant access between Company 100 and Company 200 is blocked with HTTP 403.
- `testSuperAdminCrossCompanyAccess`: Super Administrator can inspect cross-company job resources.
- `testOptimisticLockingConcurrencyConflict`: Conflicting update version triggers HTTP 409 Conflict.
- `testFullValidJobLifecycleTransitions`: Sequential transitions `DRAFT -> PUBLISHED -> PAUSED -> ACTIVE -> CLOSED -> ARCHIVED`.
- `testInvalidLifecycleRejections`: Direct `DRAFT -> CLOSED` and `ARCHIVED -> PUBLISHED` are rejected with HTTP 400.
- `testCompanyJobStatistics`: Breakdown of total, active, draft, closed, and archived counts.
- `testApplicationsServiceEligibilityContract`: Machine contract verifies eligibility criteria for candidate application submissions.
- `testMachineIncrementAndBillingCount`: Machine contract increments application counts and queries active job quotas for billing.
- `testInternalAccessRejectedWithoutServiceKey`: Unauthenticated access to `/internal/**` returns HTTP 403.
