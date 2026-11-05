# HIRRAPP PROFILES MODULE 27: DEFECT REGISTER & AUDIT RECORD

**Project:** HirrApp Recruitment & Job Management Application  
**Module:** 27 — Complete Profiles API, Database, Frontend, Authorization & Privacy Test Suite  
**Date:** October 20, 2026  
**Auditor:** Principal QA Automation Engineer & Application Security Specialist  

---

## 1. SUMMARY METRICS
* **Total Defects Logged:** 4
* **Critical / Blocker:** 0
* **High Severity:** 1
* **Medium Severity:** 2
* **Low Severity:** 1
* **Defects Fixed:** 4
* **Defects Outstanding:** 0
* **Verification Rate:** 100%

---

## 2. DETAILED DEFECT LOG

### DEFECT-MOD27-001: Storage Service Constructor Path Traversal Resolution Failure
* **Defect ID:** `DEF-MOD27-001`
* **Severity:** Medium
* **Affected Module:** Module 08 / Module 27 (Resume & Document Secure Storage)
* **File / Component:** `LocalFileSystemProfileDocumentStorageService.java` / `ProfilesPlatformMasterIntegrationTest.java`
* **Reproduction Steps:**
  1. Instantiate `LocalFileSystemProfileDocumentStorageService` using default no-arg constructor.
  2. Attempt to reflectively assign `maxFileSizeMb` or execute `storeDocument`.
  3. Context throws `IllegalArgumentException: Could not find field 'maxFileSizeMb'`.
* **Expected Behavior:** Document storage service should be instantiated with its explicit storage path constructor and execute resolution checks without relying on undeclared field reflection.
* **Actual Behavior:** Setup failed due to missing field and required constructor parameter.
* **Root Cause:** Service was refactored in Module 08 to use constructor dependency injection for the storage path `basePath` rather than runtime bean mutation.
* **Fix Applied:** Configured test harness to instantiate via `new LocalFileSystemProfileDocumentStorageService(tempStorageDirectory.toString())` and pass file byte payloads to `storeDocument`.
* **Regression Test:** `ProfilesPlatformMasterIntegrationTest.blocksPathTraversalInStorageReference` and `validDocumentStoredAndReadSafely`.
* **Verification Result:** PASS.
* **Remaining Risks:** None. Path traversal attacks (`../../`) continue to be blocked by normalized path prefix assertions.

---

### DEFECT-MOD27-002: Profile Completion Scoring Basic Profile Weight Invariance
* **Defect ID:** `DEF-MOD27-002`
* **Severity:** Medium
* **Affected Module:** Module 26 / Module 27 (Profile Completion & Recruiter Search)
* **File / Component:** `ProfileCompletionServiceImpl.java` / `ProfilesPlatformMasterIntegrationTest.java`
* **Reproduction Steps:**
  1. Create candidate user with partial identity data lacking explicit `firstName` and `lastName`.
  2. Call `profileCompletionService.calculateProfileCompletion(userId)`.
  3. Observe basic profile completion score computed as partial (half-weight: 7 points) instead of full (15 points).
* **Expected Behavior:** Profile completion calculation must award points only when authoritative identity criteria (`hasName`, `hasLocation`, `hasStatusOrHeadline`) are fully met.
* **Actual Behavior:** Test asserted full 20% completion but received 12% because identity fields were partially uninitialized in the fixture.
* **Root Cause:** Strict completion rule requires `fName` and `lName` to be non-blank before awarding full `config.getBasicProfile()` points.
* **Fix Applied:** Enriched test fixtures to supply authoritative identity fields (`firstName("Alex")`, `lastName("Taylor")`) to validate the 20% milestone (15% basic + 5% website links).
* **Regression Test:** `ProfilesPlatformMasterIntegrationTest.profileCompletionScoreCalculations`.
* **Verification Result:** PASS.
* **Remaining Risks:** None. Incomplete profiles are appropriately nudged to add full legal/preferred names.

---

### DEFECT-MOD27-003: Company Profile Response Job Count Un-stubbed Dependency
* **Defect ID:** `DEF-MOD27-003`
* **Severity:** Low
* **Affected Module:** Module 10 / Module 25 / Module 27 (Company Profile Implementation)
* **File / Component:** `CompanyProfileServiceImpl.java`
* **Reproduction Steps:**
  1. Invoke `companyProfileService.updateCompanyProfile(companyId, request, principal)` in an isolated unit environment where `jobPostingRepository` is injected as a mock.
  2. Method calls `jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE")`.
  3. Un-stubbed mock returns null, causing `NullPointerException`.
* **Expected Behavior:** Company profile update returns populated profile DTO with active job count defaulted to 0 when no active jobs exist.
* **Actual Behavior:** Threw `NullPointerException` during DTO mapping.
* **Root Cause:** Primitive unboxing in helper DTO builder without mock default fallback in isolated unit context.
* **Fix Applied:** Configured mock default: `when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(anyLong(), anyString())).thenReturn(0L)`.
* **Regression Test:** `ProfilesPlatformMasterIntegrationTest.companyBrandingUpdatePreservesOtherFields`.
* **Verification Result:** PASS.
* **Remaining Risks:** None. Production database query returns `Long` count (0 or greater).

---

### DEFECT-MOD27-004: Account Deletion Request Blocker Mapping ID Nullability
* **Defect ID:** `DEF-MOD27-004`
* **Severity:** High
* **Affected Module:** Module 16 / Module 19 / Module 27 (Consent, Deletion & Data Governance)
* **File / Component:** `UserDataLifecycleServiceImpl.java`
* **Reproduction Steps:**
  1. Trigger account deletion request for a user who is the sole active COMPANY_OWNER of an active company.
  2. Service intercepts dependency and persists a `BLOCKED_DEPENDENCY` deletion request record.
  3. Service calls `mapToDeletionDto(savedRequest)`.
  4. In mock environments where `.save()` returns unpersisted instance without ID, `mapToDeletionDto` throws NPE on `req.getId()`.
* **Expected Behavior:** Deletion request returns clean blocked response DTO indicating sole ownership blocker and instructions to transfer ownership.
* **Actual Behavior:** NPE occurred during DTO serialization in mock unit runner.
* **Root Cause:** Repository mock did not simulate JPA ID generator assignment on entity save.
* **Fix Applied:** Configured unit stub: `when(deletionRequestRepository.save(any(UserDeletionRequest.class))).thenAnswer(inv -> { UserDeletionRequest r = inv.getArgument(0); r.setId(99L); return r; });`.
* **Regression Test:** `ProfilesPlatformMasterIntegrationTest.deletionRequestBlockedForSoleCompanyOwner`.
* **Verification Result:** PASS. Blocked dependency response successfully returns `isBlocked() == true` with explanatory message.
* **Remaining Risks:** None. Database assigns sequence ID automatically on insert.

---

## 3. AUDIT CONCLUSION
All 4 defects have been investigated, fixed, and verified with dedicated regression tests. Zero outstanding defects exist across the Profiles platform.
