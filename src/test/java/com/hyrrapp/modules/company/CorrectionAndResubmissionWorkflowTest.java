package com.hyrrapp.modules.company;

import com.hyrrapp.common.exception.BadRequestException;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 18: Corrections, Missing Information & Resubmission Workflow Test Suite")
public class CorrectionAndResubmissionWorkflowTest {

    @Autowired
    private CompanyVerificationContractService contractService;

    @Autowired
    private VerificationStateMachineService stateMachineService;

    @Autowired
    private CompanyWorkflowEngineService workflowEngine;

    @Autowired
    private VerificationDocumentService documentService;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private VerificationStageRepository stageRepository;

    @Autowired
    private VerificationChangeRequestRepository changeRequestRepository;

    @Autowired
    private VerificationDocumentRepository documentRepository;

    @Autowired
    private VerificationAuditEventRepository auditEventRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private UserRepository userRepository;

    private User ownerA;
    private User adminA;
    private User recruiterA;
    private User ownerB;
    private User complianceReviewer;
    private Company companyA;
    private Company companyB;
    private CompanyVerificationCase caseA;
    private CompanyVerificationCase caseB;

    @BeforeEach
    public void setup() {
        ownerA = userRepository.save(User.builder()
                .firstName("CorrOwnerA").lastName("Enterprise").name("CorrOwner Enterprise")
                .email("corr-owner-a-" + UUID.randomUUID() + "@corp-a.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        adminA = userRepository.save(User.builder()
                .firstName("CorrAdminA").lastName("Enterprise").name("CorrAdmin Enterprise")
                .email("corr-admin-a-" + UUID.randomUUID() + "@corp-a.com")
                .password("hash").role(Role.COMPANY_ADMIN).active(true).build());

        recruiterA = userRepository.save(User.builder()
                .firstName("CorrRecruiterA").lastName("Enterprise").name("CorrRecruiter Enterprise")
                .email("corr-recruiter-a-" + UUID.randomUUID() + "@corp-a.com")
                .password("hash").role(Role.RECRUITER).active(true).build());

        ownerB = userRepository.save(User.builder()
                .firstName("CorrOwnerB").lastName("Foreign").name("CorrOwner Foreign")
                .email("corr-owner-b-" + UUID.randomUUID() + "@corp-b.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        complianceReviewer = userRepository.save(User.builder()
                .firstName("Sarah").lastName("Compliance").name("Sarah Compliance")
                .email("compliance-reviewer-" + UUID.randomUUID() + "@hirrapp.internal")
                .password("hash").role(Role.SUPER_ADMIN).active(true).build());

        companyA = companyRepository.save(Company.builder()
                .name("Apex Cloud Dynamics")
                .legalRegisteredName("Apex Cloud Dynamics Private Limited")
                .businessRegistrationNo("U72200DL2020PTC123456")
                .taxIdEin("AAACA1234A")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .domain("apexcloud.io")
                .status("UNDER_VERIFICATION")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(ownerA).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(adminA).role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE).build());
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(recruiterA).role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE).build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Logistics Group")
                .legalRegisteredName("Beta Logistics Private Limited")
                .businessRegistrationNo("U60200MH2019PTC654321")
                .taxIdEin("BBACB5678B")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .domain("betalogistics.in")
                .status("UNDER_VERIFICATION")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB).user(ownerB).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());

        caseA = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-M18-A-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyA).ownerUser(ownerA)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.TAX_IDENTIFICATION).build());
        workflowEngine.initializeDefaultStages(caseA);

        caseB = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-M18-B-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyB).ownerUser(ownerB)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.TAX_IDENTIFICATION).build());
        workflowEngine.initializeDefaultStages(caseB);
    }

    @Test
    @DisplayName("Reviewer creates correction request: category, directive, reason recorded; stage enters ACTION_REQUIRED")
    public void testReviewerCreatesCorrectionRequest_ValidDecision() {
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.TAX_IDENTIFICATION)
                .orElseThrow();
        stage.setStatus(VerificationStageStatus.SUBMITTED);
        stageRepository.save(stage);

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("REQUEST_CHANGES")
                .category("TAX_IDENTIFIER_MISMATCH")
                .reviewerReason("Corporate PAN number does not match name on Certificate of Incorporation.")
                .correctionExplanation("Please upload valid corporate PAN card and verify the 10-character PAN syntax.")
                .requestedFields(List.of("taxId"))
                .requiredAction("UPLOAD_REPLACEMENT_DOCUMENT")
                .build();

        contractService.recordReviewerDecision(caseA.getId(), stage.getStageType().name(), decision, complianceReviewer.getEmail());

        VerificationStage updatedStage = stageRepository.findById(stage.getId()).orElseThrow();
        assertEquals(VerificationStageStatus.ACTION_REQUIRED, updatedStage.getStatus());

        List<VerificationChangeRequest> changes = changeRequestRepository.findByVerificationCaseIdAndStageTypeOrderByCreatedAtDesc(caseA.getId(), stage.getStageType());
        assertFalse(changes.isEmpty());
        VerificationChangeRequest req = changes.get(0);
        assertEquals("OPEN", req.getStatus());
        assertEquals("TAX_IDENTIFIER_MISMATCH", req.getCategory());
        assertEquals("Corporate PAN number does not match name on Certificate of Incorporation.", req.getReason());
        assertEquals("UPLOAD_REPLACEMENT_DOCUMENT", req.getRequiredAction());
        assertNotNull(req.getCreatedAt());

        // Audit log created
        List<VerificationAuditEvent> audits = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        assertTrue(audits.stream().anyMatch(a -> a.getAction().contains("ACTION_REQUIRED") || a.getAction().contains("CHANGES_REQUESTED") || a.getAction().contains("CORRECTION")));
    }

    @Test
    @DisplayName("Reviewer correction request rejected when correction reason is missing")
    public void testReviewerCorrectionRequest_MissingReasonRejected() {
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.TAX_IDENTIFICATION)
                .orElseThrow();
        stage.setStatus(VerificationStageStatus.SUBMITTED);
        stageRepository.save(stage);

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("REQUEST_CHANGES")
                .reviewerReason("") // blank reason
                .correctionExplanation("")
                .build();

        assertThrows(BadRequestException.class, () ->
                contractService.recordReviewerDecision(caseA.getId(), stage.getStageType().name(), decision, complianceReviewer.getEmail())
        );
    }

    @Test
    @DisplayName("Reviewer correction request rejected when stage is in invalid state (LOCKED)")
    public void testReviewerCorrectionRequest_InvalidStageStateRejected() {
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.BUSINESS_ADDRESS)
                .orElseThrow();
        stage.setStatus(VerificationStageStatus.LOCKED);
        stageRepository.save(stage);

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("REQUEST_CHANGES")
                .reviewerReason("Address document unreadable.")
                .build();

        assertThrows(Exception.class, () ->
                contractService.recordReviewerDecision(caseA.getId(), stage.getStageType().name(), decision, complianceReviewer.getEmail())
        );
    }

    @Test
    @DisplayName("Company user cannot record reviewer decisions (Authorization Boundary)")
    public void testUnauthorizedReviewerRejected_CompanyUserCannotActAsReviewer() {
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.TAX_IDENTIFICATION)
                .orElseThrow();
        stage.setStatus(VerificationStageStatus.SUBMITTED);
        stageRepository.save(stage);

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("REQUEST_CHANGES")
                .reviewerReason("Self-review attempt.")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                contractService.recordReviewerDecision(caseA.getId(), stage.getStageType().name(), decision, ownerA.getEmail())
        );
    }

    @Test
    @DisplayName("Correction visibility: Reviewer identity is redacted; ordinary recruiter rejected; tenant isolation enforced")
    public void testCorrectionVisibility_ReviewerIdentityRedacted_AndTenantIsolation() {
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.TAX_IDENTIFICATION)
                .orElseThrow();
        stage.setStatus(VerificationStageStatus.SUBMITTED);
        stageRepository.save(stage);

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("REQUEST_CHANGES")
                .category("TAX_IDENTIFIER_MISMATCH")
                .reviewerReason("PAN card copy is blurred.")
                .correctionExplanation("Re-upload a high-resolution scan of PAN card.")
                .requestedFields(List.of("taxId"))
                .build();
        contractService.recordReviewerDecision(caseA.getId(), stage.getStageType().name(), decision, complianceReviewer.getEmail());

        // Company Owner A views corrections
        List<CorrectionRequirementsResponse> requirements = contractService.getCorrectionRequirements(companyA.getId(), ownerA.getEmail());
        assertFalse(requirements.isEmpty());
        CorrectionRequirementsResponse req = requirements.get(0);
        // Reviewer email must NOT be leaked
        assertFalse(req.getReason().contains(complianceReviewer.getEmail()));

        // Ordinary recruiter without verification permissions cannot view corrections
        assertThrows(com.hyrrapp.common.exception.UnauthorizedException.class, () ->
                contractService.getCorrectionRequirements(companyA.getId(), recruiterA.getEmail())
        );

        // Tenant Isolation: Company Owner B receives only Company B's corrections (empty)
        List<CorrectionRequirementsResponse> bReqs = contractService.getCorrectionRequirements(companyB.getId(), ownerB.getEmail());
        assertTrue(bReqs.isEmpty());
    }

    @Test
    @DisplayName("Company Owner responds to correction request: Response notes recorded, status transitions to RESUBMITTED, audit logged")
    public void testCompanyCorrectionResponse_RecordedAndAudited() {
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.TAX_IDENTIFICATION)
                .orElseThrow();
        stage.setStatus(VerificationStageStatus.SUBMITTED);
        stageRepository.save(stage);

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("REQUEST_CHANGES")
                .category("TAX_IDENTIFIER_MISMATCH")
                .reviewerReason("Please confirm whether GST registration is active.")
                .correctionExplanation("Provide GSTIN or indicate exemption.")
                .build();
        contractService.recordReviewerDecision(caseA.getId(), stage.getStageType().name(), decision, complianceReviewer.getEmail());

        VerificationChangeRequest changeReq = changeRequestRepository.findByVerificationCaseIdAndStageTypeOrderByCreatedAtDesc(caseA.getId(), stage.getStageType()).get(0);
        assertEquals("OPEN", changeReq.getStatus());

        CorrectionResponseRequest responseReq = CorrectionResponseRequest.builder()
                .response("We are registered under GST; GSTIN 27AAACA1234A1Z5 is added and tax exemption does not apply.")
                .build();

        contractService.respondToCorrection(companyA.getId(), changeReq.getId(), responseReq, ownerA.getEmail());

        VerificationChangeRequest updatedReq = changeRequestRepository.findById(changeReq.getId()).orElseThrow();
        assertEquals("RESUBMITTED", updatedReq.getStatus());
        assertEquals("We are registered under GST; GSTIN 27AAACA1234A1Z5 is added and tax exemption does not apply.", updatedReq.getCompanyResponse());
        assertNotNull(updatedReq.getCompanyResponseAt());

        // Cross-company tenant isolation on response
        assertThrows(AccessDeniedException.class, () ->
                contractService.respondToCorrection(companyB.getId(), changeReq.getId(), responseReq, ownerB.getEmail())
        );

        // Audit event CORRECTION_RESPONSE_SAVED verified
        List<VerificationAuditEvent> audits = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        assertTrue(audits.stream().anyMatch(a -> "CORRECTION_RESPONSE_SAVED".equals(a.getAction())));
    }

    @Test
    @DisplayName("Document replacement preserves historical versions and records DOCUMENT_REPLACED audit event")
    public void testDocumentReplacementPreservesVersionHistory() {
        // Ensure stage is IN_PROGRESS and applicable so evidence can be attached
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.TAX_IDENTIFICATION)
                .orElseThrow();
        stage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stage.setApplicable(true);
        stageRepository.save(stage);

        // Upload initial document (v1)
        MockMultipartFile fileV1 = new MockMultipartFile("file", "pan_v1.pdf", "application/pdf",
                "%PDF-1.4 initial pan scan".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse docV1 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.PAN_CARD, fileV1, "TAX_IDENTIFICATION", ownerA.getEmail());
        assertEquals(1, docV1.getVersionNumber());
        assertFalse(docV1.isArchived());

        // Replace document with v2
        MockMultipartFile fileV2 = new MockMultipartFile("file", "pan_v2_hires.pdf", "application/pdf",
                "%PDF-1.4 hi-res pan scan replaced".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse docV2 = documentService.replaceDocument(docV1.getId(), fileV2, ownerA.getEmail());

        assertEquals(2, docV2.getVersionNumber());
        assertEquals(docV1.getDocumentType(), docV2.getDocumentType());
        assertFalse(docV2.isArchived());

        // Old version v1 is superseded / archived in repository
        VerificationDocument reloadedV1 = documentRepository.findById(docV1.getId()).orElseThrow();
        assertTrue(reloadedV1.isArchived());

        // Audit event DOCUMENT_REPLACED recorded
        List<VerificationAuditEvent> audits = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        assertTrue(audits.stream().anyMatch(a -> "DOCUMENT_REPLACED".equals(a.getAction())));
    }

    @Test
    @DisplayName("Resubmission validation: Missing required fields or missing declaration blocks resubmission")
    public void testResubmissionValidation_MissingRequirementsBlocked() {
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.TAX_IDENTIFICATION)
                .orElseThrow();
        stage.setStatus(VerificationStageStatus.ACTION_REQUIRED);
        stageRepository.save(stage);

        // Attempt resubmit with empty stage data (missing taxId)
        StageSubmissionRequest emptyReq = StageSubmissionRequest.builder()
                .stageKey(stage.getStageType().name())
                .stageData(new HashMap<>())
                .declarationAccepted(true)
                .build();

        assertThrows(BadRequestException.class, () ->
                contractService.submitVerificationStage(companyA.getId(), stage.getStageType().name(), emptyReq, ownerA.getEmail())
        );

        // Attempt resubmit with declaration unaccepted
        StageSubmissionRequest undeclaredReq = StageSubmissionRequest.builder()
                .stageKey(stage.getStageType().name())
                .stageData(new HashMap<>(Map.of("taxId", "AAACA1234A")))
                .declarationAccepted(false)
                .build();

        assertThrows(Exception.class, () ->
                contractService.submitVerificationStage(companyA.getId(), stage.getStageType().name(), undeclaredReq, ownerA.getEmail())
        );
    }

    @Test
    @DisplayName("Valid resubmission transitions stage to RESUBMITTED without automatically approving, and updates open change requests")
    public void testSuccessfulResubmission_TransitionsToResubmittedWithoutAutoApproval() {
        // Satisfy prerequisite stage COMPANY_IDENTITY
        VerificationStage idStage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.COMPANY_IDENTITY)
                .orElseThrow();
        idStage.setStatus(VerificationStageStatus.COMPLETED);
        stageRepository.save(idStage);

        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.TAX_IDENTIFICATION)
                .orElseThrow();
        stage.setStatus(VerificationStageStatus.ACTION_REQUIRED);
        stage.setApplicable(true);
        stageRepository.save(stage);

        // Create open change request
        VerificationChangeRequest changeReq = VerificationChangeRequest.builder()
                .verificationCase(caseA)
                .stageType(stage.getStageType())
                .status("OPEN")
                .category("DATA_MISMATCH")
                .reason("Tax ID required correction")
                .requestedFields("taxId")
                .requestedBy(complianceReviewer)
                .build();
        changeRequestRepository.save(changeReq);

        // Attach valid evidence document
        MockMultipartFile file = new MockMultipartFile("file", "pan_card.pdf", "application/pdf",
                "%PDF-1.4 pan card bytes".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse doc = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.PAN_CARD, file, "TAX_IDENTIFICATION", ownerA.getEmail());

        Map<String, Object> data = new HashMap<>();
        data.put("taxId", "AAACA1234A");
        data.put("gstin", "27AAACA1234A1Z5");

        StageSubmissionRequest submitReq = StageSubmissionRequest.builder()
                .stageKey(stage.getStageType().name())
                .stageData(data)
                .declarationAccepted(true)
                .submissionNotes("Updated PAN syntax and provided active GSTIN.")
                .evidenceDocumentIds(List.of(doc.getId()))
                .build();

        contractService.submitVerificationStage(companyA.getId(), stage.getStageType().name(), submitReq, ownerA.getEmail());

        VerificationStage reloadedStage = stageRepository.findById(stage.getId()).orElseThrow();
        // Resubmitted stage must NOT be auto-approved
        assertNotEquals(VerificationStageStatus.APPROVED, reloadedStage.getStatus());
        assertNotEquals(VerificationStageStatus.COMPLETED, reloadedStage.getStatus());
        assertEquals(VerificationStageStatus.RESUBMITTED, reloadedStage.getStatus());

        // Change request status must be updated to RESUBMITTED
        VerificationChangeRequest reloadedReq = changeRequestRepository.findById(changeReq.getId()).orElseThrow();
        assertEquals("RESUBMITTED", reloadedReq.getStatus());
        assertEquals("Updated PAN syntax and provided active GSTIN.", reloadedReq.getCompanyResponse());

        // Audit event STAGE_RESUBMITTED is present
        List<VerificationAuditEvent> audits = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        assertTrue(audits.stream().anyMatch(a -> "STAGE_RESUBMITTED".equals(a.getAction())));
    }

    @Test
    @DisplayName("Reviewer approves resubmitted stage: Stage transitions to COMPLETED, open change requests transition to RESOLVED")
    public void testReviewerApprovesResubmission_ResolvesChangeRequests() {
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.TAX_IDENTIFICATION)
                .orElseThrow();
        stage.setStatus(VerificationStageStatus.RESUBMITTED);
        stageRepository.save(stage);

        VerificationChangeRequest changeReq = VerificationChangeRequest.builder()
                .verificationCase(caseA)
                .stageType(stage.getStageType())
                .status("RESUBMITTED")
                .category("DATA_MISMATCH")
                .reason("Tax ID corrected")
                .requestedBy(complianceReviewer)
                .build();
        changeRequestRepository.save(changeReq);

        StageDecisionRequest approveDecision = StageDecisionRequest.builder()
                .decision("APPROVE")
                .reviewerReason("Resubmitted PAN and GSTIN verified successfully against statutory databases.")
                .build();

        contractService.recordReviewerDecision(caseA.getId(), stage.getStageType().name(), approveDecision, complianceReviewer.getEmail());

        VerificationStage approvedStage = stageRepository.findById(stage.getId()).orElseThrow();
        assertEquals(VerificationStageStatus.COMPLETED, approvedStage.getStatus());

        VerificationChangeRequest resolvedReq = changeRequestRepository.findById(changeReq.getId()).orElseThrow();
        assertEquals("RESOLVED", resolvedReq.getStatus());
        assertNotNull(resolvedReq.getResolvedAt());
    }
}
