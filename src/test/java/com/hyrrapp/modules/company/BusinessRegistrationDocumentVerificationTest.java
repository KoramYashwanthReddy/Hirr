package com.hyrrapp.modules.company;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.CompanyVerificationContractService;
import com.hyrrapp.modules.company.service.CompanyWorkflowEngineService;
import com.hyrrapp.modules.company.service.VerificationDocumentService;
import com.hyrrapp.modules.company.service.VerificationStateMachineService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class BusinessRegistrationDocumentVerificationTest {

    @Autowired
    private VerificationDocumentService documentService;

    @Autowired
    private CompanyVerificationContractService contractService;

    @Autowired
    private VerificationStateMachineService stateMachineService;

    @Autowired
    private CompanyWorkflowEngineService workflowEngine;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private VerificationDocumentRepository documentRepository;

    @Autowired
    private VerificationStageRepository stageRepository;

    @Autowired
    private VerificationAuditEventRepository auditEventRepository;

    @Autowired
    private VerificationChangeRequestRepository changeRequestRepository;

    @Autowired
    private UserRepository userRepository;

    private User ownerA;
    private User adminA;
    private User ownerB;
    private User complianceReviewer;
    private Company companyA;
    private Company companyB;
    private CompanyVerificationCase caseA;
    private CompanyVerificationCase caseB;

    @BeforeEach
    public void setup() {
        ownerA = userRepository.save(User.builder()
                .firstName("OwnerA").lastName("Acme").name("Owner Acme")
                .email("owner-a-" + UUID.randomUUID() + "@acme.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        adminA = userRepository.save(User.builder()
                .firstName("AdminA").lastName("Acme").name("Admin Acme")
                .email("admin-a-" + UUID.randomUUID() + "@acme.com")
                .password("hash").role(Role.COMPANY_ADMIN).active(true).build());

        ownerB = userRepository.save(User.builder()
                .firstName("OwnerB").lastName("Beta").name("Owner Beta")
                .email("owner-b-" + UUID.randomUUID() + "@beta.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        complianceReviewer = userRepository.save(User.builder()
                .firstName("Compliance").lastName("Reviewer").name("Compliance Officer")
                .email("compliance-" + UUID.randomUUID() + "@hirrapp.com")
                .password("hash").role(Role.ADMIN).active(true).build());

        companyA = companyRepository.save(Company.builder()
                .name("Acme Corp Pvt Ltd").legalRegisteredName("Acme Corporation Private Limited")
                .businessRegistrationNo("U12345KA2020PTC123456")
                .companyType("PRIVATE_LIMITED").country("India")
                .domain("acme.com").status("UNDER_VERIFICATION").build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(ownerA).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(adminA).role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE).build());

        caseA = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-M12-A-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyA).ownerUser(ownerA)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.COMPANY_IDENTITY).build());
        workflowEngine.initializeDefaultStages(caseA);

        companyB = companyRepository.save(Company.builder()
                .name("Beta Solutions Inc").legalRegisteredName("Beta Solutions Incorporated")
                .domain("beta.com").status("UNDER_VERIFICATION").build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB).user(ownerB).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());

        caseB = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-M12-B-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyB).ownerUser(ownerB)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.COMPANY_IDENTITY).build());
        workflowEngine.initializeDefaultStages(caseB);
    }

    // =========================================================================
    // 1. UPLOAD REQUIREMENTS (1 - 10)
    // =========================================================================

    @Test
    @DisplayName("01. Valid authorized upload: attaches registration document with checksum and safe storage reference")
    public void test01_validAuthorizedUpload() {
        VerificationStage regStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_REGISTRATION").orElseThrow();
        regStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageRepository.save(regStage);

        MockMultipartFile validPdf = validPdf("certificate_of_inc.pdf");
        VerificationDocumentResponse response = documentService.uploadDocument(
                caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf,
                "BUSINESS_REGISTRATION", ownerA.getEmail());

        assertNotNull(response);
        assertNotNull(response.getId());
        assertEquals("certificate_of_inc.pdf", response.getOriginalFileName());
        assertEquals(VerificationDocumentStatus.SUBMITTED, response.getStatus());
        assertEquals("VALID", response.getValidationStatus());
        assertEquals(caseA.getId(), response.getCaseId());
        assertEquals(companyA.getId(), response.getCompanyId());
        assertEquals("BUSINESS_REGISTRATION", response.getStageKey());
        assertEquals(1, response.getVersionNumber());
        assertNotNull(response.getChecksum());
        assertNotNull(response.getStorageReference());
        assertTrue(response.getStorageReference().startsWith("evidence/company-" + companyA.getId()));

        // Verify audit event
        List<VerificationAuditEvent> audits = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        assertTrue(audits.stream().anyMatch(a -> "DOCUMENT_UPLOADED".equals(a.getAction()) && a.getActorEmail().equals(ownerA.getEmail())));
    }

    @Test
    @DisplayName("02. Unsupported file type: rejects disallowed file extensions (.exe, .sh, .bat)")
    public void test02_unsupportedFileType() {
        MockMultipartFile exeFile = new MockMultipartFile("file", "certificate.exe", "application/octet-stream", "MZ\u0090\u0000".getBytes());
        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, exeFile, ownerA.getEmail()));
    }

    @Test
    @DisplayName("03. Invalid file contents: rejects files with spoofed MIME types but invalid magic byte headers")
    public void test03_invalidFileContents() {
        MockMultipartFile fakePdf = new MockMultipartFile("file", "certificate.pdf", "application/pdf",
                "NOT_A_REAL_PDF_HEADER_JUST_TEXT".getBytes(StandardCharsets.US_ASCII));
        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, fakePdf, ownerA.getEmail()));
    }

    @Test
    @DisplayName("04. File exceeds configured size limit: rejects files larger than 10MB limit")
    public void test04_fileExceedsConfiguredSizeLimit() {
        byte[] largeBytes = new byte[10 * 1024 * 1024 + 1];
        System.arraycopy(pdfBytes(), 0, largeBytes, 0, pdfBytes().length);
        MockMultipartFile largeFile = new MockMultipartFile("file", "huge_certificate.pdf", "application/pdf", largeBytes);

        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, largeFile, ownerA.getEmail()));
    }

    @Test
    @DisplayName("05. Malicious filename: rejects path traversal attempts in file names")
    public void test05_maliciousFilename() {
        MockMultipartFile traversal1 = new MockMultipartFile("file", "../../etc/shadow.pdf", "application/pdf", pdfBytes());
        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, traversal1, ownerA.getEmail()));

        MockMultipartFile traversal2 = new MockMultipartFile("file", "sub/dir/license.pdf", "application/pdf", pdfBytes());
        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.BUSINESS_LICENSE, traversal2, ownerA.getEmail()));
    }

    @Test
    @DisplayName("06. Unauthorized upload: non-member user cannot upload documents to company case")
    public void test06_unauthorizedUpload() {
        User outsider = userRepository.save(User.builder()
                .firstName("Outsider").lastName("User").name("Outsider User")
                .email("outsider-" + UUID.randomUUID() + "@external.com")
                .password("hash").role(Role.USER).active(true).build());

        assertThrows(UnauthorizedException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        validPdf("cert.pdf"), outsider.getEmail()));
    }

    @Test
    @DisplayName("07. Cross-company upload attempt: Owner B cannot upload documents into Company A's case")
    public void test07_crossCompanyUploadAttempt() {
        assertThrows(UnauthorizedException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        validPdf("cert.pdf"), ownerB.getEmail()));
    }

    @Test
    @DisplayName("08. Invalid case association: rejects upload to non-existent verification case ID")
    public void test08_invalidCaseAssociation() {
        assertThrows(ResourceNotFoundException.class, () ->
                documentService.uploadDocument(999999L, VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        validPdf("cert.pdf"), ownerA.getEmail()));
    }

    @Test
    @DisplayName("09. Invalid or unsupported stage association: rejects unstarted or unsupported stage keys")
    public void test09_invalidOrUnsupportedStageAssociation() {
        // Unsupported arbitrary stage key
        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        validPdf("cert.pdf"), "ARBITRARY_CUSTOM_STAGE", ownerA.getEmail()));

        // Stage is locked / not started
        VerificationStage regStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_REGISTRATION").orElseThrow();
        regStage.setStatus(VerificationStageStatus.LOCKED);
        stageRepository.save(regStage);

        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        validPdf("cert.pdf"), "BUSINESS_REGISTRATION", ownerA.getEmail()));
    }

    @Test
    @DisplayName("10. Storage failure: rejects 0-byte empty file safely without saving document row")
    public void test10_storageFailure() {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);
        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        emptyFile, ownerA.getEmail()));

        assertEquals(0, documentRepository.findByVerificationCaseIdOrderByUploadedAtDesc(caseA.getId()).size());
    }

    // =========================================================================
    // 2. ACCESS REQUIREMENTS (11 - 17)
    // =========================================================================

    @Test
    @DisplayName("11. Authorized metadata retrieval: owner retrieves metadata with proper sanitization")
    public void test11_authorizedMetadataRetrieval() {
        VerificationDocument doc = createTestDoc(caseA, ownerA, VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, 1);
        doc.setReviewNotes("Internal reviewer only notes");
        doc.setReviewedBy(complianceReviewer);
        documentRepository.save(doc);

        VerificationDocumentResponse response = documentService.getDocumentMetadata(doc.getId(), ownerA.getEmail());
        assertNotNull(response);
        assertEquals(doc.getId(), response.getId());
        assertEquals("certificate.pdf", response.getOriginalFileName());
        assertEquals(companyA.getId(), response.getCompanyId());
        // Verify internal notes and email are hidden from company owners
        assertNull(response.getReviewNotes());
        assertEquals("Hirr Compliance Team", response.getReviewedByEmail());
    }

    @Test
    @DisplayName("12. Authorized download: active company owner successfully retrieves document binary stream")
    public void test12_authorizedDownload() {
        VerificationDocument doc = createTestDoc(caseA, ownerA, VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, 1);

        VerificationDocument downloaded = documentService.getDocumentForDownload(doc.getId(), ownerA.getEmail());
        assertNotNull(downloaded);
        assertNotNull(downloaded.getFileData());
        assertTrue(downloaded.getFileData().length > 0);
    }

    @Test
    @DisplayName("13. Cross-company download rejection: Owner B cannot download Owner A's evidence")
    public void test13_crossCompanyDownloadRejection() {
        VerificationDocument doc = createTestDoc(caseA, ownerA, VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, 1);

        assertThrows(UnauthorizedException.class, () ->
                documentService.getDocumentForDownload(doc.getId(), ownerB.getEmail()));
    }

    @Test
    @DisplayName("14. Inactive membership rejection: suspended company member cannot access documents")
    public void test14_inactiveMembershipRejection() {
        VerificationDocument doc = createTestDoc(caseA, ownerA, VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, 1);

        CompanyMember memberAdmin = companyMemberRepository.findByCompanyIdAndUserId(companyA.getId(), adminA.getId()).orElseThrow();
        memberAdmin.setStatus(CompanyMemberStatus.SUSPENDED);
        companyMemberRepository.save(memberAdmin);

        assertThrows(UnauthorizedException.class, () ->
                documentService.getDocumentForDownload(doc.getId(), adminA.getEmail()));
    }

    @Test
    @DisplayName("15. Suspended company rejection: access denied when company account is suspended")
    public void test15_suspendedCompanyRejection() {
        VerificationDocument doc = createTestDoc(caseA, ownerA, VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, 1);

        companyA.setStatus("SUSPENDED");
        companyRepository.save(companyA);

        assertThrows(UnauthorizedException.class, () ->
                documentService.getDocumentForDownload(doc.getId(), ownerA.getEmail()));

        assertThrows(UnauthorizedException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        validPdf("new.pdf"), ownerA.getEmail()));
    }

    @Test
    @DisplayName("16. Unauthorized document replacement: outsider cannot replace existing company document")
    public void test16_unauthorizedDocumentReplacement() {
        createTestDoc(caseA, ownerA, VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, 1);

        assertThrows(UnauthorizedException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        validPdf("replacement.pdf"), ownerB.getEmail()));
    }

    @Test
    @DisplayName("17. Reviewer-only access enforcement: reviewer sees full review notes and email")
    public void test17_reviewerOnlyAccessEnforcement() {
        VerificationDocument doc = createTestDoc(caseA, ownerA, VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, 1);
        doc.setReviewNotes("Legitimate compliance check notes");
        doc.setReviewedBy(complianceReviewer);
        documentRepository.save(doc);

        VerificationDocumentResponse reviewerResponse = documentService.getDocumentMetadata(doc.getId(), complianceReviewer.getEmail());
        assertEquals("Legitimate compliance check notes", reviewerResponse.getReviewNotes());
        assertEquals(complianceReviewer.getEmail(), reviewerResponse.getReviewedByEmail());
    }

    // =========================================================================
    // 3. VERSIONING REQUIREMENTS (18 - 21)
    // =========================================================================

    @Test
    @DisplayName("18. Replacing existing evidence preserves required history: v1 retains status and notes")
    public void test18_replacingExistingEvidencePreservesRequiredHistory() {
        VerificationStage regStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_REGISTRATION").orElseThrow();
        regStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageRepository.save(regStage);

        VerificationDocumentResponse v1 = documentService.uploadDocument(
                caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("inc_v1.pdf"),
                "BUSINESS_REGISTRATION", ownerA.getEmail());

        VerificationDocument doc1 = documentRepository.findById(v1.getId()).orElseThrow();
        doc1.setStatus(VerificationDocumentStatus.CHANGES_REQUESTED);
        doc1.setReviewNotes("Seal is blurry, please provide a clear scanned copy");
        documentRepository.save(doc1);

        VerificationDocumentResponse v2 = documentService.uploadDocument(
                caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("inc_v2.pdf"),
                "BUSINESS_REGISTRATION", ownerA.getEmail());

        assertEquals(2, v2.getVersionNumber());
        assertEquals(v1.getId(), v2.getParentDocumentId());

        // Prior document v1 remains intact
        VerificationDocument preservedV1 = documentRepository.findById(v1.getId()).orElseThrow();
        assertEquals(1, preservedV1.getVersionNumber());
        assertEquals(VerificationDocumentStatus.CHANGES_REQUESTED, preservedV1.getStatus());
        assertEquals("Seal is blurry, please provide a clear scanned copy", preservedV1.getReviewNotes());

        // Audit log recorded replacement
        List<VerificationAuditEvent> audits = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        assertTrue(audits.stream().anyMatch(a -> "DOCUMENT_REPLACED".equals(a.getAction())));
    }

    @Test
    @DisplayName("19. Correction request remains visible after upload until reviewed")
    public void test19_correctionRequestRemainsVisibleAfterUpload() {
        VerificationStage regStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_REGISTRATION").orElseThrow();
        regStage.setStatus(VerificationStageStatus.CHANGES_REQUESTED);
        stageRepository.save(regStage);

        changeRequestRepository.save(VerificationChangeRequest.builder()
                .verificationCase(caseA)
                .requestedBy(complianceReviewer)
                .stageType(VerificationStageType.BUSINESS_REGISTRATION)
                .category("DOCUMENTATION")
                .reason("Certificate expired")
                .requiredAction("Upload valid renewed certificate")
                .status("OPEN")
                .build());

        // Upload replacement
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                validPdf("renewed_cert.pdf"), "BUSINESS_REGISTRATION", ownerA.getEmail());

        List<CorrectionRequirementsResponse> corrections = contractService.getCorrectionRequirements(companyA.getId(), ownerA.getEmail());
        assertFalse(corrections.isEmpty());
        assertEquals("OPEN", corrections.get(0).getStatus());
        assertEquals("Certificate expired", corrections.get(0).getReason());
    }

    @Test
    @DisplayName("20. Resubmission does not automatically approve evidence")
    public void test20_resubmissionDoesNotAutomaticallyApproveEvidence() {
        VerificationStage idStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "COMPANY_IDENTITY").orElseThrow();
        idStage.setStatus(VerificationStageStatus.COMPLETED);
        stageRepository.save(idStage);

        VerificationStage regStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_REGISTRATION").orElseThrow();
        regStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageRepository.save(regStage);

        VerificationDocumentResponse doc = documentService.uploadDocument(
                caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("cert.pdf"),
                "BUSINESS_REGISTRATION", ownerA.getEmail());

        assertEquals(VerificationDocumentStatus.SUBMITTED, doc.getStatus());

        // Submit stage contract
        StageSubmissionRequest req = StageSubmissionRequest.builder()
                .stageKey("BUSINESS_REGISTRATION")
                .declarationAccepted(true)
                .stageData(Map.of("registrationNumber", "U12345KA2020PTC123456", "incorporationDate", "2020-01-01", "issuingAuthority", "MCA India"))
                .build();

        StageSubmissionResponse subRes = contractService.submitVerificationStage(companyA.getId(), "BUSINESS_REGISTRATION", req, ownerA.getEmail());
        assertNotNull(subRes);
        assertNotEquals("APPROVED", subRes.getStatus());
        assertEquals("SUBMITTED", subRes.getStatus());
        assertFalse(subRes.isAutoApproved());

        // Check document status is not automatically approved
        VerificationDocument dbDoc = documentRepository.findById(doc.getId()).orElseThrow();
        assertNotEquals(VerificationDocumentStatus.APPROVED, dbDoc.getStatus());
    }

    @Test
    @DisplayName("21. Duplicate operations do not create inconsistent records: archival is idempotent")
    public void test21_duplicateOperationsDoNotCreateInconsistentRecords() {
        VerificationDocument doc = createTestDoc(caseA, ownerA, VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, 1);

        documentService.deleteDocument(doc.getId(), ownerA.getEmail());
        documentService.deleteDocument(doc.getId(), ownerA.getEmail()); // idempotent 2nd call

        VerificationDocument archived = documentRepository.findById(doc.getId()).orElseThrow();
        assertTrue(archived.isArchived());
        assertNotNull(archived.getDeletedAt());
    }

    // =========================================================================
    // 4. INTEGRATION REQUIREMENTS (22 - 27)
    // =========================================================================

    @Test
    @DisplayName("22. Company profile completion does not replace required evidence")
    public void test22_companyProfileCompletionDoesNotReplaceRequiredEvidence() {
        CompanyInformationUpdateRequest updateReq = CompanyInformationUpdateRequest.builder()
                .legalName("Acme International Corporation")
                .displayName("Acme Global")
                .businessRegistrationNumber("U12345KA2020PTC123456")
                .taxId("29ABCDE1234F1Z5")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .contactEmail("contact@acme.com")
                .build();

        contractService.updateCompanyInformation(companyA.getId(), updateReq, ownerA.getEmail());

        // Stage 2: BUSINESS_REGISTRATION must still require evidence
        VerificationStageRequirementResponse stageReqs = contractService.getStageRequirements(
                companyA.getId(), "BUSINESS_REGISTRATION", ownerA.getEmail());
        assertFalse(stageReqs.getRequiredEvidenceTypes().isEmpty());
    }

    @Test
    @DisplayName("23. Upload does not automatically approve a company")
    public void test23_uploadDoesNotAutomaticallyApproveCompany() {
        VerificationStage regStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_REGISTRATION").orElseThrow();
        regStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageRepository.save(regStage);

        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                validPdf("cert.pdf"), "BUSINESS_REGISTRATION", ownerA.getEmail());

        CompanyVerificationCase currentCase = caseRepository.findById(caseA.getId()).orElseThrow();
        assertNotEquals(VerificationCaseStatus.APPROVED, currentCase.getStatus());

        Company currentCompany = companyRepository.findById(companyA.getId()).orElseThrow();
        assertNotEquals("VERIFIED", currentCompany.getStatus());
    }

    @Test
    @DisplayName("24. Existing verification state-machine transitions remain enforced")
    public void test24_existingVerificationStateMachineTransitionsRemainEnforced() {
        // Attempting to submit stage without declaration accepted throws BadRequestException
        StageSubmissionRequest badReq = StageSubmissionRequest.builder()
                .stageKey("BUSINESS_REGISTRATION")
                .declarationAccepted(false)
                .build();

        assertThrows(BadRequestException.class, () ->
                contractService.submitVerificationStage(companyA.getId(), "BUSINESS_REGISTRATION", badReq, ownerA.getEmail()));
    }

    @Test
    @DisplayName("25. Existing workflow versions remain bound to their cases")
    public void test25_existingWorkflowVersionsRemainBoundToTheirCases() {
        Long originalWorkflowVer = caseA.getWorkflowVersionId();
        assertNotNull(originalWorkflowVer);

        // Perform evidence upload
        VerificationStage regStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_REGISTRATION").orElseThrow();
        regStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageRepository.save(regStage);

        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                validPdf("cert.pdf"), "BUSINESS_REGISTRATION", ownerA.getEmail());

        CompanyVerificationCase reloaded = caseRepository.findById(caseA.getId()).orElseThrow();
        assertEquals(originalWorkflowVer, reloaded.getWorkflowVersionId());
    }

    @Test
    @DisplayName("26. Unsupported custom stage keys fail safely and never map to COMPANY_INFORMATION")
    public void test26_unsupportedCustomStageKeysFailSafely() {
        assertThrows(BadRequestException.class, () ->
                stateMachineService.startStage(companyA.getId(), "UNSUPPORTED_STAGE_KEY", ownerA.getEmail()));

        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        validPdf("cert.pdf"), "UNSUPPORTED_STAGE_KEY", ownerA.getEmail()));
    }

    @Test
    @DisplayName("27. Existing supported document flows remain functional (BUSINESS_LICENSE, PARTNERSHIP_DEED)")
    public void test27_existingSupportedDocumentFlowsRemainFunctional() {
        VerificationStage regStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_REGISTRATION").orElseThrow();
        regStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageRepository.save(regStage);

        // Test Business License upload
        VerificationDocumentResponse licenseDoc = documentService.uploadDocument(
                caseA.getId(), VerificationDocumentType.BUSINESS_LICENSE, validPdf("trade_license.pdf"),
                "BUSINESS_REGISTRATION", ownerA.getEmail());
        assertNotNull(licenseDoc);
        assertEquals(VerificationDocumentType.BUSINESS_LICENSE, licenseDoc.getDocumentType());

        // Test Partnership Deed upload
        VerificationDocumentResponse deedDoc = documentService.uploadDocument(
                caseA.getId(), VerificationDocumentType.PARTNERSHIP_DEED, validPdf("partnership_deed.pdf"),
                "BUSINESS_REGISTRATION", ownerA.getEmail());
        assertNotNull(deedDoc);
        assertEquals(VerificationDocumentType.PARTNERSHIP_DEED, deedDoc.getDocumentType());

        // Test retrieval of both documents
        List<VerificationDocumentResponse> allDocs = documentService.getDocumentsForCase(caseA.getId(), ownerA.getEmail());
        assertTrue(allDocs.stream().anyMatch(d -> d.getDocumentType() == VerificationDocumentType.BUSINESS_LICENSE));
        assertTrue(allDocs.stream().anyMatch(d -> d.getDocumentType() == VerificationDocumentType.PARTNERSHIP_DEED));
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private MockMultipartFile validPdf(String filename) {
        return new MockMultipartFile("file", filename, "application/pdf", pdfBytes());
    }

    private byte[] pdfBytes() {
        return "%PDF-1.7\n%Test Document Stream Content\n%%EOF".getBytes(StandardCharsets.US_ASCII);
    }

    private VerificationDocument createTestDoc(CompanyVerificationCase vCase, User uploader, VerificationDocumentType type, int version) {
        return documentRepository.save(VerificationDocument.builder()
                .verificationCase(vCase)
                .documentType(type)
                .originalFileName("certificate.pdf")
                .storageReference("evidence/company-" + vCase.getCompany().getId() + "/case-" + vCase.getId() + "/cert-v" + version + ".pdf")
                .mimeType("application/pdf")
                .fileSize((long) pdfBytes().length)
                .checksum("a1b2c3d4e5f67890abcdef1234567890abcdef1234567890abcdef1234567890")
                .status(VerificationDocumentStatus.SUBMITTED)
                .validationStatus("VALID")
                .fileData(pdfBytes())
                .uploadedBy(uploader)
                .uploadedAt(java.time.LocalDateTime.now())
                .versionNumber(version)
                .build());
    }
}
