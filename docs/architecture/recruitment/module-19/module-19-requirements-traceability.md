# Module 19 — Requirements Traceability Matrix

## 1. Overview

This matrix maps each architectural requirement of Module 19 to its concrete implementation artifacts, database schemas, API controllers, and automated tests.

---

## 2. Traceability Matrix

| Requirement ID | Requirement Description | Implementation Components | Database / Entity | Automated Test Method | Verification Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **REQ-19-01** | Secure Document Upload & Private Storage | `FileContentValidator`, `LocalFileSystemProfileDocumentStorageService` | `application_documents` | `shouldUploadValidPdf` | **VERIFIED** |
| **REQ-19-02** | File-Type & Content Validation (Size, Magic Bytes, HTML/XSS) | `FileContentValidator.validateAndRead` | N/A (Validation layer) | `shouldRejectOversizedFile`, `shouldRejectMismatchedMagicBytes`, `shouldRejectScriptInjectionInFile` | **VERIFIED** |
| **REQ-19-03** | Filename Normalization & Path Traversal Mitigation | `FileContentValidator`, `LocalFileSystemProfileDocumentStorageService.resolveAndValidate` | `storage_reference` | `shouldRejectPathTraversal` | **VERIFIED** |
| **REQ-19-04** | Document Metadata Management & SHA-256 Hashing | `ApplicationDocument`, `RecruitmentDocumentServiceImpl` | `application_documents` (`file_checksum`) | `shouldUploadValidPdf` | **VERIFIED** |
| **REQ-19-05** | Resume & CV Management & Versioning | `CandidateResumeService`, `UserDocument` | `user_documents` (`version`, `parent_document_id`) | Existing resume tests & `shouldAttachExistingCandidateDocumentSnapshot` | **VERIFIED** |
| **REQ-19-06** | Application Snapshot Preservation | `JobApplication.resumeDocumentId`, `ApplicationDocument.userDocumentId` | `job_applications`, `application_documents` | `shouldAttachExistingCandidateDocumentSnapshot` | **VERIFIED** |
| **REQ-19-07** | Recruitment Attachment Management | `ApplicationDocument`, `RecruitmentDocumentController` | `application_documents` (`document_category`) | `shouldAllowRecruiterToRetrieveApplicationDocuments` | **VERIFIED** |
| **REQ-19-08** | Controlled Evidence Verification (Not Auto-Verified) | `RecruitmentDocumentServiceImpl.verifyDocument`, `rejectDocument` | `verification_status`, `verified_by_user_id` | `newEvidenceMustBeUnverified`, `shouldVerifyEvidenceDocument`, `shouldRejectEvidenceDocument` | **VERIFIED** |
| **REQ-19-09** | Secure Document Listing, Download & Preview | `RecruitmentDocumentController`, `CandidateApplicationDocumentController` | Headers (`attachment`, `nosniff`, `sandbox`) | `shouldAllowCandidateToDownloadOwnDocument`, `shouldRejectDownloadingInactiveDocument` | **VERIFIED** |
| **REQ-19-10** | Multi-Tenant Scoping & IDOR Protections | `RecruitmentDocumentServiceImpl`, `CompanyAccessPolicyService` | `company_id`, `candidate_id` | `shouldBlockCrossTenantAccess`, `shouldBlockCandidateAccessingAnotherCandidateDoc` | **VERIFIED** |
| **REQ-19-11** | Safe Deactivation & Reference Protection | `RecruitmentDocumentServiceImpl.deactivateDocument` | `is_active` | `shouldDeactivateDocumentSafely` | **VERIFIED** |
| **REQ-19-12** | Recruiter & Candidate Frontend Integration | `recruitment-documents.api.js`, `application-details.api.js` | N/A (Frontend APIs) | API Contract & Code Verification | **VERIFIED** |
| **REQ-19-13** | Database Schema & Manual Migrations | `schema.sql`, `V93_1__recruitment_document_and_evidence_management.sql` | `application_documents` | Maven compile, schema inspection | **VERIFIED** |
| **REQ-19-14** | Zero AI Functionality | Deterministic validation & human review | N/A | Code inspection | **VERIFIED** |

