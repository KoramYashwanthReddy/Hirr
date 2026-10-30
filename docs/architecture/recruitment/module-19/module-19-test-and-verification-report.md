# Module 19 — Test and Verification Report

## 1. Scope & Objective

This report details the automated test suite, execution methodology, test cases, and verification results for Module 19.

---

## 2. Test Execution Summary

- **Primary Test Class**: `com.hyrrapp.modules.recruitment.RecruitmentDocumentAndEvidenceManagementTest`
- **Total Tests in Module 19 Suite**: 17
- **Failures**: 0
- **Errors**: 0
- **Skipped**: 0
- **Execution Time**: 2.68 seconds (Module 19 suite) / 39.12 seconds (combined regression)
- **Cumulative Regression Suite (Modules 13–19)**: 113 tests run, 0 failures, 0 errors, 100% passing.

---

## 3. Detailed Test Catalog

### 3.1 Upload Validation & File Security Tests (7 tests)
1. `shouldUploadValidPdf`: Verifies successful upload of valid PDF, magic-byte inspection (`%PDF-`), SHA-256 calculation, and initial `UNVERIFIED` state.
2. `shouldRejectOversizedFile`: Verifies that uploads exceeding 10MB throw `BadRequestException`.
3. `shouldRejectEmptyFile`: Verifies that empty files throw `BadRequestException`.
4. `shouldRejectPathTraversal`: Asserts `BadRequestException` when filename contains `../../etc/passwd`.
5. `shouldRejectUnsupportedExtension`: Asserts `BadRequestException` when uploading unsupported extensions (`.sh`, `.exe`).
6. `shouldRejectMismatchedMagicBytes`: Verifies rejection of renamed text files claiming to be `.pdf` without `%PDF-` header.
7. `shouldRejectScriptInjectionInFile`: Asserts rejection when file content contains `<script>alert('xss')</script>`.

### 3.2 Authorization and Multi-Tenant Isolation Tests (4 tests)
8. `shouldAllowRecruiterToRetrieveApplicationDocuments`: Asserts authorized recruiter can list documents for an application belonging to their company.
9. `shouldBlockCrossTenantAccess`: Asserts `UnauthorizedException` when recruiter attempts to retrieve documents for an application belonging to another company.
10. `shouldAllowCandidateToDownloadOwnDocument`: Asserts candidate can download their own application document bytes.
11. `shouldBlockCandidateAccessingAnotherCandidateDoc`: Asserts rejection when candidate attempts to access another user's document.

### 3.3 Resume Versioning & Application Snapshot Integrity Tests (2 tests)
12. `shouldAttachExistingCandidateDocumentSnapshot`: Asserts attaching an existing `UserDocument` preserves reference and binds to application `resumeDocumentId`.
13. `shouldDeactivateDocumentSafely`: Asserts deactivating a document sets `isActive = false` without deleting underlying physical files from storage.

### 3.4 Controlled Evidence Verification Workflow Tests (3 tests)
14. `newEvidenceMustBeUnverified`: Verifies that candidate-uploaded qualification certificates default to `UNVERIFIED`.
15. `shouldVerifyEvidenceDocument`: Asserts recruiter can verify evidence, setting status to `VERIFIED`, recording reviewer user ID, timestamp, and verification notes.
16. `shouldRejectEvidenceDocument`: Asserts recruiter can reject evidence with mandatory rejection reason.

### 3.5 Document Download & Inactive Protection Tests (1 test)
17. `shouldRejectDownloadingInactiveDocument`: Asserts `BadRequestException` when attempting to download an inactive or revoked document.

---

## 4. Verification Evidence

```
[INFO] Running Module 19 – Recruitment Document, Resume & Evidence Management Tests
[INFO] Running 1. Upload Validation & File Security Tests
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.244 s
[INFO] Running 4. Controlled Evidence Verification Workflow Tests
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.017 s
[INFO] Running 3. Resume Versioning & Application Snapshot Integrity Tests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s
[INFO] Running 5. Document Download & Inactive Protection Tests
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s
[INFO] Running 2. Authorization and Multi-Tenant Isolation Tests
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.017 s
[INFO] 
[INFO] Results:
[INFO] Tests run: 113, Failures: 0, Errors: 0, Skipped: 0
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

