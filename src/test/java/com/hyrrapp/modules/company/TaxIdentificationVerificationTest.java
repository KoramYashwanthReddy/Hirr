package com.hyrrapp.modules.company;

import com.hyrrapp.common.exception.BadRequestException;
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
import com.hyrrapp.modules.company.service.WorkflowApplicabilityEvaluator;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Real PNG magic signature (8 bytes): \x89PNG\r\n\x1a\n */
final class PngBytes {
    static final byte[] MAGIC = {(byte)0x89,0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a};
    private PngBytes(){}
}

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 13: Tax Identification & GSTIN Verification Integration Suite")
public class TaxIdentificationVerificationTest {

    @Autowired
    private VerificationDocumentService documentService;

    @Autowired
    private CompanyVerificationContractService contractService;

    @Autowired
    private VerificationStateMachineService stateMachineService;

    @Autowired
    private CompanyWorkflowEngineService workflowEngine;

    @Autowired
    private WorkflowApplicabilityEvaluator applicabilityEvaluator;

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
                .firstName("TaxOwnerA").lastName("Acme").name("TaxOwner Acme")
                .email("tax-owner-a-" + UUID.randomUUID() + "@acme.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        adminA = userRepository.save(User.builder()
                .firstName("TaxAdminA").lastName("Acme").name("TaxAdmin Acme")
                .email("tax-admin-a-" + UUID.randomUUID() + "@acme.com")
                .password("hash").role(Role.COMPANY_ADMIN).active(true).build());

        ownerB = userRepository.save(User.builder()
                .firstName("TaxOwnerB").lastName("Beta").name("TaxOwner Beta")
                .email("tax-owner-b-" + UUID.randomUUID() + "@beta.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        complianceReviewer = userRepository.save(User.builder()
                .firstName("Compliance").lastName("TaxOfficer").name("Compliance Officer")
                .email("compliance-tax-" + UUID.randomUUID() + "@hirrapp.com")
                .password("hash").role(Role.ADMIN).active(true).build());

        companyA = companyRepository.save(Company.builder()
                .name("Acme Technologies Pvt Ltd")
                .legalRegisteredName("Acme Technologies Private Limited")
                .businessRegistrationNo("U72200KA2020PTC123456")
                .taxIdEin("AAACA1234A")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .domain("acmetech.com")
                .status("UNDER_VERIFICATION")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(ownerA).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(adminA).role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE).build());

        caseA = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-M13-A-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyA).ownerUser(ownerA)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.TAX_IDENTIFICATION).build());
        workflowEngine.initializeDefaultStages(caseA);
        // Mark prerequisite stages COMPLETED so TAX_IDENTIFICATION submission passes
        completePrerequisiteStages(caseA);

        companyB = companyRepository.save(Company.builder()
                .name("Beta Solutions Inc")
                .legalRegisteredName("Beta Solutions Incorporated")
                .businessRegistrationNo("U12345DL2021PTC654321")
                .taxIdEin("BBBCB5678B")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .domain("betasol.com")
                .status("UNDER_VERIFICATION")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB).user(ownerB).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());

        caseB = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-M13-B-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyB).ownerUser(ownerB)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.TAX_IDENTIFICATION).build());
        workflowEngine.initializeDefaultStages(caseB);
        completePrerequisiteStages(caseB);
    }

    /** Marks all prerequisite stages for TAX_IDENTIFICATION as COMPLETED. */
    private void completePrerequisiteStages(CompanyVerificationCase vCase) {
        List<String> prereqs = List.of("COMPANY_IDENTITY", "COMPANY_INFORMATION", "BUSINESS_REGISTRATION");
        for (String key : prereqs) {
            stageRepository.findByVerificationCaseIdAndStageKey(vCase.getId(), key).ifPresent(s -> {
                s.setStatus(VerificationStageStatus.COMPLETED);
                s.setApplicable(true);
                stageRepository.save(s);
            });
        }
    }

    // =========================================================================
    // 1. APPLICABILITY & CONDITIONAL GST REQUIREMENTS
    // =========================================================================

    @Test
    @DisplayName("01. Applicability: GST_REGISTERED applies to Indian entity with GST declared or entered")
    public void test01_gstApplicableForRegisteredIndiaEntity() {
        WorkflowApplicabilityEvaluator.Evaluation eval = applicabilityEvaluator.evaluate(
                "GST_REGISTERED", "India", "27AASCS2460H1Z0", "GST_REGISTERED");
        assertTrue(eval.applicable());
        assertTrue(eval.reason().contains("GST registration is explicitly indicated"));
    }

    @Test
    @DisplayName("02. Applicability: GST_REGISTERED is NOT applicable when declared NON_GST or exempt")
    public void test02_gstNotApplicableForExemptEntity() {
        WorkflowApplicabilityEvaluator.Evaluation eval = applicabilityEvaluator.evaluate(
                "GST_REGISTERED", "India", null, "NON_GST");
        assertFalse(eval.applicable());
        assertFalse(eval.reason().isEmpty());
    }

    @Test
    @DisplayName("03. Applicability: Non-Indian company evaluates to NOT_APPLICABLE under GST rule")
    public void test03_gstNotApplicableForForeignEntity() {
        WorkflowApplicabilityEvaluator.Evaluation eval = applicabilityEvaluator.evaluate(
                "GST_REGISTERED", "USA", "12-3456789", null);
        assertFalse(eval.applicable());
    }

    // =========================================================================
    // 2. EVIDENCE MANAGEMENT (PAN, GST_DOCUMENT, TAX_REGISTRATION)
    // =========================================================================

    @Test
    @DisplayName("04. Evidence Upload: Successfully attaches TAX_REGISTRATION, GST_DOCUMENT, and PAN_CARD")
    public void test04_uploadTaxEvidenceSuccessfully() {
        VerificationStage taxStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "TAX_IDENTIFICATION").orElseThrow();
        taxStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        taxStage.setApplicable(true);
        stageRepository.save(taxStage);

        MockMultipartFile gstDoc = new MockMultipartFile("file", "gst_certificate.pdf", "application/pdf", "%PDF-1.4 GSTIN".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse res1 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.GST_DOCUMENT, gstDoc, "TAX_IDENTIFICATION", ownerA.getEmail());

        assertNotNull(res1);
        assertEquals(VerificationDocumentStatus.SUBMITTED, res1.getStatus());
        assertEquals(VerificationDocumentType.GST_DOCUMENT, res1.getDocumentType());
        assertEquals(1, res1.getVersionNumber());
        assertEquals("TAX_IDENTIFICATION", res1.getStageKey());

        // Upload PAN Card — use real PNG magic bytes so file-signature validator passes
        MockMultipartFile panDoc = new MockMultipartFile("file", "pan_card.png", "image/png", PngBytes.MAGIC);
        VerificationDocumentResponse res2 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.PAN_CARD, panDoc, "TAX_IDENTIFICATION", ownerA.getEmail());

        assertNotNull(res2);
        assertEquals(VerificationDocumentType.PAN_CARD, res2.getDocumentType());
        assertEquals(1, res2.getVersionNumber());
    }

    @Test
    @DisplayName("05. Evidence Replacement: Incrementing version number preserves prior version reference")
    public void test05_replaceDocumentIncrementsVersion() {
        VerificationStage taxStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "TAX_IDENTIFICATION").orElseThrow();
        taxStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        taxStage.setApplicable(true);
        stageRepository.save(taxStage);

        MockMultipartFile docV1 = new MockMultipartFile("file", "tax_reg_v1.pdf", "application/pdf", "%PDF-1.4 V1".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse v1 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.TAX_REGISTRATION, docV1, "TAX_IDENTIFICATION", ownerA.getEmail());
        assertEquals(1, v1.getVersionNumber());

        MockMultipartFile docV2 = new MockMultipartFile("file", "tax_reg_v2.pdf", "application/pdf", "%PDF-1.4 V2".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse v2 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.TAX_REGISTRATION, docV2, "TAX_IDENTIFICATION", ownerA.getEmail());
        assertEquals(2, v2.getVersionNumber());
        assertEquals(v1.getId(), v2.getParentDocumentId());
    }

    @Test
    @DisplayName("06. Document Integrity: Uploading evidence does NOT auto-approve document or stage")
    public void test06_uploadDoesNotAutoApprove() {
        VerificationStage taxStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "TAX_IDENTIFICATION").orElseThrow();
        taxStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        taxStage.setApplicable(true);
        stageRepository.save(taxStage);

        MockMultipartFile doc = new MockMultipartFile("file", "tax_cert.pdf", "application/pdf", "%PDF-1.4 DATA".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse res = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.TAX_REGISTRATION, doc, "TAX_IDENTIFICATION", ownerA.getEmail());

        assertNotEquals(VerificationDocumentStatus.APPROVED, res.getStatus());
        assertEquals(VerificationDocumentStatus.SUBMITTED, res.getStatus());

        VerificationStage refreshedStage = stageRepository.findById(taxStage.getId()).orElseThrow();
        assertNotEquals(VerificationStageStatus.APPROVED, refreshedStage.getStatus());
    }

    // =========================================================================
    // 3. STAGE SUBMISSION & VALIDATION WORKFLOW
    // =========================================================================

    @Test
    @DisplayName("07. Stage Submission: Submits valid PAN and matching GSTIN with evidence successfully")
    public void test07_submitTaxStageSuccessfully() {
        VerificationStage taxStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "TAX_IDENTIFICATION").orElseThrow();
        taxStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        taxStage.setApplicable(true);
        stageRepository.save(taxStage);

        // Upload evidence
        MockMultipartFile doc = new MockMultipartFile("file", "tax_cert.pdf", "application/pdf", "%PDF-1.4 DATA".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.TAX_REGISTRATION, doc, "TAX_IDENTIFICATION", ownerA.getEmail());

        // Matching PAN and GSTIN (PAN embedded: AASCS2460H)
        Map<String, Object> stageData = new HashMap<>();
        stageData.put("taxId", "AASCS2460H");
        stageData.put("gstin", "27AASCS2460H1Z0");
        stageData.put("country", "India");

        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("TAX_IDENTIFICATION")
                .declarationAccepted(true)
                .submissionNotes("Tax identification provided with GST certificate.")
                .stageData(stageData)
                .build();

        StageSubmissionResponse response = contractService.submitVerificationStage(companyA.getId(), "TAX_IDENTIFICATION", request, ownerA.getEmail());

        assertNotNull(response);
        assertEquals("SUBMITTED", response.getStatus());
        assertFalse(response.isAutoApproved()); // Must require human compliance review
    }

    @Test
    @DisplayName("08. Stage Submission: Submits exempt company with PAN only (GSTIN omitted)")
    public void test08_submitExemptCompanyWithoutGstin() {
        VerificationStage taxStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "TAX_IDENTIFICATION").orElseThrow();
        taxStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        taxStage.setApplicable(true);
        stageRepository.save(taxStage);

        MockMultipartFile doc = new MockMultipartFile("file", "pan_doc.pdf", "application/pdf", "%PDF-1.4 PAN".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.PAN_CARD, doc, "TAX_IDENTIFICATION", ownerA.getEmail());

        Map<String, Object> stageData = new HashMap<>();
        stageData.put("taxId", "AAACA1234A");
        stageData.put("gstin", ""); // Exempt / non-GST
        stageData.put("country", "India");

        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("TAX_IDENTIFICATION")
                .declarationAccepted(true)
                .submissionNotes("Exempt from GST under threshold.")
                .stageData(stageData)
                .build();

        StageSubmissionResponse response = contractService.submitVerificationStage(companyA.getId(), "TAX_IDENTIFICATION", request, ownerA.getEmail());
        assertEquals("SUBMITTED", response.getStatus());
    }

    @Test
    @DisplayName("09. Stage Submission: Rejects submission with mismatched PAN and GSTIN")
    public void test09_rejectsMismatchedPanAndGstin() {
        VerificationStage taxStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "TAX_IDENTIFICATION").orElseThrow();
        taxStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        taxStage.setApplicable(true);
        stageRepository.save(taxStage);

        MockMultipartFile doc = new MockMultipartFile("file", "cert.pdf", "application/pdf", "%PDF-1.4 DATA".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.TAX_REGISTRATION, doc, "TAX_IDENTIFICATION", ownerA.getEmail());

        Map<String, Object> stageData = new HashMap<>();
        stageData.put("taxId", "AAACA1234A"); // different from AASCS2460H in GSTIN
        stageData.put("gstin", "27AASCS2460H1Z0");
        stageData.put("country", "India");

        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("TAX_IDENTIFICATION")
                .declarationAccepted(true)
                .stageData(stageData)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                contractService.submitVerificationStage(companyA.getId(), "TAX_IDENTIFICATION", request, ownerA.getEmail()));
        assertTrue(ex.getMessage().contains("does not match"));
    }

    // =========================================================================
    // 4. CONFLICT / DUPLICATE IDENTIFIER DETECTION
    // =========================================================================

    @Test
    @DisplayName("10. Conflict Detection: Rejects duplicate tax identifier across active companies")
    public void test10_rejectDuplicateTaxIdentifier() {
        // Company A already has taxIdEin = "AAACA1234A"
        VerificationStage stageB = stageRepository.findByVerificationCaseIdAndStageKey(caseB.getId(), "TAX_IDENTIFICATION").orElseThrow();
        stageB.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageB.setApplicable(true);
        stageRepository.save(stageB);

        MockMultipartFile docB = new MockMultipartFile("file", "cert.pdf", "application/pdf", "%PDF-1.4 DATA".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseB.getId(), VerificationDocumentType.TAX_REGISTRATION, docB, "TAX_IDENTIFICATION", ownerB.getEmail());

        // Company B tries to submit with Company A's tax ID
        Map<String, Object> stageData = new HashMap<>();
        stageData.put("taxId", "AAACA1234A"); // Conflict!
        stageData.put("country", "India");

        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("TAX_IDENTIFICATION")
                .declarationAccepted(true)
                .stageData(stageData)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                contractService.submitVerificationStage(companyB.getId(), "TAX_IDENTIFICATION", request, ownerB.getEmail()));
        assertTrue(ex.getMessage().contains("already associated with an existing active company verification"));
        // Ensure Company A's private identity is NOT leaked in the message
        assertFalse(ex.getMessage().contains(companyA.getName()));
        assertFalse(ex.getMessage().contains(String.valueOf(companyA.getId())));
    }

    // =========================================================================
    // 5. REVIEWER DECISION & CORRECTION WORKFLOW
    // =========================================================================

    @Test
    @DisplayName("11. Reviewer Workflow: Authorized reviewer approves TAX_IDENTIFICATION stage")
    public void test11_reviewerApproval() {
        VerificationStage taxStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "TAX_IDENTIFICATION").orElseThrow();
        taxStage.setStatus(VerificationStageStatus.SUBMITTED);
        taxStage.setApplicable(true);
        stageRepository.save(taxStage);

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("APPROVE_STAGE")
                .reviewerReason("Tax identifiers and statutory GST registration verified successfully.")
                .internalNotes("All tax documents verified.")
                .build();

        StageExecutionDto result = contractService.recordReviewerDecision(companyA.getId(), "TAX_IDENTIFICATION", decision, complianceReviewer.getEmail());
        // State machine sets COMPLETED on approval (see VerificationStateMachineServiceImpl.reviewStage)
        assertEquals("COMPLETED", result.getStatus());
    }

    @Test
    @DisplayName("12. Reviewer Workflow: Correction request and applicant resubmission")
    public void test12_correctionRequestAndResubmission() {
        VerificationStage taxStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "TAX_IDENTIFICATION").orElseThrow();
        taxStage.setStatus(VerificationStageStatus.SUBMITTED);
        taxStage.setApplicable(true);
        stageRepository.save(taxStage);

        // Reviewer requests correction
        StageDecisionRequest correction = StageDecisionRequest.builder()
                .decision("REQUEST_CORRECTIONS")
                .reviewerReason("Please provide a clearer scan of the GST Certificate.")
                .correctionExplanation("The uploaded GST certificate image is unreadable.")
                .requestedFields(List.of("gstin"))
                .build();

        StageExecutionDto result = contractService.recordReviewerDecision(companyA.getId(), "TAX_IDENTIFICATION", correction, complianceReviewer.getEmail());
        // State machine sets ACTION_REQUIRED on corrections request (see VerificationStateMachineServiceImpl.reviewStage)
        assertEquals("ACTION_REQUIRED", result.getStatus());

        // Applicant views correction requirements
        List<CorrectionRequirementsResponse> corrections = contractService.getCorrectionRequirements(companyA.getId(), ownerA.getEmail());
        assertFalse(corrections.isEmpty());
        assertTrue(corrections.stream().anyMatch(c -> "TAX_IDENTIFICATION".equalsIgnoreCase(c.getStageKey())));

        // Applicant replaces document and resubmits
        MockMultipartFile cleanDoc = new MockMultipartFile("file", "clean_gst.pdf", "application/pdf", "%PDF-1.4 CLEAN_GST".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.GST_DOCUMENT, cleanDoc, "TAX_IDENTIFICATION", ownerA.getEmail());

        Map<String, Object> updatedData = Map.of("taxId", "AAACA1234A", "gstin", "");
        StageSubmissionRequest resubmit = StageSubmissionRequest.builder()
                .stageKey("TAX_IDENTIFICATION")
                .declarationAccepted(true)
                .submissionNotes("Uploaded clear copy of tax document.")
                .stageData(updatedData)
                .build();

        StageSubmissionResponse resubmitResponse = contractService.submitVerificationStage(companyA.getId(), "TAX_IDENTIFICATION", resubmit, ownerA.getEmail());
        assertEquals("RESUBMITTED", resubmitResponse.getStatus());
    }

    // =========================================================================
    // 6. TENANT ISOLATION & ACCESS SECURITY
    // =========================================================================

    @Test
    @DisplayName("13. Tenant Isolation: User B cannot upload evidence to Company A's tax stage")
    public void test13_crossCompanyUploadBlocked() {
        VerificationStage taxStageA = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "TAX_IDENTIFICATION").orElseThrow();
        taxStageA.setStatus(VerificationStageStatus.IN_PROGRESS);
        taxStageA.setApplicable(true);
        stageRepository.save(taxStageA);

        MockMultipartFile doc = new MockMultipartFile("file", "infiltrator.pdf", "application/pdf", "%PDF-1.4 EXPLOIT".getBytes(StandardCharsets.UTF_8));

        assertThrows(UnauthorizedException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.TAX_REGISTRATION, doc, "TAX_IDENTIFICATION", ownerB.getEmail()));
    }

    @Test
    @DisplayName("14. Authorization: Company Owner cannot record reviewer decisions on own stage")
    public void test14_companyOwnerCannotApproveOwnStage() {
        VerificationStage taxStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "TAX_IDENTIFICATION").orElseThrow();
        taxStage.setStatus(VerificationStageStatus.SUBMITTED);
        taxStage.setApplicable(true);
        stageRepository.save(taxStage);

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("APPROVE_STAGE")
                .reviewerReason("Self-approval attempt")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                contractService.recordReviewerDecision(companyA.getId(), "TAX_IDENTIFICATION", decision, ownerA.getEmail()));
    }
}
