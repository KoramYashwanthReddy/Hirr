package com.hyrrapp.modules.company;

import com.fasterxml.jackson.databind.ObjectMapper;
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
@DisplayName("Module 15: Business Address & Supporting Evidence Integration Suite")
public class BusinessAddressVerificationTest {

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

    @Autowired
    private ObjectMapper objectMapper;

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
                .firstName("AddressOwnerA").lastName("Enterprise").name("AddressOwner Enterprise")
                .email("addr-owner-a-" + UUID.randomUUID() + "@enterprise.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        adminA = userRepository.save(User.builder()
                .firstName("AddressAdminA").lastName("Enterprise").name("AddressAdmin Enterprise")
                .email("addr-admin-a-" + UUID.randomUUID() + "@enterprise.com")
                .password("hash").role(Role.COMPANY_ADMIN).active(true).build());

        ownerB = userRepository.save(User.builder()
                .firstName("AddressOwnerB").lastName("Competitor").name("AddressOwner Competitor")
                .email("addr-owner-b-" + UUID.randomUUID() + "@competitor.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        complianceReviewer = userRepository.save(User.builder()
                .firstName("Compliance").lastName("AddressOfficer").name("Compliance Officer")
                .email("compliance-addr-" + UUID.randomUUID() + "@hirrapp.com")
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
                .caseNumber("HIRR-M15-A-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyA).ownerUser(ownerA)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.BUSINESS_ADDRESS).build());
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
                .caseNumber("HIRR-M15-B-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyB).ownerUser(ownerB)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.BUSINESS_ADDRESS).build());
        workflowEngine.initializeDefaultStages(caseB);
        completePrerequisites(caseB);
    }

    /** Completes prerequisite stages: COMPANY_IDENTITY, BUSINESS_REGISTRATION */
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
    // 1. EVIDENCE MANAGEMENT & UPLOAD
    // =========================================================================

    @Test
    @DisplayName("01. Evidence Upload: Attaches PROOF_OF_BUSINESS_ADDRESS, UTILITY_BILL, and COMMERCIAL_LEASE_AGREEMENT")
    public void test01_uploadAddressEvidenceSuccessfully() {
        VerificationStage addressStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_ADDRESS").orElseThrow();
        addressStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        addressStage.setApplicable(true);
        stageRepository.save(addressStage);

        MockMultipartFile utilBill = new MockMultipartFile("file", "electricity_bill.pdf", "application/pdf", "%PDF-1.4 ELECTRICITY".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse res1 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.UTILITY_BILL, utilBill, "BUSINESS_ADDRESS", ownerA.getEmail());

        assertNotNull(res1);
        assertEquals(VerificationDocumentStatus.SUBMITTED, res1.getStatus());
        assertEquals(VerificationDocumentType.UTILITY_BILL, res1.getDocumentType());
        assertEquals(1, res1.getVersionNumber());
        assertEquals("BUSINESS_ADDRESS", res1.getStageKey());

        MockMultipartFile lease = new MockMultipartFile("file", "commercial_lease.pdf", "application/pdf", "%PDF-1.4 LEASE".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse res2 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.COMMERCIAL_LEASE_AGREEMENT, lease, "BUSINESS_ADDRESS", ownerA.getEmail());

        assertNotNull(res2);
        assertEquals(VerificationDocumentType.COMMERCIAL_LEASE_AGREEMENT, res2.getDocumentType());

        MockMultipartFile addressProof = new MockMultipartFile("file", "address_proof.pdf", "application/pdf", "%PDF-1.4 ADDRESS".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse res3 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.PROOF_OF_BUSINESS_ADDRESS, addressProof, "BUSINESS_ADDRESS", ownerA.getEmail());

        assertNotNull(res3);
        assertEquals(VerificationDocumentType.PROOF_OF_BUSINESS_ADDRESS, res3.getDocumentType());
    }

    @Test
    @DisplayName("02. Evidence Validation: Rejects unconfigured evidence categories for address stage")
    public void test02_rejectsUnsupportedEvidenceForAddressStage() {
        VerificationStage addressStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_ADDRESS").orElseThrow();
        addressStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageRepository.save(addressStage);

        MockMultipartFile boardRes = new MockMultipartFile("file", "board_res.pdf", "application/pdf", "%PDF-1.4 BOARD".getBytes(StandardCharsets.UTF_8));

        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.BOARD_RESOLUTION, boardRes, "BUSINESS_ADDRESS", ownerA.getEmail())
        );
    }

    @Test
    @DisplayName("03. Evidence Upload: Uploading a document does not auto-approve the address stage")
    public void test03_uploadDoesNotAutoApproveStage() {
        VerificationStage addressStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_ADDRESS").orElseThrow();
        addressStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageRepository.save(addressStage);

        MockMultipartFile bill = new MockMultipartFile("file", "water_bill.pdf", "application/pdf", "%PDF-1.4 WATER".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.UTILITY_BILL, bill, "BUSINESS_ADDRESS", ownerA.getEmail());

        VerificationStage reloaded = stageRepository.findById(addressStage.getId()).orElseThrow();
        assertNotEquals(VerificationStageStatus.APPROVED, reloaded.getStatus());
        assertNotEquals(VerificationStageStatus.COMPLETED, reloaded.getStatus());
        assertEquals(VerificationStageStatus.IN_PROGRESS, reloaded.getStatus());
    }

    @Test
    @DisplayName("04. Evidence Versioning: Uploading replacement evidence tracks version history and supports archival")
    public void test04_documentReplacementArchivesPreviousVersion() {
        VerificationStage addressStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_ADDRESS").orElseThrow();
        addressStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageRepository.save(addressStage);

        MockMultipartFile docV1 = new MockMultipartFile("file", "bill_v1.pdf", "application/pdf", "%PDF-1.4 BILL V1".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse v1 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.UTILITY_BILL, docV1, "BUSINESS_ADDRESS", ownerA.getEmail());

        MockMultipartFile docV2 = new MockMultipartFile("file", "bill_v2.pdf", "application/pdf", "%PDF-1.4 BILL V2".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse v2 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.UTILITY_BILL, docV2, "BUSINESS_ADDRESS", ownerA.getEmail());

        assertEquals(1, v1.getVersionNumber());
        assertEquals(2, v2.getVersionNumber());

        documentService.deleteDocument(v1.getId(), ownerA.getEmail());
        VerificationDocument archivedV1 = documentRepository.findById(v1.getId()).orElseThrow();
        assertTrue(archivedV1.isArchived());
    }

    // =========================================================================
    // 2. DRAFT SAVE AND RELOAD
    // =========================================================================

    @Test
    @DisplayName("05. Draft Save: Saves address draft payload and retrieves it intact")
    public void test05_saveDraftAddressPersistsSuccessfully() throws Exception {
        VerificationStage addressStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_ADDRESS").orElseThrow();
        addressStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        addressStage.setApplicable(true);
        stageRepository.save(addressStage);

        Map<String, Object> draft = new HashMap<>();
        draft.put("addressLine1", "100 Innovation Way, Tech Park");
        draft.put("addressLine2", "Suite 400, 4th Floor");
        draft.put("city", "Bengaluru");
        draft.put("state", "Karnataka");
        draft.put("country", "India");
        draft.put("postalCode", "560103");
        draft.put("premisesType", "LEASED");

        String stageDataJson = objectMapper.writeValueAsString(draft);
        StageExecutionDto res = stateMachineService.saveStageData(companyA.getId(), "BUSINESS_ADDRESS", stageDataJson, ownerA.getEmail());

        assertNotNull(res);
        assertEquals("BUSINESS_ADDRESS", res.getStageKey());

        StageExecutionDto details = stateMachineService.getStageDetails(companyA.getId(), "BUSINESS_ADDRESS", ownerA.getEmail());
        assertNotNull(details.getStageDataMap());
        assertEquals("100 Innovation Way, Tech Park", details.getStageDataMap().get("addressLine1"));
        assertEquals("Suite 400, 4th Floor", details.getStageDataMap().get("addressLine2"));
        assertEquals("560103", details.getStageDataMap().get("postalCode"));
    }

    // =========================================================================
    // 3. STAGE SUBMISSION AND VALIDATION
    // =========================================================================

    @Test
    @DisplayName("06. Stage Submission: Fails when required address fields are missing")
    public void test06_submitMissingFieldsFails() {
        VerificationStage addressStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_ADDRESS").orElseThrow();
        addressStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        addressStage.setApplicable(true);
        stageRepository.save(addressStage);

        MockMultipartFile bill = new MockMultipartFile("file", "electricity_bill.pdf", "application/pdf", "%PDF-1.4 ELECTRICITY".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.UTILITY_BILL, bill, "BUSINESS_ADDRESS", ownerA.getEmail());

        StageSubmissionRequest req = StageSubmissionRequest.builder()
                .stageKey("BUSINESS_ADDRESS")
                .declarationAccepted(true)
                .stageData(Map.of("addressLine1", "100 Innovation Way")) // missing city, state, country, postalCode
                .build();

        assertThrows(BadRequestException.class, () ->
                contractService.submitVerificationStage(companyA.getId(), "BUSINESS_ADDRESS", req, ownerA.getEmail())
        );
    }

    @Test
    @DisplayName("07. Stage Submission: Fails when postal code format is invalid for jurisdiction")
    public void test07_submitInvalidPostalCodeFails() {
        VerificationStage addressStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_ADDRESS").orElseThrow();
        addressStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        addressStage.setApplicable(true);
        stageRepository.save(addressStage);

        MockMultipartFile bill = new MockMultipartFile("file", "electricity_bill.pdf", "application/pdf", "%PDF-1.4 ELECTRICITY".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.UTILITY_BILL, bill, "BUSINESS_ADDRESS", ownerA.getEmail());

        StageSubmissionRequest req = StageSubmissionRequest.builder()
                .stageKey("BUSINESS_ADDRESS")
                .declarationAccepted(true)
                .stageData(Map.of(
                        "addressLine1", "100 Innovation Way",
                        "city", "Bengaluru",
                        "state", "Karnataka",
                        "country", "India",
                        "postalCode", "012345" // Invalid: Indian PIN cannot start with 0
                ))
                .build();

        assertThrows(BadRequestException.class, () ->
                contractService.submitVerificationStage(companyA.getId(), "BUSINESS_ADDRESS", req, ownerA.getEmail())
        );
    }

    @Test
    @DisplayName("08. Stage Submission: Fails when required supporting evidence is missing")
    public void test08_submitWithoutEvidenceFails() {
        VerificationStage addressStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_ADDRESS").orElseThrow();
        addressStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        addressStage.setApplicable(true);
        stageRepository.save(addressStage);

        StageSubmissionRequest req = StageSubmissionRequest.builder()
                .stageKey("BUSINESS_ADDRESS")
                .declarationAccepted(true)
                .stageData(Map.of(
                        "addressLine1", "100 Innovation Way",
                        "city", "Bengaluru",
                        "state", "Karnataka",
                        "country", "India",
                        "postalCode", "560103"
                ))
                .build();

        assertThrows(BadRequestException.class, () ->
                contractService.submitVerificationStage(companyA.getId(), "BUSINESS_ADDRESS", req, ownerA.getEmail())
        );
    }

    @Test
    @DisplayName("09. Stage Submission: Successfully submits valid address and synchronizes to Company")
    public void test09_validAddressSubmissionSyncsCompany() {
        VerificationStage addressStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_ADDRESS").orElseThrow();
        addressStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        addressStage.setApplicable(true);
        stageRepository.save(addressStage);

        MockMultipartFile bill = new MockMultipartFile("file", "electricity_bill.pdf", "application/pdf", "%PDF-1.4 ELECTRICITY".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.UTILITY_BILL, bill, "BUSINESS_ADDRESS", ownerA.getEmail());

        Map<String, Object> data = new HashMap<>();
        data.put("addressLine1", "100 Innovation Way");
        data.put("addressLine2", "Suite 400");
        data.put("city", "Bengaluru");
        data.put("state", "Karnataka");
        data.put("country", "India");
        data.put("postalCode", "560103");
        data.put("premisesType", "LEASED");

        StageSubmissionRequest req = StageSubmissionRequest.builder()
                .stageKey("BUSINESS_ADDRESS")
                .declarationAccepted(true)
                .submissionNotes("Registered office utility bill attached.")
                .stageData(data)
                .build();

        StageSubmissionResponse res = contractService.submitVerificationStage(companyA.getId(), "BUSINESS_ADDRESS", req, ownerA.getEmail());

        assertNotNull(res);
        assertEquals("SUBMITTED", res.getStatus());

        Company updatedCompany = companyRepository.findById(companyA.getId()).orElseThrow();
        assertEquals("100 Innovation Way, Suite 400", updatedCompany.getAddress());
        assertEquals("Bengaluru", updatedCompany.getCity());
        assertEquals("Karnataka", updatedCompany.getState());
        assertEquals("India", updatedCompany.getCountry());
    }

    @Test
    @DisplayName("10. Stage Submission: Respects prerequisites (fails if BUSINESS_REGISTRATION is incomplete)")
    public void test10_prerequisiteCheckEnforced() {
        // Reset BUSINESS_REGISTRATION to NOT_STARTED
        VerificationStage regStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_REGISTRATION").orElseThrow();
        regStage.setStatus(VerificationStageStatus.NOT_STARTED);
        stageRepository.save(regStage);

        VerificationStage addressStage = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_ADDRESS").orElseThrow();
        addressStage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageRepository.save(addressStage);

        MockMultipartFile bill = new MockMultipartFile("file", "electricity_bill.pdf", "application/pdf", "%PDF-1.4 ELECTRICITY".getBytes(StandardCharsets.UTF_8));
        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.UTILITY_BILL, bill, "BUSINESS_ADDRESS", ownerA.getEmail());

        StageSubmissionRequest req = StageSubmissionRequest.builder()
                .stageKey("BUSINESS_ADDRESS")
                .declarationAccepted(true)
                .stageData(Map.of(
                        "addressLine1", "100 Innovation Way",
                        "city", "Bengaluru",
                        "state", "Karnataka",
                        "country", "India",
                        "postalCode", "560103"
                ))
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                contractService.submitVerificationStage(companyA.getId(), "BUSINESS_ADDRESS", req, ownerA.getEmail())
        );
        assertTrue(ex.getMessage().contains("Prerequisite stage") || ex.getMessage().contains("BUSINESS_REGISTRATION"));
    }

    // =========================================================================
    // 4. REVIEWER WORKFLOW (APPROVAL, CORRECTION, REJECTION)
    // =========================================================================

    @Test
    @DisplayName("11. Reviewer Workflow: Approve marks stage COMPLETED without auto-approving company")
    public void test11_reviewerApproveStage() {
        test09_validAddressSubmissionSyncsCompany();

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("APPROVE_STAGE")
                .reviewerReason("Business premises utility bill verified against municipal tax register.")
                .build();

        StageExecutionDto approvedStage = contractService.recordReviewerDecision(companyA.getId(), "BUSINESS_ADDRESS", decision, complianceReviewer.getEmail());

        assertEquals("COMPLETED", approvedStage.getStatus());

        Company company = companyRepository.findById(companyA.getId()).orElseThrow();
        assertNotEquals("ACTIVE", company.getStatus());
        assertEquals("UNDER_VERIFICATION", company.getStatus());
    }

    @Test
    @DisplayName("12. Reviewer Workflow: Request correction transitions stage to ACTION_REQUIRED")
    public void test12_reviewerRequestCorrection() {
        test09_validAddressSubmissionSyncsCompany();

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("REQUEST_CORRECTIONS")
                .reviewerReason("Utility bill is older than 3 months. Please upload a recent bill.")
                .correctionExplanation("Submit an electricity or water bill dated within the last 90 days.")
                .requestedFields(List.of("UTILITY_BILL"))
                .build();

        StageExecutionDto stage = contractService.recordReviewerDecision(companyA.getId(), "BUSINESS_ADDRESS", decision, complianceReviewer.getEmail());

        assertEquals("ACTION_REQUIRED", stage.getStatus());

        List<CorrectionRequirementsResponse> corrections = contractService.getCorrectionRequirements(companyA.getId(), ownerA.getEmail());
        assertFalse(corrections.isEmpty());
        assertTrue(corrections.stream().anyMatch(c -> "BUSINESS_ADDRESS".equalsIgnoreCase(c.getStageKey())));
    }

    @Test
    @DisplayName("13. Reviewer Workflow: Reject marks stage REJECTED")
    public void test13_reviewerRejectStage() {
        test09_validAddressSubmissionSyncsCompany();
        caseA.setStatus(VerificationCaseStatus.UNDER_REVIEW);
        caseRepository.save(caseA);

        StageDecisionRequest decision = StageDecisionRequest.builder()
                .decision("REJECT_STAGE")
                .reviewerReason("Premises address identified as residential apartment without commercial lease permit.")
                .build();

        StageExecutionDto stage = contractService.recordReviewerDecision(companyA.getId(), "BUSINESS_ADDRESS", decision, complianceReviewer.getEmail());

        assertEquals("REJECTED", stage.getStatus());
    }

    // =========================================================================
    // 5. TENANT ISOLATION AND ACCESS CONTROL
    // =========================================================================

    @Test
    @DisplayName("14. Tenant Isolation: User B cannot upload evidence to Company A's address stage")
    public void test14_tenantIsolationEnforced() {
        VerificationStage addressStageA = stageRepository.findByVerificationCaseIdAndStageKey(caseA.getId(), "BUSINESS_ADDRESS").orElseThrow();
        addressStageA.setStatus(VerificationStageStatus.IN_PROGRESS);
        addressStageA.setApplicable(true);
        stageRepository.save(addressStageA);

        MockMultipartFile exploitDoc = new MockMultipartFile("file", "exploit_bill.pdf", "application/pdf", "%PDF-1.4 EXPLOIT".getBytes(StandardCharsets.UTF_8));

        assertThrows(UnauthorizedException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.UTILITY_BILL, exploitDoc, "BUSINESS_ADDRESS", ownerB.getEmail())
        );

        // User B cannot submit Company A's address stage
        Map<String, Object> data = Map.of(
                "addressLine1", "Hostile Address",
                "city", "Bengaluru",
                "state", "Karnataka",
                "country", "India",
                "postalCode", "560103"
        );
        StageSubmissionRequest request = StageSubmissionRequest.builder()
                .stageKey("BUSINESS_ADDRESS")
                .declarationAccepted(true)
                .stageData(data)
                .build();

        assertThrows(AccessDeniedException.class, () ->
                contractService.submitVerificationStage(companyA.getId(), "BUSINESS_ADDRESS", request, ownerB.getEmail())
        );
    }
}
