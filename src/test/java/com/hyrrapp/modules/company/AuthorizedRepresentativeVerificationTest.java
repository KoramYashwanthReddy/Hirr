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
@DisplayName("Module 14: Authorized Representative Verification Integration Suite")
public class AuthorizedRepresentativeVerificationTest {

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
                .firstName("RepOwnerA").lastName("Enterprise").name("RepOwner Enterprise")
                .email("rep-owner-a-" + UUID.randomUUID() + "@enterprise.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        adminA = userRepository.save(User.builder()
                .firstName("RepAdminA").lastName("Enterprise").name("RepAdmin Enterprise")
                .email("rep-admin-a-" + UUID.randomUUID() + "@enterprise.com")
                .password("hash").role(Role.COMPANY_ADMIN).active(true).build());

        ownerB = userRepository.save(User.builder()
                .firstName("RepOwnerB").lastName("Competitor").name("RepOwner Competitor")
                .email("rep-owner-b-" + UUID.randomUUID() + "@competitor.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        complianceReviewer = userRepository.save(User.builder()
                .firstName("Compliance").lastName("RepOfficer").name("Compliance Officer")
                .email("compliance-rep-" + UUID.randomUUID() + "@hirrapp.com")
                .password("hash").role(Role.ADMIN).active(true).build());

        companyA = companyRepository.save(Company.builder()
                .name("Apex Global Technologies Pvt Ltd")
                .legalRegisteredName("Apex Global Technologies Private Limited")
                .businessRegistrationNo("U74999KA2021PTC145678")
                .taxIdEin("AAACA5678A")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .domain("apexglobal.com")
                .status("UNDER_VERIFICATION")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(ownerA).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(adminA).role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE).build());

        caseA = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-M14-A-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyA).ownerUser(ownerA)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.AUTHORIZED_REPRESENTATIVE).build());
        workflowEngine.initializeDefaultStages(caseA);
        completePrerequisites(caseA);

        companyB = companyRepository.save(Company.builder()
                .name("Competitor Corp")
                .legalRegisteredName("Competitor Corporation")
                .businessRegistrationNo("U99999MH2022PTC987654")
                .taxIdEin("BBBCB9999B")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .domain("competitor.com")
                .status("UNDER_VERIFICATION")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB).user(ownerB).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());

        caseB = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-M14-B-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyB).ownerUser(ownerB)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.AUTHORIZED_REPRESENTATIVE).build());
        workflowEngine.initializeDefaultStages(caseB);
        completePrerequisites(caseB);
    }

    /** Completes prerequisite stages: COMPANY_IDENTITY and BUSINESS_REGISTRATION */
    private void completePrerequisites(CompanyVerificationCase vCase) {
        List<String> prereqs = List.of("COMPANY_IDENTITY", "BUSINESS_REGISTRATION");
        for (String key : prereqs) {
            stageRepository.findByVerificationCaseIdAndStageKey(vCase.getId(), key).ifPresent(s -> {
                s.setStatus(VerificationStageStatus.COMPLETED);
                s.setApplicable(true);
                stageRepository.save(s);
            });
        }
    }

    // =========================================================================
    // 1. EVIDENCE MANAGEMENT (AUTHORIZATION_LETTER, BOARD_RESOLUTION, POWER_OF_ATTORNEY)
    // =========================================================================

    @Test
    @DisplayName("01. Evidence Upload: Attaches AUTHORIZATION_LETTER, BOARD_RESOLUTION, and POWER_OF_ATTORNEY")
    public void test01_uploadAuthorizationEvidenceSuccessfully() {
        VerificationStage repStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        repStage.setApplicable(true);
        stageRepository.save(repStage);

        MockMultipartFile letter = new MockMultipartFile("file", "loa.pdf", "application/pdf", "%PDF-1.4 LOA".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse res1 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.AUTHORIZATION_LETTER, letter, "AUTHORIZED_REPRESENTATIVE", ownerA.getEmail());

        assertNotNull(res1);
        assertEquals(VerificationDocumentStatus.SUBMITTED, res1.getStatus());
        assertEquals(VerificationDocumentType.AUTHORIZATION_LETTER, res1.getDocumentType());
        assertEquals(1, res1.getVersionNumber());
        assertEquals("AUTHORIZED_REPRESENTATIVE", res1.getStageKey());

        MockMultipartFile boardRes = new MockMultipartFile("file", "board_resolution.pdf", "application/pdf", "%PDF-1.4 RESOLUTION".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse res2 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.BOARD_RESOLUTION, boardRes, "AUTHORIZED_REPRESENTATIVE", ownerA.getEmail());

        assertNotNull(res2);
        assertEquals(VerificationDocumentType.BOARD_RESOLUTION, res2.getDocumentType());

        MockMultipartFile poa = new MockMultipartFile("file", "poa.pdf", "application/pdf", "%PDF-1.4 POA".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse res3 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.POWER_OF_ATTORNEY, poa, "AUTHORIZED_REPRESENTATIVE", ownerA.getEmail());

        assertNotNull(res3);
        assertEquals(VerificationDocumentType.POWER_OF_ATTORNEY, res3.getDocumentType());
    }

    @Test
    @DisplayName("02. Evidence Validation: Rejects unconfigured evidence categories for representative stage")
    public void test02_rejectsUnsupportedEvidenceForRepresentativeStage() {
        VerificationStage repStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        repStage.setApplicable(true);
        stageRepository.save(repStage);

        // Uploading GST document or EIN document to AUTHORIZED_REPRESENTATIVE must be rejected
        MockMultipartFile gstDoc = new MockMultipartFile("file", "gst.pdf", "application/pdf", "%PDF-1.4 GST".getBytes(StandardCharsets.UTF_8));
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.GST_DOCUMENT, gstDoc, "AUTHORIZED_REPRESENTATIVE", ownerA.getEmail()));
        assertTrue(ex.getMessage().contains("This evidence category is not configured for the selected stage"));
    }

    @Test
    @DisplayName("03. Evidence Versioning: Replacing authorization document increments version and sets parent ID")
    public void test03_replaceDocumentIncrementsVersion() {
        VerificationStage repStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        repStage.setApplicable(true);
        stageRepository.save(repStage);

        MockMultipartFile docV1 = new MockMultipartFile("file", "loa_v1.pdf", "application/pdf", "%PDF-1.4 V1".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse v1 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.AUTHORIZATION_LETTER, docV1, "AUTHORIZED_REPRESENTATIVE", ownerA.getEmail());
        assertEquals(1, v1.getVersionNumber());

        MockMultipartFile docV2 = new MockMultipartFile("file", "loa_v2.pdf", "application/pdf", "%PDF-1.4 V2".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse v2 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.AUTHORIZATION_LETTER, docV2, "AUTHORIZED_REPRESENTATIVE", ownerA.getEmail());
        assertEquals(2, v2.getVersionNumber());
        assertEquals(v1.getId(), v2.getParentDocumentId());
    }

    @Test
    @DisplayName("04. Document Integrity: Uploading evidence does NOT auto-approve document or stage")
    public void test04_uploadDoesNotAutoApprove() {
        VerificationStage repStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        repStage.setApplicable(true);
        stageRepository.save(repStage);

        MockMultipartFile doc = new MockMultipartFile("file", "board_res.pdf", "application/pdf", "%PDF-1.4 RES".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse res = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.BOARD_RESOLUTION, doc, "AUTHORIZED_REPRESENTATIVE", ownerA.getEmail());

        assertNotEquals(VerificationDocumentStatus.APPROVED, res.getStatus());
        assertEquals(VerificationDocumentStatus.SUBMITTED, res.getStatus());

        VerificationStage refreshed = stageRepository.findById(repStage.getId()).orElseThrow();
        assertNotEquals(VerificationStageStatus.APPROVED, refreshed.getStatus());
    }

    // =========================================================================
    // 2. STAGE SUBMISSION WORKFLOW
    // =========================================================================

    @Test
    @DisplayName("05. Stage Submission: Submits valid representative details and updates state to SUBMITTED")
    public void test05_submitRepresentativeStageSuccessfully() {
        VerificationStage repStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        repStage.setApplicable(true);
        stageRepository.save(repStage);

        MockMultipartFile doc = new MockMultipartFile("file", "loa.pdf", "application/pdf", "%PDF-1.4 LOA".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.AUTHORIZATION_LETTER, doc, "AUTHORIZED_REPRESENTATIVE", ownerA.getEmail());

        Map<String, Object> stageData = new HashMap<>();
        stageData.put("representativeName", "Jane Doe");
        stageData.put("designation", "Director & Chief Executive Officer");
        stageData.put("officialEmail", "jane.doe@apexglobal.com");
        stageData.put("authorizationType", "BOARD_RESOLUTION");
        stageData.put("contactNumber", "+1-555-0199");

        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("AUTHORIZED_REPRESENTATIVE")
                .declarationAccepted(true)
                .submissionNotes("Submitted board-authorized representative details.")
                .stageData(stageData)
                .build();

        StageSubmissionResponse response = contractService.submitVerificationStage(companyA.getId(), "AUTHORIZED_REPRESENTATIVE", request, ownerA.getEmail());

        assertNotNull(response);
        assertEquals("SUBMITTED", response.getStatus());
        assertFalse(response.isAutoApproved());
    }

    @Test
    @DisplayName("06. Entity Synchronization: Submitting representative stage syncs primary contact on Company")
    public void test06_submissionUpdatesCompanyPrimaryContact() {
        VerificationStage repStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        repStage.setApplicable(true);
        stageRepository.save(repStage);

        MockMultipartFile doc = new MockMultipartFile("file", "loa.pdf", "application/pdf", "%PDF-1.4 LOA".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.AUTHORIZATION_LETTER, doc, "AUTHORIZED_REPRESENTATIVE", ownerA.getEmail());

        Map<String, Object> stageData = new HashMap<>();
        stageData.put("representativeName", "Dr. Alexander Wright");
        stageData.put("designation", "Managing Partner");
        stageData.put("officialEmail", "alexander.wright@apexglobal.com");
        stageData.put("authorizationType", "PARTNERSHIP_DEED");
        stageData.put("contactNumber", "+91 9876543210");

        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("AUTHORIZED_REPRESENTATIVE")
                .declarationAccepted(true)
                .stageData(stageData)
                .build();

        contractService.submitVerificationStage(companyA.getId(), "AUTHORIZED_REPRESENTATIVE", request, ownerA.getEmail());

        Company refreshedCompany = companyRepository.findById(companyA.getId()).orElseThrow();
        assertEquals("Dr. Alexander Wright", refreshedCompany.getContactPersonName());
        assertEquals("Managing Partner", refreshedCompany.getContactJobTitle());
        assertEquals("alexander.wright@apexglobal.com", refreshedCompany.getContactEmail());
        assertEquals("+91 9876543210", refreshedCompany.getContactPhone());
    }

    @Test
    @DisplayName("07. Prerequisite Enforcement: Rejects submission when BUSINESS_REGISTRATION is incomplete")
    public void test07_rejectsSubmissionWhenPrerequisitesIncomplete() {
        // Reset BUSINESS_REGISTRATION to NOT_STARTED
        VerificationStage bizReg = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_REGISTRATION").orElseThrow();
        bizReg.setStatus(VerificationStageStatus.NOT_STARTED);
        stageRepository.save(bizReg);

        VerificationStage repStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageRepository.save(repStage);

        MockMultipartFile doc = new MockMultipartFile("file", "loa.pdf", "application/pdf", "%PDF-1.4 LOA".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.AUTHORIZATION_LETTER, doc, "AUTHORIZED_REPRESENTATIVE", ownerA.getEmail());

        Map<String, Object> stageData = Map.of(
                "representativeName", "Jane Doe",
                "designation", "Director",
                "officialEmail", "jane.doe@apexglobal.com",
                "authorizationType", "BOARD_RESOLUTION"
        );

        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("AUTHORIZED_REPRESENTATIVE")
                .declarationAccepted(true)
                .stageData(stageData)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                contractService.submitVerificationStage(companyA.getId(), "AUTHORIZED_REPRESENTATIVE", request, ownerA.getEmail()));
        assertTrue(ex.getMessage().contains("Prerequisite stage"));
        assertTrue(ex.getMessage().contains("BUSINESS_REGISTRATION"));
    }

    @Test
    @DisplayName("08. Semantic Validation: Rejects submission with invalid representative fields")
    public void test08_rejectsSubmissionWithInvalidRepresentativeDetails() {
        VerificationStage repStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        repStage.setApplicable(true);
        stageRepository.save(repStage);

        MockMultipartFile doc = new MockMultipartFile("file", "loa.pdf", "application/pdf", "%PDF-1.4 LOA".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.AUTHORIZATION_LETTER, doc, "AUTHORIZED_REPRESENTATIVE", ownerA.getEmail());

        // Malformed email
        Map<String, Object> stageData = Map.of(
                "representativeName", "Jane Doe",
                "designation", "Director",
                "officialEmail", "invalid-email",
                "authorizationType", "BOARD_RESOLUTION"
        );

        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("AUTHORIZED_REPRESENTATIVE")
                .declarationAccepted(true)
                .stageData(stageData)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                contractService.submitVerificationStage(companyA.getId(), "AUTHORIZED_REPRESENTATIVE", request, ownerA.getEmail()));
        assertTrue(ex.getMessage().contains("Invalid representative email address format"));
    }

    // =========================================================================
    // 3. REVIEWER DECISION & CORRECTION WORKFLOW
    // =========================================================================

    @Test
    @DisplayName("09. Reviewer Workflow: Authorized reviewer approves AUTHORIZED_REPRESENTATIVE stage")
    public void test09_reviewerApproval() {
        VerificationStage repStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStage.setStatus(VerificationStageStatus.SUBMITTED);
        repStage.setApplicable(true);
        stageRepository.save(repStage);

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("APPROVE_STAGE")
                .reviewerReason("Board resolution and identity of director verified against MCA records.")
                .internalNotes("Verified with statutory filing form DIR-12.")
                .build();

        StageExecutionDto result = contractService.recordReviewerDecision(companyA.getId(), "AUTHORIZED_REPRESENTATIVE", decision, complianceReviewer.getEmail());
        assertEquals("COMPLETED", result.getStatus());
    }

    @Test
    @DisplayName("10. Activation Boundary: Approving representative stage does NOT activate company prematurely")
    public void test10_stageApprovalDoesNotActivateCompanyPrematurely() {
        VerificationStage repStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStage.setStatus(VerificationStageStatus.SUBMITTED);
        repStage.setApplicable(true);
        stageRepository.save(repStage);

        // Stages like BUSINESS_ADDRESS, FINAL_REVIEW, and DECISION_ACTIVATION are still pending
        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("APPROVE_STAGE")
                .reviewerReason("Authorized representative verified.")
                .build();

        contractService.recordReviewerDecision(companyA.getId(), "AUTHORIZED_REPRESENTATIVE", decision, complianceReviewer.getEmail());

        Company refreshedCompany = companyRepository.findById(companyA.getId()).orElseThrow();
        // Status must NOT be ACTIVE
        assertNotEquals("ACTIVE", refreshedCompany.getStatus());
        assertEquals("UNDER_VERIFICATION", refreshedCompany.getStatus());
    }

    @Test
    @DisplayName("11. Reviewer Workflow: Correction request and applicant resubmission")
    public void test11_reviewerCorrectionAndResubmission() {
        VerificationStage repStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStage.setStatus(VerificationStageStatus.SUBMITTED);
        repStage.setApplicable(true);
        stageRepository.save(repStage);

        // Reviewer requests corrections
        StageDecisionRequest correction = StageDecisionRequest.builder()
                .decision("REQUEST_CORRECTIONS")
                .reviewerReason("Please provide a certified board resolution with official corporate seal.")
                .correctionExplanation("Letterhead authorization lacks board resolution date and corporate seal.")
                .requestedFields(List.of("authorizationType"))
                .build();

        StageExecutionDto result = contractService.recordReviewerDecision(companyA.getId(), "AUTHORIZED_REPRESENTATIVE", correction, complianceReviewer.getEmail());
        assertEquals("ACTION_REQUIRED", result.getStatus());

        // Applicant retrieves correction requirements
        List<CorrectionRequirementsResponse> corrections = contractService.getCorrectionRequirements(companyA.getId(), ownerA.getEmail());
        assertFalse(corrections.isEmpty());
        assertTrue(corrections.stream().anyMatch(c -> "AUTHORIZED_REPRESENTATIVE".equalsIgnoreCase(c.getStageKey())));

        // Applicant uploads certified board resolution
        MockMultipartFile sealedRes = new MockMultipartFile("file", "sealed_resolution.pdf", "application/pdf", "%PDF-1.4 SEALED".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.BOARD_RESOLUTION, sealedRes, "AUTHORIZED_REPRESENTATIVE", ownerA.getEmail());

        Map<String, Object> resubmitData = Map.of(
                "representativeName", "Jane Doe",
                "designation", "Managing Director",
                "officialEmail", "jane.doe@apexglobal.com",
                "authorizationType", "BOARD_RESOLUTION"
        );
        StageSubmissionRequest resubmit = StageSubmissionRequest.builder()
                .stageKey("AUTHORIZED_REPRESENTATIVE")
                .declarationAccepted(true)
                .submissionNotes("Uploaded sealed board resolution.")
                .stageData(resubmitData)
                .build();

        StageSubmissionResponse resubmitResponse = contractService.submitVerificationStage(companyA.getId(), "AUTHORIZED_REPRESENTATIVE", resubmit, ownerA.getEmail());
        assertEquals("RESUBMITTED", resubmitResponse.getStatus());
    }

    // =========================================================================
    // 4. SECURITY & TENANT ISOLATION
    // =========================================================================

    @Test
    @DisplayName("12. Anti-Self-Approval: Company Owner cannot approve their own representative verification")
    public void test12_antiSelfApprovalEnforced() {
        VerificationStage repStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStage.setStatus(VerificationStageStatus.SUBMITTED);
        repStage.setApplicable(true);
        stageRepository.save(repStage);

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("APPROVE_STAGE")
                .reviewerReason("Self approval attempt")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                contractService.recordReviewerDecision(companyA.getId(), "AUTHORIZED_REPRESENTATIVE", decision, ownerA.getEmail()));
    }

    @Test
    @DisplayName("13. Tenant Isolation: User B cannot upload evidence to Company A's representative stage")
    public void test13_tenantIsolationBlocksCrossCompanyUpload() {
        VerificationStage repStageA = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStageA.setStatus(VerificationStageStatus.IN_PROGRESS);
        repStageA.setApplicable(true);
        stageRepository.save(repStageA);

        MockMultipartFile exploitDoc = new MockMultipartFile("file", "exploit.pdf", "application/pdf", "%PDF-1.4 EXPLOIT".getBytes(StandardCharsets.UTF_8));

        assertThrows(UnauthorizedException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.AUTHORIZATION_LETTER, exploitDoc, "AUTHORIZED_REPRESENTATIVE", ownerB.getEmail()));
    }

    @Test
    @DisplayName("14. Tenant Isolation: User B cannot submit Company A's representative stage")
    public void test14_tenantIsolationBlocksCrossCompanySubmission() {
        VerificationStage repStageA = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "AUTHORIZED_REPRESENTATIVE").orElseThrow();
        repStageA.setStatus(VerificationStageStatus.IN_PROGRESS);
        repStageA.setApplicable(true);
        stageRepository.save(repStageA);

        Map<String, Object> data = Map.of(
                "representativeName", "Hostile Takeover",
                "designation", "Director",
                "officialEmail", "hostile@competitor.com",
                "authorizationType", "BOARD_RESOLUTION"
        );
        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("AUTHORIZED_REPRESENTATIVE")
                .declarationAccepted(true)
                .stageData(data)
                .build();

        assertThrows(AccessDeniedException.class, () ->
                contractService.submitVerificationStage(companyA.getId(), "AUTHORIZED_REPRESENTATIVE", request, ownerB.getEmail()));
    }
}
