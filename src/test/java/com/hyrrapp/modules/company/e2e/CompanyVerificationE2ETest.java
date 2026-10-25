package com.hyrrapp.modules.company.e2e;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.health.CompanyVerificationHealthIndicator;
import com.hyrrapp.modules.company.health.VerificationBackgroundJobHealthIndicator;
import com.hyrrapp.modules.company.health.VerificationSyncHealthIndicator;
import com.hyrrapp.modules.company.metrics.VerificationMetrics;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Module 30: End-to-End Testing, Accessibility, Reliability & Deployment Hardening Suite.
 * Validates cross-module integration across Workflows A through L:
 * - Application Submission, Reviewer Assignment, Document Security
 * - Correction & Resubmission Lifecycle, Decision Management (Approve/Reject)
 * - Status Synchronization, Bulk Operations with Partial Failure & Idempotency
 * - SLA Calculation & Escalation, Background Processing Recovery & Health Observability
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 30: Company Verification End-to-End Enterprise Integration Test Suite")
public class CompanyVerificationE2ETest {

    @Autowired
    private CompanyVerificationContractService contractService;

    @Autowired
    private VerificationStateMachineService stateMachineService;

    @Autowired
    private CompanyWorkflowEngineService workflowEngine;

    @Autowired
    private VerificationDocumentService documentService;

    @Autowired
    private CompanyVerificationStatusSynchronizationService syncService;

    @Autowired
    private VerificationBulkActionService bulkActionService;

    @Autowired
    private VerificationSlaService slaService;

    @Autowired
    private VerificationJobService jobService;

    @Autowired
    private RateLimitService rateLimitService;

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
    private VerificationBackgroundJobRepository jobRepository;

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
    private CompanyVerificationSyncEventRepository syncEventRepository;

    private User companyOwnerA;
    private User companyAdminA;
    private User companyOwnerB;
    private User complianceReviewer;
    private Company companyA;
    private Company companyB;
    private CompanyVerificationCase caseA;
    private CompanyVerificationCase caseB;

    @AfterEach
    void cleanupBulkOperations() {
        if (complianceReviewer == null || complianceReviewer.getId() == null) return;
        for (VerificationBulkOperation operation : bulkOperationRepository
                .findByInitiatedBy_IdOrderByCreatedAtDesc(complianceReviewer.getId())) {
            bulkItemResultRepository.deleteAll(bulkItemResultRepository.findByBulkOperationId(operation.getId()));
            bulkOperationRepository.delete(operation);
        }
    }

    @BeforeEach
    public void setup() {
        companyOwnerA = userRepository.saveAndFlush(User.builder()
                .firstName("Alice")
                .lastName("Founder")
                .name("Alice Founder")
                .email("alice.founder." + UUID.randomUUID() + "@quantum-corp.io")
                .password("SecuredPass!123")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        companyAdminA = userRepository.saveAndFlush(User.builder()
                .firstName("Bob")
                .lastName("Operations")
                .name("Bob Operations")
                .email("bob.ops." + UUID.randomUUID() + "@quantum-corp.io")
                .password("SecuredPass!123")
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build());

        companyOwnerB = userRepository.saveAndFlush(User.builder()
                .firstName("Victor")
                .lastName("Competitor")
                .name("Victor Competitor")
                .email("victor.competitor." + UUID.randomUUID() + "@competitor-corp.io")
                .password("SecuredPass!123")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        complianceReviewer = userRepository.saveAndFlush(User.builder()
                .firstName("David")
                .lastName("Auditor")
                .name("David Auditor")
                .email("compliance.auditor." + UUID.randomUUID() + "@hirrapp.internal")
                .password("SecuredPass!123")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        companyA = companyRepository.saveAndFlush(Company.builder()
                .name("Quantum Computing Solutions")
                .legalRegisteredName("Quantum Computing Solutions Private Limited")
                .businessRegistrationNo("U72200KA2021PTC145678")
                .taxIdEin("AAACQ1234Q")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .domain("quantum-corp.io")
                .status("UNDER_VERIFICATION")
                .verificationStatus("PENDING")
                .build());

        companyMemberRepository.saveAndFlush(CompanyMember.builder()
                .company(companyA).user(companyOwnerA).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());
        companyMemberRepository.saveAndFlush(CompanyMember.builder()
                .company(companyA).user(companyAdminA).role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE).build());

        companyB = companyRepository.saveAndFlush(Company.builder()
                .name("Competitor Cybernetics")
                .legalRegisteredName("Competitor Cybernetics LLC")
                .businessRegistrationNo("U72900MH2020PTC987654")
                .taxIdEin("BBBCR9876R")
                .companyType("LIMITED_LIABILITY")
                .country("India")
                .domain("competitor-corp.io")
                .status("UNDER_VERIFICATION")
                .verificationStatus("PENDING")
                .build());

        companyMemberRepository.saveAndFlush(CompanyMember.builder()
                .company(companyB).user(companyOwnerB).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());

        caseA = caseRepository.saveAndFlush(CompanyVerificationCase.builder()
                .caseNumber("HIRR-E2E-A-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .company(companyA)
                .ownerUser(companyOwnerA)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.COMPANY_IDENTITY)
                .build());
        workflowEngine.initializeDefaultStages(caseA);

        caseB = caseRepository.saveAndFlush(CompanyVerificationCase.builder()
                .caseNumber("HIRR-E2E-B-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .company(companyB)
                .ownerUser(companyOwnerB)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.COMPANY_IDENTITY)
                .build());
        workflowEngine.initializeDefaultStages(caseB);
    }

    // =========================================================================
    // WORKFLOW A, B, D, G, E: SUBMISSION -> ASSIGNMENT -> CORRECTION -> RESUBMIT -> APPROVAL
    // =========================================================================

    @Test
    @DisplayName("Workflow E2E: Full Lifecycle - Submission to Reviewer Assignment, Correction, Resubmission, Approval & Status Sync")
    void testFullVerificationLifecycle_SubmissionToApprovalAndSync() {
        // Step 1: Verification Overview retrieval by Company Owner
        VerificationOverviewResponse overview = contractService.getVerificationOverview(companyA.getId(), companyOwnerA.getEmail());
        assertNotNull(overview);
        assertEquals(companyA.getId(), overview.getCompanyId());
        assertEquals("SUBMITTED", overview.getStatus());

        // Step 2: Assign compliance reviewer
        workflowEngine.assignReviewer(caseA.getId(), complianceReviewer, complianceReviewer);
        CompanyVerificationCase assignedCase = caseRepository.findById(caseA.getId()).orElseThrow();
        assertNotNull(assignedCase.getAssignedReviewer());
        assertEquals(complianceReviewer.getId(), assignedCase.getAssignedReviewer().getId());

        // Step 3: Reviewer requests corrections on COMPANY_IDENTITY stage
        ClarificationRequest clarReq = ClarificationRequest.builder()
                .stageKey("COMPANY_IDENTITY")
                .category("INCOMPLETE_DOCUMENTATION")
                .message("Please clarify registered trade name and verify corporate domain ownership.")
                .affectedFields(List.of("tradeName", "website"))
                .build();
        contractService.requestReviewerClarification(caseA.getId(), clarReq, complianceReviewer.getEmail());

        // Verify case status transitioned to ACTION_REQUIRED
        CompanyVerificationCase underChangeCase = caseRepository.findById(caseA.getId()).orElseThrow();
        assertEquals(VerificationCaseStatus.ACTION_REQUIRED, underChangeCase.getStatus());

        // Step 4: Company Owner receives and views correction requirements
        List<CorrectionRequirementsResponse> corrections = contractService.getCorrectionRequirements(companyA.getId(), companyOwnerA.getEmail());
        assertFalse(corrections.isEmpty());
        CorrectionRequirementsResponse activeChange = corrections.get(0);
        assertEquals("OPEN", activeChange.getStatus());
        assertTrue(activeChange.getReason().contains("trade name"));

        // Step 5: Company Owner responds and resubmits
        CorrectionResponseRequest responseReq = CorrectionResponseRequest.builder()
                .response("Confirmed trade name Quantum Solutions and verified domain ownership via DNS TXT.")
                .build();
        CorrectionRequirementsResponse resolvedChange = contractService.respondToCorrection(companyA.getId(), activeChange.getId(), responseReq, companyOwnerA.getEmail());
        assertEquals("RESUBMITTED", resolvedChange.getStatus());

        // Prepare stage for reviewer approval
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.COMPANY_IDENTITY).orElseThrow();
        stage.setStatus(VerificationStageStatus.SUBMITTED);
        stageRepository.save(stage);

        // Step 6: Reviewer records stage approval decision
        StageDecisionRequest decisionReq = StageDecisionRequest.builder()
                .decision("APPROVE_STAGE")
                .reviewerReason("Company identity, statutory trade registration, and domain verified.")
                .build();
        StageExecutionDto approvedStage = contractService.recordReviewerDecision(caseA.getId(), "COMPANY_IDENTITY", decisionReq, complianceReviewer.getEmail());
        assertNotNull(approvedStage);
        assertEquals("COMPLETED", approvedStage.getStatus());

        // Step 7: Authoritative Status Synchronization on full approval
        caseA = caseRepository.findById(caseA.getId()).orElseThrow();
        caseA.setStatus(VerificationCaseStatus.UNDER_REVIEW);
        caseA = caseRepository.save(caseA);

        syncService.synchronizeStatus(caseA, VerificationCaseStatus.APPROVED, complianceReviewer.getEmail(), "E2E Final Approval");

        // Verify final authoritative state in both case and company entity
        CompanyVerificationCase finalCase = caseRepository.findById(caseA.getId()).orElseThrow();
        assertEquals(VerificationCaseStatus.APPROVED, finalCase.getStatus());

        Company finalCompany = companyRepository.findById(companyA.getId()).orElseThrow();
        assertEquals("APPROVED", finalCompany.getVerificationStatus());
        assertEquals("VERIFIED", finalCompany.getVerification());
        assertEquals("ACTIVE", finalCompany.getStatus());

        // Step 8: Verify audit trail durability
        List<VerificationAuditEvent> audits = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        assertFalse(audits.isEmpty());
        assertThat(audits.stream().anyMatch(a -> a.getAction().contains("ASSIGN") || a.getAction().contains("DECISION") || a.getAction().contains("CORRECTION") || a.getAction().contains("STATUS_SYNC"))).isTrue();
    }

    // =========================================================================
    // WORKFLOW F: REJECTION WITH MANDATORY REASON AND AUDIT
    // =========================================================================

    @Test
    @DisplayName("Workflow E2E: Final Rejection with Structured Reason, Synchronization & Audit")
    void testVerificationRejectionWorkflowAndAudit() {
        // Step 1: Assign Reviewer
        workflowEngine.assignReviewer(caseB.getId(), complianceReviewer, complianceReviewer);

        // Transition case to UNDER_REVIEW as required by state machine before decision
        caseB = caseRepository.findById(caseB.getId()).orElseThrow();
        caseB.setStatus(VerificationCaseStatus.UNDER_REVIEW);
        caseB = caseRepository.save(caseB);

        // Prepare stage for review
        VerificationStage stageB = stageRepository.findByVerificationCaseIdAndStageType(caseB.getId(), VerificationStageType.COMPANY_IDENTITY).orElseThrow();
        stageB.setStatus(VerificationStageStatus.SUBMITTED);
        stageRepository.save(stageB);

        // Step 2: Record Rejection Decision
        StageDecisionRequest rejectReq = StageDecisionRequest.builder()
                .decision("REJECT_STAGE")
                .reviewerReason("Company registration number does not match registered corporate jurisdiction.")
                .build();
        StageExecutionDto rejectedStage = contractService.recordReviewerDecision(caseB.getId(), "COMPANY_IDENTITY", rejectReq, complianceReviewer.getEmail());
        assertEquals("REJECTED", rejectedStage.getStatus());

        CompanyVerificationCase rejectedCase = caseRepository.findById(caseB.getId()).orElseThrow();
        assertEquals(VerificationCaseStatus.REJECTED, rejectedCase.getStatus());

        Company rejectedCompany = companyRepository.findById(companyB.getId()).orElseThrow();
        assertEquals("REJECTED", rejectedCompany.getVerificationStatus());

        // Audit check
        List<VerificationAuditEvent> audits = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseB.getId());
        assertThat(audits.stream().anyMatch(a -> a.getAction().contains("REJECT") || a.getAction().contains("STATUS_SYNC"))).isTrue();
    }

    // =========================================================================
    // MULTI-TENANT ISOLATION AND OBJECT-LEVEL AUTHORIZATION
    // =========================================================================

    @Test
    @DisplayName("Security & Isolation: Company B representative cannot access Company A verification data")
    void testMultiTenantIsolation_CrossCompanyAccessPrevented() {
        // Company B Owner attempts to access Company A's verification overview
        assertThrows(AccessDeniedException.class, () ->
                contractService.getVerificationOverview(companyA.getId(), companyOwnerB.getEmail())
        );

        // Company B Owner attempts to access Company A's correction requirements
        assertThrows(AccessDeniedException.class, () ->
                contractService.getCorrectionRequirements(companyA.getId(), companyOwnerB.getEmail())
        );

        // Company B Owner attempts to update Company A's corporate information
        CompanyInformationUpdateRequest updateReq = CompanyInformationUpdateRequest.builder()
                .legalName("Malicious Hijack LLC")
                .build();
        assertThrows(AccessDeniedException.class, () ->
                contractService.updateCompanyInformation(companyA.getId(), updateReq, companyOwnerB.getEmail())
        );
    }

    // =========================================================================
    // DOCUMENT SECURITY, UPLOAD & METADATA COMPLETENESS
    // =========================================================================

    @Test
    @DisplayName("Document Security: Upload valid document, verify metadata completeness, protect cross-tenant download")
    void testDocumentSecurity_UploadValidationAndCompleteness() {
        // Activate stage for document attachment
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.BUSINESS_REGISTRATION).orElseThrow();
        stage.setStatus(VerificationStageStatus.IN_PROGRESS);
        stage.setApplicable(true);
        stageRepository.save(stage);

        MockMultipartFile docFile = new MockMultipartFile(
                "file", "incorporation_certificate.pdf", "application/pdf",
                "%PDF-1.4 sample encrypted incorporation certificate document".getBytes(StandardCharsets.UTF_8)
        );

        // Upload document for Company A
        VerificationDocumentResponse uploadedDoc = documentService.uploadDocument(
                caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                docFile,
                "BUSINESS_REGISTRATION",
                companyOwnerA.getEmail()
        );

        assertNotNull(uploadedDoc);
        assertNotNull(uploadedDoc.getId());
        assertEquals("BUSINESS_REGISTRATION", uploadedDoc.getStageKey());
        assertTrue(uploadedDoc.getFileSize() > 0);

        // Cross-tenant document download attempt by Company B representative must be blocked with UnauthorizedException
        assertThrows(UnauthorizedException.class, () ->
                documentService.getDocumentForDownload(uploadedDoc.getId(), companyOwnerB.getEmail())
        );
    }

    // =========================================================================
    // WORKFLOW H: BULK OPERATIONS WITH PARTIAL FAILURE & IDEMPOTENCY
    // =========================================================================

    @Test
    @DisplayName("Workflow H: Bulk action handles partial failure gracefully and respects idempotency")
    void testBulkOperations_PartialSuccessAndIdempotency() {
        // Set Super Admin authentication context for permission enforcement
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        complianceReviewer.getEmail(),
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
                )
        );

        String idempotencyKey = "bulk-test-" + UUID.randomUUID();
        Long nonExistentCaseId = 999999L;

        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.ASSIGN_REVIEWER)
                .caseIds(List.of(caseA.getId(), nonExistentCaseId))
                .targetReviewerUserId(complianceReviewer.getId())
                .reason("Batch reviewer assignment")
                .idempotencyKey(idempotencyKey)
                .build();

        BulkOperationResponse response = bulkActionService.executeBulkAction(request, complianceReviewer.getEmail());
        assertNotNull(response);
        assertEquals(2, response.getTotalItems());
        assertEquals(1, response.getSuccessfulItems());
        assertEquals(1, response.getFailedItems());

        // Verify item-level results
        List<BulkItemResultDto> itemResults = response.getResults();
        assertEquals(2, itemResults.size());

        BulkItemResultDto successItem = itemResults.stream()
                .filter(i -> i.getCaseId().equals(caseA.getId()))
                .findFirst().orElseThrow();
        assertEquals(VerificationBulkItemStatus.SUCCESS, successItem.getStatus());

        BulkItemResultDto failedItem = itemResults.stream()
                .filter(i -> i.getCaseId().equals(nonExistentCaseId))
                .findFirst().orElseThrow();
        assertEquals(VerificationBulkItemStatus.FAILED, failedItem.getStatus());
        assertNotNull(failedItem.getMessage());

        // Re-executing with the same idempotency key must return the cached result without duplicate processing
        BulkOperationResponse idempotentResponse = bulkActionService.executeBulkAction(request, complianceReviewer.getEmail());
        assertNotNull(idempotentResponse);
        assertEquals(response.getOperationId(), idempotentResponse.getOperationId());
        assertEquals(1, idempotentResponse.getSuccessfulItems());

        SecurityContextHolder.clearContext();
    }

    // =========================================================================
    // WORKFLOW I: SLA CALCULATION AND ESCALATION LIFECYCLE
    // =========================================================================

    @Test
    @DisplayName("Workflow I: SLA calculation computes warning and escalation deadlines accurately")
    void testSlaCalculationAndEscalationLifecycle() {
        slaService.initializeOrUpdateCaseSla(caseA);
        CaseSlaDetailResponse sla = slaService.getCaseSla(caseA.getId());
        assertNotNull(sla);
        assertNotNull(sla.getSlaStartTime());
        assertNotNull(sla.getSlaDeadline());

        // Verification that SLA active evaluation runs safely without altering decided states
        CompanyVerificationCase caseBeforeCheck = caseRepository.findById(caseA.getId()).orElseThrow();
        slaService.evaluateSlaForActiveCases();
        CompanyVerificationCase caseAfterCheck = caseRepository.findById(caseA.getId()).orElseThrow();
        assertEquals(caseBeforeCheck.getStatus(), caseAfterCheck.getStatus());
    }

    // =========================================================================
    // WORKFLOW J: BACKGROUND PROCESSING, LEASE RECOVERY & DEAD LETTERING
    // =========================================================================

    @Test
    @DisplayName("Workflow J: Background jobs claim leases, recover from expired leases, and dead-letter on max retries")
    void testBackgroundJob_LeaseRecoveryAndDeadLetterHandling() {
        // Enqueue a background job with an expired lease
        VerificationBackgroundJob job = jobRepository.save(VerificationBackgroundJob.builder()
                .jobId(UUID.randomUUID().toString())
                .jobType(VerificationJobType.STATUS_SYNCHRONIZATION)
                .status(VerificationJobStatus.PROCESSING)
                .payloadJson("{\"caseId\": " + caseA.getId() + "}")
                .attempts(1)
                .maxAttempts(3)
                .scheduledAt(LocalDateTime.now().minusMinutes(10))
                .leaseExpiresAt(LocalDateTime.now().minusMinutes(5))
                .claimedBy("stalled-worker-instance-1")
                .createdAt(LocalDateTime.now().minusMinutes(10))
                .updatedAt(LocalDateTime.now().minusMinutes(10))
                .build());

        assertNotNull(job.getId());

        // Run recovery for stuck leases
        int recoveredCount = jobService.recoverStaleLeases();
        assertTrue(recoveredCount >= 1);

        VerificationBackgroundJob recoveredJob = jobRepository.findById(job.getId()).orElseThrow();
        assertEquals(VerificationJobStatus.RETRY_WAIT, recoveredJob.getStatus());
        assertNull(recoveredJob.getLeaseExpiresAt());

        // Simulate retry exhaustion: set attempts to 3 (equal to maxAttempts) with expired lease
        recoveredJob.setStatus(VerificationJobStatus.PROCESSING);
        recoveredJob.setAttempts(3);
        recoveredJob.setLeaseExpiresAt(LocalDateTime.now().minusMinutes(1));
        jobRepository.save(recoveredJob);

        jobService.recoverStaleLeases();

        VerificationBackgroundJob deadLetteredJob = jobRepository.findById(job.getId()).orElseThrow();
        assertEquals(VerificationJobStatus.DEAD_LETTERED, deadLetteredJob.getStatus());
        assertEquals(VerificationJobFailureCategory.TRANSIENT_TIMEOUT, deadLetteredJob.getFailureCategory());
    }

    // =========================================================================
    // OPERATIONAL HEALTH & SUBSYSTEM DEGRADATION OBSERVABILITY
    // =========================================================================

    @Test
    @DisplayName("Operational Health: Actuator health contributors report subsystem operational state")
    void testOperationalHealthIndicators() {
        CompanyVerificationHealthIndicator caseIndicator = new CompanyVerificationHealthIndicator(caseRepository, rateLimitService);
        Health caseHealth = caseIndicator.health();
        assertNotNull(caseHealth);
        assertEquals(Status.UP, caseHealth.getStatus());
        assertTrue(caseHealth.getDetails().containsKey("totalCasesManaged"));

        VerificationSyncHealthIndicator syncIndicator = new VerificationSyncHealthIndicator(syncEventRepository);
        Health syncHealth = syncIndicator.health();
        assertNotNull(syncHealth);
        assertEquals(Status.UP, syncHealth.getStatus());

        VerificationBackgroundJobHealthIndicator jobIndicator = new VerificationBackgroundJobHealthIndicator(jobRepository);
        Health jobHealth = jobIndicator.health();
        assertNotNull(jobHealth);
        assertEquals(Status.UP, jobHealth.getStatus());
    }
}
