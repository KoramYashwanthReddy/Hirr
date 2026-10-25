package com.hyrrapp.modules.company.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.impl.VerificationStateMachineServiceImpl;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VerificationStateMachineServiceTest {

    @Mock
    private CompanyVerificationCaseRepository caseRepository;

    @Mock
    private VerificationStageRepository stageRepository;

    @Mock
    private VerificationWorkflowVersionRepository workflowVersionRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private VerificationWorkflowConfigService workflowConfigService;

    @Mock
    private CompanyWorkflowEngineService workflowEngineService;

    @Mock
    private VerificationAuditEventRepository auditEventRepository;

    @Mock
    private VerificationReviewRepository reviewRepository;

    @Mock
    private VerificationChangeRequestRepository changeRequestRepository;

    @Mock
    private VerificationDocumentRepository documentRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private CompanyVerificationNotificationService verificationNotificationService;

    @Mock
    private CompanyVerificationStatusSynchronizationService synchronizationService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @Spy
    private WorkflowApplicabilityEvaluator applicabilityEvaluator = new WorkflowApplicabilityEvaluator();

    @InjectMocks
    private VerificationStateMachineServiceImpl stateMachineService;

    private User ownerUser;
    private User reviewerUser;
    private Company testCompany;
    private CompanyVerificationCase testCase;
    private VerificationWorkflowVersion workflowVersion;
    private VerificationStage stage1;
    private VerificationStage stage2;

    @BeforeEach
    void setUp() {
        ownerUser = User.builder().id(1L).email("owner@acme.com").role(Role.USER).build();
        reviewerUser = User.builder().id(2L).email("reviewer@hyrrapp.com").role(Role.ADMIN).build();

        testCompany = Company.builder().id(100L).name("Acme Corp").build();

        stage1 = VerificationStage.builder()
                .id(101L)
                .stageKey("COMPANY_IDENTITY")
                .stageName("Company Identity")
                .stageType(VerificationStageType.COMPANY_IDENTITY)
                .sequence(1)
                .status(VerificationStageStatus.NOT_STARTED)
                .isMandatory(true)
                .isApplicable(true)
                .build();

        stage2 = VerificationStage.builder()
                .id(102L)
                .stageKey("BUSINESS_REGISTRATION")
                .stageName("Business Registration")
                .stageType(VerificationStageType.BUSINESS_REGISTRATION)
                .sequence(2)
                .status(VerificationStageStatus.LOCKED)
                .isMandatory(true)
                .isApplicable(true)
                .build();

        List<VerificationStage> stages = new ArrayList<>(List.of(stage1, stage2));

        testCase = CompanyVerificationCase.builder()
                .id(50L)
                .caseNumber("CASE-2026-00050")
                .company(testCompany)
                .ownerUser(ownerUser)
                .status(VerificationCaseStatus.DRAFT)
                .currentStage(VerificationStageType.COMPANY_IDENTITY)
                .stages(stages)
                .build();

        stage1.setVerificationCase(testCase);
        stage2.setVerificationCase(testCase);

        CompanyMember activeOwner = CompanyMember.builder()
                .id(11L).company(testCompany).user(ownerUser)
                .role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
        lenient().when(companyRepository.findById(100L)).thenReturn(Optional.of(testCompany));
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(100L, 1L)).thenReturn(Optional.of(activeOwner));

        VerificationWorkflowStageDefinition def1 = VerificationWorkflowStageDefinition.builder()
                .stageKey("COMPANY_IDENTITY")
                .stageName("Company Identity")
                .displayOrder(1)
                .isMandatory(true)
                .prerequisitesJson("[]")
                .requiredFieldsJson("[\"legalName\", \"registrationNumber\"]")
                .build();

        VerificationWorkflowStageDefinition def2 = VerificationWorkflowStageDefinition.builder()
                .stageKey("BUSINESS_REGISTRATION")
                .stageName("Business Registration")
                .displayOrder(2)
                .isMandatory(true)
                .prerequisitesJson("[\"COMPANY_IDENTITY\"]")
                .requiredFieldsJson("[\"certificateNumber\"]")
                .build();

        workflowVersion = VerificationWorkflowVersion.builder()
                .id(1L)
                .versionNumber(1)
                .status("PUBLISHED")
                .workflowDefinition(VerificationWorkflowDefinition.builder().name("Standard Workflow").build())
                .stages(List.of(def1, def2))
                .build();
    }

    @Test
    @DisplayName("Stage 2 cannot start if Stage 1 prerequisite is not completed")
    void testStartStageEnforcesPrerequisites() {
        when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(ownerUser));
        when(caseRepository.findByCompanyId(100L)).thenReturn(Optional.of(testCase));
        when(stageRepository.findByVerificationCaseIdAndStageKey(50L, "BUSINESS_REGISTRATION")).thenReturn(Optional.of(stage2));
        when(workflowConfigService.getActiveWorkflowVersionEntity()).thenReturn(workflowVersion);

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                stateMachineService.startStage(100L, "BUSINESS_REGISTRATION", "owner@acme.com"));

        assertTrue(ex.getMessage().contains("Prerequisite stage"), "Should block stage because prerequisite is incomplete");
    }

    @Test
    @DisplayName("Stage 1 starts successfully when prerequisites are empty")
    void testStartStage1Succeeds() {
        when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(ownerUser));
        when(caseRepository.findByCompanyId(100L)).thenReturn(Optional.of(testCase));
        when(stageRepository.findByVerificationCaseIdAndStageKey(50L, "COMPANY_IDENTITY")).thenReturn(Optional.of(stage1));
        when(workflowConfigService.getActiveWorkflowVersionEntity()).thenReturn(workflowVersion);

        StageExecutionDto result = stateMachineService.startStage(100L, "COMPANY_IDENTITY", "owner@acme.com");

        assertEquals("IN_PROGRESS", result.getStatus());
        verify(stageRepository).save(stage1);
        verify(auditEventRepository).save(any(VerificationAuditEvent.class));
    }

    @Test
    @DisplayName("Submitting stage fails if mandatory fields are missing from JSON payload")
    void testSubmitStageValidatesMandatoryFields() {
        when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(ownerUser));
        when(caseRepository.findByCompanyId(100L)).thenReturn(Optional.of(testCase));
        when(stageRepository.findByVerificationCaseIdAndStageKey(50L, "COMPANY_IDENTITY")).thenReturn(Optional.of(stage1));
        when(workflowConfigService.getActiveWorkflowVersionEntity()).thenReturn(workflowVersion);

        // Missing registrationNumber
        stage1.setStatus(VerificationStageStatus.IN_PROGRESS);
        stage1.setStageData("{\"legalName\":\"Acme Technologies Inc\"}");

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                stateMachineService.submitStage(100L, "COMPANY_IDENTITY", "Submitting incomplete data", "owner@acme.com"));

        assertTrue(ex.getMessage().contains("registrationNumber"), "Error should report missing registrationNumber");
    }

    @Test
    @DisplayName("Submitting stage succeeds when mandatory fields and prerequisites are satisfied")
    void testSubmitStageSucceeds() {
        when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(ownerUser));
        when(caseRepository.findByCompanyId(100L)).thenReturn(Optional.of(testCase));
        when(stageRepository.findByVerificationCaseIdAndStageKey(50L, "COMPANY_IDENTITY")).thenReturn(Optional.of(stage1));
        when(workflowConfigService.getActiveWorkflowVersionEntity()).thenReturn(workflowVersion);
        when(synchronizationService.synchronizeStatus(any(CompanyVerificationCase.class), any(VerificationCaseStatus.class),
                anyString(), anyString(), any())).thenAnswer(invocation -> {
            CompanyVerificationCase verificationCase = invocation.getArgument(0);
            verificationCase.setStatus(invocation.getArgument(1));
            return verificationCase;
        });

        stage1.setStatus(VerificationStageStatus.IN_PROGRESS);
        stage1.setStageData("{\"legalName\":\"Acme Technologies Inc\", \"registrationNumber\":\"REG-9999\"}");
        testCase.setAssignedReviewer(reviewerUser);
        when(auditEventRepository.save(any(VerificationAuditEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        StageExecutionDto result = stateMachineService.submitStage(100L, "COMPANY_IDENTITY", "Completed all fields", "owner@acme.com");

        assertEquals("SUBMITTED", result.getStatus());
        assertNotNull(result.getSubmittedAt());
        verify(stageRepository).save(stage1);
        verify(auditEventRepository).save(any(VerificationAuditEvent.class));
        verify(verificationNotificationService).notifyApplicationSubmitted(testCase, "COMPANY_IDENTITY", ownerUser);
    }

    @Test
    @DisplayName("Saving a draft directly cannot unlock a stage that has not been started")
    void testSaveDraftRequiresStageToBeStarted() {
        when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(ownerUser));
        when(caseRepository.findByCompanyId(100L)).thenReturn(Optional.of(testCase));
        when(stageRepository.findByVerificationCaseIdAndStageKey(50L, "COMPANY_IDENTITY")).thenReturn(Optional.of(stage1));
        when(workflowConfigService.getActiveWorkflowVersionEntity()).thenReturn(workflowVersion);

        BadRequestException error = assertThrows(BadRequestException.class, () ->
                stateMachineService.saveStageData(100L, "COMPANY_IDENTITY", "{\"legalName\":\"Acme\"}", "owner@acme.com"));

        assertTrue(error.getMessage().contains("Start this stage"));
        verify(stageRepository, never()).save(stage1);
    }

    @Test
    @DisplayName("Saving a draft with stale version throws VerificationDraftConflictException")
    void testSaveDraftWithStaleVersionThrowsConflict() {
        when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(ownerUser));
        when(caseRepository.findByCompanyId(100L)).thenReturn(Optional.of(testCase));
        when(stageRepository.findByVerificationCaseIdAndStageKey(50L, "COMPANY_IDENTITY")).thenReturn(Optional.of(stage1));
        when(workflowConfigService.getActiveWorkflowVersionEntity()).thenReturn(workflowVersion);

        stage1.setStatus(VerificationStageStatus.IN_PROGRESS);
        stage1.setVersion(5L);

        com.hyrrapp.common.exception.VerificationDraftConflictException ex = assertThrows(
                com.hyrrapp.common.exception.VerificationDraftConflictException.class,
                () -> stateMachineService.saveStageData(100L, "COMPANY_IDENTITY", "{\"legalName\":\"Stale Update\"}", 4L, "owner@acme.com")
        );

        assertEquals(5L, ex.getCurrentVersion());
        assertEquals(4L, ex.getExpectedVersion());
        assertEquals("COMPANY_IDENTITY", ex.getStageKey());
        verify(stageRepository, never()).save(stage1);
    }

    @Test
    @DisplayName("Saving a draft merges existing JSON fields preserving omitted optional fields")
    void testSaveDraftMergesExistingJsonFields() {
        when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(ownerUser));
        when(caseRepository.findByCompanyId(100L)).thenReturn(Optional.of(testCase));
        when(stageRepository.findByVerificationCaseIdAndStageKey(50L, "COMPANY_IDENTITY")).thenReturn(Optional.of(stage1));
        when(workflowConfigService.getActiveWorkflowVersionEntity()).thenReturn(workflowVersion);

        stage1.setStatus(VerificationStageStatus.IN_PROGRESS);
        stage1.setVersion(2L);
        stage1.setStageData("{\"legalName\":\"Acme Original\",\"registrationNumber\":\"REG-12345\"}");

        // Client saves partial draft only providing legalName
        StageExecutionDto result = stateMachineService.saveStageData(100L, "COMPANY_IDENTITY", "{\"legalName\":\"Acme Updated\"}", 2L, "owner@acme.com");

        assertNotNull(result);
        assertTrue(result.getIsDraftSaved());
        // Verify stage1 stageData now has both legalName updated and registrationNumber preserved
        assertTrue(stage1.getStageData().contains("\"Acme Updated\""));
        assertTrue(stage1.getStageData().contains("\"REG-12345\""));
        verify(stageRepository).save(stage1);
    }

    @Test
    @DisplayName("Verification access requires an active owner or admin membership")
    void testRecruiterCannotAccessVerificationWorkflow() {
        CompanyMember recruiter = CompanyMember.builder().id(12L).company(testCompany).user(ownerUser)
                .role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build();
        when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 1L)).thenReturn(Optional.of(recruiter));

        assertThrows(AccessDeniedException.class, () ->
                stateMachineService.getActiveWorkflowForCompany(100L, "owner@acme.com"));
    }

    @Test
    @DisplayName("Anti-Self-Approval: Reviewer cannot review a company where they are an active member")
    void testAntiSelfApprovalBlocksReview() {
        when(userRepository.findByEmail("reviewer@hyrrapp.com")).thenReturn(Optional.of(reviewerUser));
        when(caseRepository.findById(50L)).thenReturn(Optional.of(testCase));
        // Reviewer is secretly a member of Acme Corp!
        when(companyMemberRepository.existsByCompanyIdAndUserId(100L, 2L)).thenReturn(true);

        StageReviewDecisionRequest req = StageReviewDecisionRequest.builder()
                .decision("APPROVE")
                .notes("Self-approving my own company!")
                .build();

        assertThrows(SecurityException.class, () ->
                stateMachineService.reviewStage(50L, "COMPANY_IDENTITY", req, "reviewer@hyrrapp.com"),
                "Anti-Self-Approval must throw SecurityException");
    }

    @Test
    @DisplayName("Reviewer approval transitions stage to COMPLETED")
    void testReviewerApprovesStage() {
        when(userRepository.findByEmail("reviewer@hyrrapp.com")).thenReturn(Optional.of(reviewerUser));
        when(caseRepository.findById(50L)).thenReturn(Optional.of(testCase));
        when(companyMemberRepository.existsByCompanyIdAndUserId(100L, 2L)).thenReturn(false);
        when(stageRepository.findByVerificationCaseIdAndStageKey(50L, "COMPANY_IDENTITY")).thenReturn(Optional.of(stage1));
        when(workflowConfigService.getActiveWorkflowVersionEntity()).thenReturn(workflowVersion);
        when(stageRepository.findByVerificationCaseIdOrderBySequenceAsc(50L)).thenReturn(List.of(stage1, stage2));
        when(auditEventRepository.save(any(VerificationAuditEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        StageReviewDecisionRequest req = StageReviewDecisionRequest.builder()
                .decision("APPROVE")
                .notes("All legal documents match ministry database.")
                .build();

        StageExecutionDto result = stateMachineService.reviewStage(50L, "COMPANY_IDENTITY", req, "reviewer@hyrrapp.com");

        assertEquals("COMPLETED", result.getStatus());
        verify(stageRepository).save(stage1);
        verify(reviewRepository).save(any(VerificationReview.class));
        verify(auditEventRepository).save(any(VerificationAuditEvent.class));
        verify(notificationService).createNotification(argThat(command ->
                command.getUserId().equals(ownerUser.getId())
                        && command.getType() == NotificationType.VERIFICATION_STAGE_APPROVED
                        && !command.getMessage().contains(req.getNotes())));
    }

    @Test
    @DisplayName("Reviewer requesting corrections transitions stage to ACTION_REQUIRED and case to ACTION_REQUIRED")
    void testReviewerRequestsCorrections() {
        when(userRepository.findByEmail("reviewer@hyrrapp.com")).thenReturn(Optional.of(reviewerUser));
        when(caseRepository.findById(50L)).thenReturn(Optional.of(testCase));
        when(companyMemberRepository.existsByCompanyIdAndUserId(100L, 2L)).thenReturn(false);
        when(stageRepository.findByVerificationCaseIdAndStageKey(50L, "COMPANY_IDENTITY")).thenReturn(Optional.of(stage1));
        when(workflowConfigService.getActiveWorkflowVersionEntity()).thenReturn(workflowVersion);
        when(auditEventRepository.save(any(VerificationAuditEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        StageReviewDecisionRequest req = StageReviewDecisionRequest.builder()
                .decision("REQUEST_CHANGES")
                .reason("Registration number CIN does not match incorporation certificate date.")
                .notes("Please re-enter correct CIN.")
                .build();

        StageExecutionDto result = stateMachineService.reviewStage(50L, "COMPANY_IDENTITY", req, "reviewer@hyrrapp.com");

        assertEquals("ACTION_REQUIRED", result.getStatus());
        assertEquals(VerificationCaseStatus.ACTION_REQUIRED, testCase.getStatus());
        verify(changeRequestRepository).save(any(VerificationChangeRequest.class));
        verify(notificationService).createNotification(argThat(command ->
                command.getUserId().equals(ownerUser.getId())
                        && command.getType() == NotificationType.CORRECTION_REQUEST_CREATED
                        && !command.getMessage().contains(req.getReason())
                        && !command.getMessage().contains(req.getNotes())));
    }

    @Test
    @DisplayName("Reopening workflow requires a non-empty justification reason")
    void testReopeningWorkflowRequiresReason() {
        when(userRepository.findByEmail("reviewer@hyrrapp.com")).thenReturn(Optional.of(reviewerUser));

        ReopenWorkflowRequest req = ReopenWorkflowRequest.builder()
                .reason("") // empty reason!
                .build();

        assertThrows(BadRequestException.class, () ->
                stateMachineService.reopenWorkflow(50L, req, "reviewer@hyrrapp.com"));
    }

    @Test
    @DisplayName("Multi-tenant isolation: user without company membership is denied access")
    void testMultiTenantIsolationBlocksForeignAccess() {
        when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(ownerUser));
        // Not a member of company 999
        assertThrows(AccessDeniedException.class, () ->
                stateMachineService.getActiveWorkflowForCompany(999L, "owner@acme.com"));
    }
}
