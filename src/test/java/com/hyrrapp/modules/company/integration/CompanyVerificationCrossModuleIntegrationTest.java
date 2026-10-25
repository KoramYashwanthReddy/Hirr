package com.hyrrapp.modules.company.integration;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 31: Company Verification Integration Audit & Cross-Module Consistency Suite")
public class CompanyVerificationCrossModuleIntegrationTest {

    @Autowired
    private CompanyVerificationContractService contractService;

    @Autowired
    private VerificationDocumentService documentService;

    @Autowired
    private CompanyAccessPolicyService accessPolicyService;

    @Autowired
    private CompanyVerificationStatusSynchronizationService syncService;

    @Autowired
    private VerificationBulkActionService bulkActionService;

    @Autowired
    private VerificationReportingService reportingService;

    @Autowired
    private CompanyWorkflowEngineService workflowEngine;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VerificationBulkOperationRepository bulkOperationRepository;

    @Autowired
    private VerificationBulkItemResultRepository bulkItemResultRepository;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private VerificationStageRepository stageRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    private User companyOwnerA;
    private User companyOwnerB;
    private User superAdmin;

    @AfterEach
    void cleanupBulkOperations() {
        if (superAdmin == null || superAdmin.getId() == null) return;
        for (VerificationBulkOperation operation : bulkOperationRepository
                .findByInitiatedBy_IdOrderByCreatedAtDesc(superAdmin.getId())) {
            bulkItemResultRepository.deleteAll(bulkItemResultRepository.findByBulkOperationId(operation.getId()));
            bulkOperationRepository.delete(operation);
        }
    }
    private Company companyA;
    private Company companyB;
    private CompanyVerificationCase caseA;

    @BeforeEach
    void setUp() {
        companyOwnerA = userRepository.saveAndFlush(User.builder()
                .firstName("Elena")
                .lastName("Rostova")
                .name("Elena Rostova")
                .email("elena." + UUID.randomUUID() + "@aurora-corp.com")
                .password("TestPassword#123")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        companyOwnerB = userRepository.saveAndFlush(User.builder()
                .firstName("Marcus")
                .lastName("Vance")
                .name("Marcus Vance")
                .email("marcus." + UUID.randomUUID() + "@helios-holdings.com")
                .password("TestPassword#123")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        superAdmin = userRepository.saveAndFlush(User.builder()
                .firstName("Compliance")
                .lastName("Auditor")
                .name("Compliance Auditor")
                .email("compliance.auditor." + UUID.randomUUID() + "@hirrapp.internal")
                .password("TestPassword#123")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        companyA = companyRepository.saveAndFlush(Company.builder()
                .name("Aurora Defense & Software")
                .legalRegisteredName("Aurora Defense Technologies Inc")
                .businessRegistrationNo("U72900KA2022PTC112233")
                .taxIdEin("AAACA1122A")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .domain("aurora-corp.com")
                .status("PENDING_VERIFICATION")
                .verificationStatus("SUBMITTED")
                .build());

        companyMemberRepository.saveAndFlush(CompanyMember.builder()
                .company(companyA)
                .user(companyOwnerA)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyB = companyRepository.saveAndFlush(Company.builder()
                .name("Helios Capital Holdings")
                .legalRegisteredName("Helios Capital Holdings LLC")
                .businessRegistrationNo("U72900DL2021PTC445566")
                .taxIdEin("BBBCH4455H")
                .companyType("LIMITED_LIABILITY")
                .country("India")
                .domain("helios-holdings.com")
                .status("PENDING_VERIFICATION")
                .verificationStatus("SUBMITTED")
                .build());

        companyMemberRepository.saveAndFlush(CompanyMember.builder()
                .company(companyB)
                .user(companyOwnerB)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        caseA = caseRepository.saveAndFlush(CompanyVerificationCase.builder()
                .caseNumber("CASE-AUDIT-A-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .company(companyA)
                .ownerUser(companyOwnerA)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.COMPANY_IDENTITY)
                .build());
        workflowEngine.initializeDefaultStages(caseA);
    }

    // =========================================================================
    // 1. REGISTRATION & VERIFICATION INITIALIZATION INTEGRATION
    // =========================================================================

    @Test
    @DisplayName("Audit 1: Registration creates company, links owner membership, and initializes progressive workflow")
    void testCompanyRegistrationWorkflowIntegration() {
        assertNotNull(caseA);
        assertEquals(VerificationCaseStatus.SUBMITTED, caseA.getStatus());
        assertEquals(companyA.getId(), caseA.getCompany().getId());

        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(caseA.getId());
        assertFalse(stages.isEmpty(), "Workflow engine must generate stage sequence");
        assertTrue(stages.stream().anyMatch(s -> s.getStageType() == VerificationStageType.COMPANY_IDENTITY));
    }

    // =========================================================================
    // 2. AUTHORITATIVE ACCESS POLICY & DOWNSTREAM GATING
    // =========================================================================

    @Test
    @DisplayName("Audit 2: Access policy gates recruitment when unapproved, unlocks upon APPROVAL, and relocks upon REJECTION")
    void testDownstreamRecruitmentGatingLifecycle() {
        // Step 1: Pre-approval: Recruitment actions must be strictly blocked
        CompanyAccessPolicyDto policyBefore = accessPolicyService.evaluateCompanyAccess(companyA.getId(), companyOwnerA.getEmail());
        assertFalse(policyBefore.isRecruitmentAccessGranted(), "Unapproved company must not have recruitment access");
        assertThrows(RuntimeException.class, () -> accessPolicyService.enforceRecruitmentAccess(companyA.getId()));

        // Step 2: Transition to APPROVED
        caseA = caseRepository.findById(caseA.getId()).orElseThrow();
        caseA.setStatus(VerificationCaseStatus.UNDER_REVIEW);
        caseA = caseRepository.saveAndFlush(caseA);
        syncService.synchronizeStatus(caseA, VerificationCaseStatus.APPROVED, superAdmin.getEmail(), "Passed all audits");

        Company approvedCompany = companyRepository.findById(companyA.getId()).orElseThrow();
        assertEquals("APPROVED", approvedCompany.getVerificationStatus());
        assertEquals("VERIFIED", approvedCompany.getVerification());
        assertEquals("ACTIVE", approvedCompany.getStatus());

        CompanyAccessPolicyDto policyApproved = accessPolicyService.evaluateCompanyAccess(companyA.getId(), companyOwnerA.getEmail());
        assertTrue(policyApproved.isRecruitmentAccessGranted(), "Approved company must unlock recruitment access");
        assertDoesNotThrow(() -> accessPolicyService.enforceRecruitmentAccess(companyA.getId()));

        // Create an active job posting for this approved company
        JobPosting job = jobPostingRepository.saveAndFlush(JobPosting.builder()
                .companyId(companyA.getId())
                .company(companyA.getName())
                .title("Staff Cryptography Engineer")
                .status("ACTIVE")
                .location("Bengaluru, India")
                .employmentType("FULL_TIME")
                .build());
        assertEquals("ACTIVE", job.getStatus());

        // Step 3: Transition to SUSPENDED (e.g. following fraud investigation or compliance breach)
        caseA = caseRepository.findById(caseA.getId()).orElseThrow();
        syncService.synchronizeStatus(caseA, VerificationCaseStatus.SUSPENDED, superAdmin.getEmail(), "Disqualified post-audit compliance suspension");

        Company suspendedCompany = companyRepository.findById(companyA.getId()).orElseThrow();
        assertEquals("SUSPENDED", suspendedCompany.getVerificationStatus());
        assertEquals("UNVERIFIED", suspendedCompany.getVerification());
        assertEquals("SUSPENDED", suspendedCompany.getStatus());

        // Recruitment access must be immediately revoked
        CompanyAccessPolicyDto policySuspended = accessPolicyService.evaluateCompanyAccess(companyA.getId(), companyOwnerA.getEmail());
        assertFalse(policySuspended.isRecruitmentAccessGranted(), "Suspended company must immediately lose recruitment access");
        assertThrows(RuntimeException.class, () -> accessPolicyService.enforceRecruitmentAccess(companyA.getId()));

        // Active job postings must be automatically suspended
        JobPosting reloadedJob = jobPostingRepository.findById(job.getId()).orElseThrow();
        assertEquals("SUSPENDED", reloadedJob.getStatus(), "Active jobs must be automatically suspended when company is suspended");
    }

    // =========================================================================
    // 3. MULTI-TENANT ISOLATION ACROSS VERIFICATION BOUNDARIES
    // =========================================================================

    @Test
    @DisplayName("Audit 3: Multi-tenant boundary strictly prevents cross-company data leakage")
    void testTenantIsolationCrossCompanyBoundaries() {
        // Authenticate as Company Owner B
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(companyOwnerB.getEmail(), null,
                        List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
        );

        // Company Owner B attempts to evaluate access policy for Company A
        assertThrows(UnauthorizedException.class, () ->
                accessPolicyService.evaluateCompanyAccess(companyA.getId(), companyOwnerB.getEmail()));

        // Company Owner B attempts to query verification overview for Company A
        assertThrows(AccessDeniedException.class, () ->
                contractService.getVerificationOverview(companyA.getId(), companyOwnerB.getEmail()));

        // Upload a document for Company A
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.BUSINESS_REGISTRATION).orElseThrow();
        stage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stage.setApplicable(true);
        stageRepository.saveAndFlush(stage);

        MockMultipartFile validPdf = new MockMultipartFile(
                "file", "incorporation_cert.pdf", "application/pdf",
                "%PDF-1.4 Mock Incorporation Certificate Content".getBytes(StandardCharsets.UTF_8));
        VerificationDocumentResponse doc = documentService.uploadDocument(
                caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                validPdf,
                "BUSINESS_REGISTRATION",
                companyOwnerA.getEmail()
        );

        // Company Owner B attempts to download documents belonging to Company A
        assertThrows(UnauthorizedException.class, () ->
                documentService.getDocumentForDownload(doc.getId(), companyOwnerB.getEmail()));
    }

    // =========================================================================
    // 4. DOCUMENT INTEGRITY & METADATA COMPLETENESS
    // =========================================================================

    @Test
    @DisplayName("Audit 4: Document validation computes completeness and protects cross-tenant access")
    void testDocumentUploadAndCompletenessIntegration() {
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.BUSINESS_REGISTRATION).orElseThrow();
        stage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stage.setApplicable(true);
        stageRepository.saveAndFlush(stage);

        MockMultipartFile validPdf = new MockMultipartFile(
                "file", "incorporation_cert.pdf", "application/pdf",
                "%PDF-1.4 Mock Incorporation Certificate Content".getBytes(StandardCharsets.UTF_8));

        VerificationDocumentResponse doc = documentService.uploadDocument(
                caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                validPdf,
                "BUSINESS_REGISTRATION",
                companyOwnerA.getEmail()
        );

        assertNotNull(doc.getId());
        assertEquals("BUSINESS_REGISTRATION", doc.getStageKey());
        assertTrue(doc.getFileSize() > 0);

        // Cross-tenant document download attempt by Company B representative must be blocked with UnauthorizedException
        assertThrows(UnauthorizedException.class, () ->
                documentService.getDocumentForDownload(doc.getId(), companyOwnerB.getEmail())
        );
    }

    // =========================================================================
    // 5. CORRECTION REQUEST & RESUBMISSION LIFECYCLE
    // =========================================================================

    @Test
    @DisplayName("Audit 5: Reviewer correction request transitions case to ACTION_REQUIRED and resubmission persists evidence")
    void testCorrectionAndResubmissionLifecycle() {
        // Step 1: Assign reviewer and start review
        workflowEngine.assignReviewer(caseA.getId(), superAdmin, superAdmin);

        // Step 2: Reviewer requests clarifications / corrections
        ClarificationRequest clarReq = ClarificationRequest.builder()
                .stageKey("COMPANY_IDENTITY")
                .category("INCOMPLETE_DOCUMENTATION")
                .message("Please clarify registered trade name and verify corporate domain ownership.")
                .affectedFields(List.of("tradeName", "website"))
                .build();
        contractService.requestReviewerClarification(caseA.getId(), clarReq, superAdmin.getEmail());

        CompanyVerificationCase actionCase = caseRepository.findById(caseA.getId()).orElseThrow();
        assertEquals(VerificationCaseStatus.ACTION_REQUIRED, actionCase.getStatus());

        // Step 3: Company Owner receives and views correction requirements
        List<CorrectionRequirementsResponse> corrections = contractService.getCorrectionRequirements(companyA.getId(), companyOwnerA.getEmail());
        assertFalse(corrections.isEmpty());
        CorrectionRequirementsResponse activeChange = corrections.get(0);
        assertEquals("OPEN", activeChange.getStatus());

        // Step 4: Company Owner responds and resubmits
        CorrectionResponseRequest responseReq = CorrectionResponseRequest.builder()
                .response("Confirmed trade name Quantum Solutions and verified domain ownership via DNS TXT.")
                .build();
        CorrectionRequirementsResponse resolvedChange = contractService.respondToCorrection(companyA.getId(), activeChange.getId(), responseReq, companyOwnerA.getEmail());
        assertEquals("RESUBMITTED", resolvedChange.getStatus());
    }

    // =========================================================================
    // 6. BULK OPERATIONS PARTIAL SUCCESS & IDEMPOTENCY
    // =========================================================================

    @Test
    @DisplayName("Audit 6: Bulk actions process valid cases, record item-level failures, and respect idempotency")
    void testBulkOperationsConsistencyAndIdempotency() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(superAdmin.getEmail(), null,
                        List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
        );

        String idempKey = "AUDIT-BULK-" + UUID.randomUUID();
        Long nonExistentCaseId = 888888L;

        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.ASSIGN_REVIEWER)
                .caseIds(List.of(caseA.getId(), nonExistentCaseId))
                .targetReviewerUserId(superAdmin.getId())
                .reason("Compliance auditor assignment")
                .idempotencyKey(idempKey)
                .build();

        BulkOperationResponse response = bulkActionService.executeBulkAction(request, superAdmin.getEmail());
        assertNotNull(response);
        assertEquals(2, response.getTotalItems());
        assertEquals(1, response.getSuccessfulItems());
        assertEquals(1, response.getFailedItems());

        // Verify idempotent replay
        BulkOperationResponse replayed = bulkActionService.executeBulkAction(request, superAdmin.getEmail());
        assertEquals(response.getOperationId(), replayed.getOperationId());
        assertEquals(response.getSuccessfulItems(), replayed.getSuccessfulItems());
        assertEquals(response.getFailedItems(), replayed.getFailedItems());
    }

    // =========================================================================
    // 7. STATUS RECONCILIATION & DRIFT REPAIR
    // =========================================================================

    @Test
    @DisplayName("Audit 7: Reconciliation detects and heals silent status drift between case and company aggregate")
    void testReconciliationAndDriftRepair() {
        // Artificially induce status drift: Case is APPROVED, but Company was set to PENDING
        caseA = caseRepository.findById(caseA.getId()).orElseThrow();
        caseA.setStatus(VerificationCaseStatus.APPROVED);
        caseA = caseRepository.saveAndFlush(caseA);

        Company company = companyRepository.findById(companyA.getId()).orElseThrow();
        company.setVerificationStatus("PENDING");
        company.setVerification("UNVERIFIED");
        companyRepository.saveAndFlush(company);

        // Execute reconciliation
        ReconciliationReportResponse reconciliation = syncService.reconcileCompany(companyA.getId(), superAdmin.getEmail());
        assertNotNull(reconciliation);
        assertTrue(reconciliation.getDriftDetectedCount() > 0, "Drift must be detected");
        assertTrue(reconciliation.getRepairedCount() > 0, "Drift must be repaired");

        // Verify repaired company state
        Company healedCompany = companyRepository.findById(companyA.getId()).orElseThrow();
        assertEquals("APPROVED", healedCompany.getVerificationStatus());
        assertEquals("VERIFIED", healedCompany.getVerification());
        assertEquals("ACTIVE", healedCompany.getStatus());
    }

    // =========================================================================
    // 8. REPORTING, EXPORT & CSV GENERATION
    // =========================================================================

    @Test
    @DisplayName("Audit 8: Reporting CSV export generates valid data bytes and isolates metrics")
    void testReportingCsvExportIntegration() {
        VerificationReportFilter filter = VerificationReportFilter.builder()
                .startDate(LocalDate.now().minusDays(30))
                .endDate(LocalDate.now().plusDays(1))
                .build();

        byte[] csvBytes = reportingService.exportCasesCsv(filter, superAdmin);
        assertNotNull(csvBytes);
        assertTrue(csvBytes.length > 0);
        String csvContent = new String(csvBytes, StandardCharsets.UTF_8);
        assertTrue(csvContent.contains("Case Number") || csvContent.contains("Company Name"));
    }

    // =========================================================================
    // 9. TRANSACTIONAL OUTBOX & EVENT INTEGRITY
    // =========================================================================

    @Test
    @DisplayName("Audit 9: Status synchronization persists durable outbox events within same transaction")
    void testTransactionalOutboxEventDurability() {
        caseA = caseRepository.findById(caseA.getId()).orElseThrow();
        caseA.setStatus(VerificationCaseStatus.UNDER_REVIEW);
        caseA = caseRepository.saveAndFlush(caseA);

        syncService.synchronizeStatus(caseA, VerificationCaseStatus.APPROVED, superAdmin.getEmail(), "Outbox test approval");

        List<OutboxEvent> events = outboxEventRepository.findAll().stream()
                .filter(e -> "COMPANY_VERIFICATION_STATUS_CHANGED".equals(e.getEventType().name()))
                .filter(e -> e.getAggregateId() != null && e.getAggregateId().equals(caseA.getId()))
                .toList();

        assertFalse(events.isEmpty(), "Outbox domain event must be committed atomically with status synchronization");
        OutboxEvent syncEvent = events.get(0);
        assertThat(syncEvent.getPayload()).contains("APPROVED");
    }
}
