package com.hyrrapp.modules.hiringmanager;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.quota.QuotaExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.hiringmanager.dto.*;
import com.hyrrapp.modules.hiringmanager.document.ApprovalStageSnapshot;
import com.hyrrapp.modules.hiringmanager.document.WorkflowTemplateSnapshot;
import com.hyrrapp.modules.hiringmanager.entity.*;
import com.hyrrapp.modules.hiringmanager.document.RequisitionAuditEntry;
import com.hyrrapp.modules.hiringmanager.enums.ApprovalStageStatus;
import com.hyrrapp.modules.hiringmanager.enums.RequisitionStatus;
import com.hyrrapp.modules.hiringmanager.store.WorkflowTemplateJsonStore;
import com.hyrrapp.modules.hiringmanager.store.RequisitionAuditStore;
import com.hyrrapp.modules.hiringmanager.repository.JobRequisitionRepository;
import com.hyrrapp.modules.hiringmanager.store.ApprovalChainJsonStore;
import com.hyrrapp.modules.hiringmanager.service.impl.JobRequisitionServiceImpl;
import com.hyrrapp.modules.hiringmanager.service.impl.RequisitionApprovalWorkflowServiceImpl;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.dto.JobCreateRequest;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 61 — Advanced Hiring Requisition, Multi-Stage Approval Workflow & Subscription Entitlements Test Suite")
public class RequisitionAdvancedApprovalWorkflowAndSubscriptionTest {

    @Mock private JobRequisitionRepository requisitionRepository;
    @Mock private RequisitionAuditStore requisitionAuditRepository;
    @Mock private ApprovalChainJsonStore approvalStageRepository;
    @Mock private WorkflowTemplateJsonStore workflowTemplateRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private UserRepository userRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private InterviewRepository interviewRepository;
    @Mock private JobManagementService jobManagementService;
    @Mock private CacheInvalidationService cacheInvalidationService;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private EntitlementEvaluationService entitlementEvaluationService;

    @Spy private ObjectMapper objectMapper = new ObjectMapper();

    private RequisitionApprovalWorkflowServiceImpl workflowService;
    private JobRequisitionServiceImpl requisitionService;

    private final Long companyId = 100L;
    private final Long billingAccountId = 500L;

    private User requesterUser;
    private User approverUser;
    private User adminUser;
    private Company testCompany;
    private BillingAccountEntity testBillingAccount;

    private UserPrincipal requesterPrincipal;
    private UserPrincipal approverPrincipal;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        workflowService = new RequisitionApprovalWorkflowServiceImpl(
                requisitionRepository,
                requisitionAuditRepository,
                approvalStageRepository,
                workflowTemplateRepository,
                jobApplicationRepository,
                companyRepository,
                userRepository,
                companyMemberRepository,
                billingAccountRepository,
                entitlementEvaluationService,
                objectMapper,
                cacheInvalidationService
        );

        requisitionService = new JobRequisitionServiceImpl(
                requisitionRepository,
                requisitionAuditRepository,
                companyRepository,
                userRepository,
                companyMemberRepository,
                companyAccessPolicyService,
                jobPostingRepository,
                jobApplicationRepository,
                interviewRepository,
                jobManagementService,
                cacheInvalidationService,
                billingAccountRepository,
                entitlementEvaluationService,
                workflowService,
                approvalStageRepository
        );

        requesterUser = User.builder()
                .id(1L)
                .email("requester.hm@test.com")
                .name("Alice Requester")
                .role(Role.USER)
                .enabled(true)
                .build();

        approverUser = User.builder()
                .id(2L)
                .email("approver.lead@test.com")
                .name("Bob Approver")
                .role(Role.USER)
                .enabled(true)
                .build();

        adminUser = User.builder()
                .id(3L)
                .email("admin.corp@test.com")
                .name("Carol Admin")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .build();

        requesterPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("requester.hm@test.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        approverPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("approver.lead@test.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("admin.corp@test.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        testCompany = Company.builder()
                .id(companyId)
                .name("Acme Corp")
                .build();

        testBillingAccount = BillingAccountEntity.builder()
                .id(billingAccountId)
                .companyId(companyId)
                .build();

        CompanyMember requesterMember = CompanyMember.builder()
                .id(11L)
                .company(testCompany)
                .user(requesterUser)
                .role(CompanyRole.HIRING_MANAGER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        CompanyMember approverMember = CompanyMember.builder()
                .id(12L)
                .company(testCompany)
                .user(approverUser)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(companyRepository.findById(companyId)).thenReturn(Optional.of(testCompany));
        when(userRepository.findByEmail(requesterUser.getEmail())).thenReturn(Optional.of(requesterUser));
        when(userRepository.findByEmail(approverUser.getEmail())).thenReturn(Optional.of(approverUser));
        when(userRepository.findByEmail(adminUser.getEmail())).thenReturn(Optional.of(adminUser));
        when(billingAccountRepository.findByCompanyId(companyId)).thenReturn(Optional.of(testBillingAccount));

        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, requesterUser.getId())).thenReturn(Optional.of(requesterMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, approverUser.getId())).thenReturn(Optional.of(approverMember));
        when(companyMemberRepository.findByUserId(requesterUser.getId())).thenReturn(List.of(requesterMember));
        when(companyMemberRepository.findByUserId(approverUser.getId())).thenReturn(List.of(approverMember));

        // Default: Pro entitlements enabled
        when(entitlementEvaluationService.hasCapability(billingAccountId, "recruiter.requisitions.access")).thenReturn(true);
        when(entitlementEvaluationService.hasCapability(billingAccountId, "recruiter.requisitions.approval_workflow")).thenReturn(true);
        when(entitlementEvaluationService.hasCapability(billingAccountId, "recruiter.requisitions.multistage_approval")).thenReturn(true);
        when(entitlementEvaluationService.hasCapability(billingAccountId, "recruiter.requisitions.budget_tracking")).thenReturn(true);
        when(entitlementEvaluationService.getNumericLimit(billingAccountId, "recruiter.requisitions.active_concurrency")).thenReturn(20L);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 1. REQUISITION CREATION WITH BUDGET & HEADCOUNT METADATA
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Test 1: Requisition creation persists budget, salary range, and approved headcount")
    void testRequisitionCreationWithBudgetAndHeadcount() {
        RequisitionCreateRequest request = RequisitionCreateRequest.builder()
                .companyId(companyId)
                .title("Staff Distributed Systems Engineer")
                .department("Platform Infrastructure")
                .justification("Scale multi-region data ingestion pipeline")
                .openingsCount(3)
                .headcountApproved(3)
                .allocatedBudget(new BigDecimal("450000.00"))
                .currency("USD")
                .minSalary(new BigDecimal("130000.00"))
                .maxSalary(new BigDecimal("150000.00"))
                .minExperienceYears(5)
                .maxExperienceYears(10)
                .team("Core Data Platform")
                .educationRequirements("BS/MS in Computer Science or equivalent")
                .build();

        when(requisitionRepository.countByCompanyId(companyId)).thenReturn(10L);
        when(requisitionRepository.countActiveConcurrentRequisitions(companyId)).thenReturn(3L);

        when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(invocation -> {
            JobRequisition r = invocation.getArgument(0);
            if (r.getId() == null) r.setId(101L);
            return r;
        });

        RequisitionResponse response = requisitionService.createRequisition(request, companyId, requesterPrincipal);

        assertThat(response).isNotNull();
        assertThat(response.getTitle()).isEqualTo("Staff Distributed Systems Engineer");
        assertThat(response.getDepartment()).isEqualTo("Platform Infrastructure");
        assertThat(response.getOpeningsCount()).isEqualTo(3);
        assertThat(response.getHeadcountApproved()).isEqualTo(3);
        assertThat(response.getAllocatedBudget()).isEqualByComparingTo("450000.00");
        assertThat(response.getMinSalary()).isEqualByComparingTo("130000.00");
        assertThat(response.getMaxSalary()).isEqualByComparingTo("150000.00");
        assertThat(response.getCurrency()).isEqualTo("USD");
        assertThat(response.getTeam()).isEqualTo("Core Data Platform");
        assertThat(response.getStatus()).isEqualTo("DRAFT");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 2. MULTI-STAGE APPROVAL WORKFLOW INITIALIZATION
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Test 2: Requisition with custom 3-stage sequential approval chain initializes correctly")
    void testMultiStageApprovalInitialization() {
        List<RequisitionApprovalStageDto> customStages = List.of(
                RequisitionApprovalStageDto.builder().stageOrder(1).stageName("Department Head Review").approverRole("HIRING_MANAGER").build(),
                RequisitionApprovalStageDto.builder().stageOrder(2).stageName("Finance & Budget Clearance").approverRole("COMPANY_ADMIN").build(),
                RequisitionApprovalStageDto.builder().stageOrder(3).stageName("Executive Approval").approverRole("COMPANY_OWNER").build()
        );

        RequisitionCreateRequest request = RequisitionCreateRequest.builder()
                .companyId(companyId)
                .title("Principal Security Architect")
                .department("Cybersecurity")
                .justification("Drive zero-trust architecture")
                .openingsCount(1)
                .customStages(customStages)
                .build();

        JobRequisition savedReq = JobRequisition.builder()
                .id(102L)
                .companyId(companyId)
                .title("Principal Security Architect")
                .department("Cybersecurity")
                .hiringManagerId(requesterUser.getId())
                .status("DRAFT")
                .build();

        when(requisitionRepository.save(any(JobRequisition.class))).thenReturn(savedReq);

        workflowService.initializeStagesForRequisition(savedReq, request, companyId, requesterPrincipal);

        ArgumentCaptor<ApprovalStageSnapshot> stageCaptor = ArgumentCaptor.forClass(ApprovalStageSnapshot.class);
        verify(approvalStageRepository, times(3)).save(stageCaptor.capture());

        List<ApprovalStageSnapshot> stages = stageCaptor.getAllValues();
        assertThat(stages).hasSize(3);
        assertThat(stages.get(0).getStageName()).isEqualTo("Department Head Review");
        assertThat(stages.get(1).getStageName()).isEqualTo("Finance & Budget Clearance");
        assertThat(stages.get(2).getStageName()).isEqualTo("Executive Approval");

        verify(requisitionRepository, atLeastOnce()).save(argThat(r ->
                r.getTotalApprovalStages() == 3 && r.getCurrentApprovalStage() == 1
        ));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 3. SEQUENTIAL MULTI-STAGE APPROVAL PROGRESSION
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Test 3: Approving stage 1 advances to stage 2, and approving stage 2 marks requisition APPROVED")
    void testSequentialApprovalProgression() {
        JobRequisition req = JobRequisition.builder()
                .id(200L)
                .companyId(companyId)
                .title("Senior Cloud Architect")
                .department("Cloud Platform")
                .hiringManagerId(requesterUser.getId())
                .status(RequisitionStatus.SUBMITTED.name())
                .currentApprovalStage(1)
                .totalApprovalStages(2)
                .version(0L)
                .build();

        ApprovalStageSnapshot stage1 = ApprovalStageSnapshot.builder()
                .id(1001L)
                .requisitionId(200L)
                .companyId(companyId)
                .stageOrder(1)
                .stageName("Department Review")
                .approverRole("COMPANY_ADMIN")
                .status(ApprovalStageStatus.PENDING.name())
                .build();

        ApprovalStageSnapshot stage2 = ApprovalStageSnapshot.builder()
                .id(1002L)
                .requisitionId(200L)
                .companyId(companyId)
                .stageOrder(2)
                .stageName("Executive Review")
                .approverRole("COMPANY_ADMIN")
                .status(ApprovalStageStatus.PENDING.name())
                .build();

        when(requisitionRepository.findByIdAndCompanyId(200L, companyId)).thenReturn(Optional.of(req));
        when(approvalStageRepository.findByRequisitionIdAndStageOrder(200L, 1)).thenReturn(Optional.of(stage1));
        when(approvalStageRepository.findByRequisitionIdAndStageOrder(200L, 2)).thenReturn(Optional.of(stage2));
        when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(i -> i.getArgument(0));

        // Approver approves Stage 1
        RequisitionResponse step1Response = workflowService.approveStage(200L, 1, "Department approved", companyId, approverPrincipal, 0L);

        assertThat(step1Response.getStatus()).isEqualTo(RequisitionStatus.UNDER_REVIEW.name());
        assertThat(step1Response.getCurrentApprovalStage()).isEqualTo(2);
        assertThat(stage1.getStatus()).isEqualTo(ApprovalStageStatus.APPROVED.name());

        // Now approving final Stage 2
        when(approvalStageRepository.findByRequisitionIdAndStageOrder(200L, 3)).thenReturn(Optional.empty());
        req.setStatus(RequisitionStatus.UNDER_REVIEW.name());
        req.setCurrentApprovalStage(2);

        RequisitionResponse step2Response = workflowService.approveStage(200L, 2, "Executive sign-off complete", companyId, approverPrincipal, 0L);

        assertThat(step2Response.getStatus()).isEqualTo(RequisitionStatus.APPROVED.name());
        assertThat(stage2.getStatus()).isEqualTo(ApprovalStageStatus.APPROVED.name());
        assertThat(req.getDecisionAt()).isNotNull();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 4. SEPARATION OF DUTIES VIOLATION ENFORCEMENT
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Test 4: Requester cannot self-approve their own requisition stage (Separation of Duties)")
    void testSeparationOfDutiesViolation() {
        JobRequisition req = JobRequisition.builder()
                .id(300L)
                .companyId(companyId)
                .title("MLOps Specialist")
                .department("AI Labs")
                .hiringManagerId(requesterUser.getId()) // Requester is Alice
                .status(RequisitionStatus.SUBMITTED.name())
                .currentApprovalStage(1)
                .totalApprovalStages(1)
                .version(0L)
                .build();

        ApprovalStageSnapshot stage = ApprovalStageSnapshot.builder()
                .id(1005L)
                .requisitionId(300L)
                .companyId(companyId)
                .stageOrder(1)
                .stageName("Management Approval")
                .approverRole("COMPANY_ADMIN")
                .status(ApprovalStageStatus.PENDING.name())
                .build();

        when(requisitionRepository.findByIdAndCompanyId(300L, companyId)).thenReturn(Optional.of(req));
        when(approvalStageRepository.findByRequisitionIdAndStageOrder(300L, 1)).thenReturn(Optional.of(stage));

        // Requester Alice attempts to approve her own requisition
        assertThatThrownBy(() -> workflowService.approveStage(300L, 1, "Self-approval attempt", companyId, requesterPrincipal, 0L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Separation of duties violation");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 5. STAGE REJECTION AND REQUISITION REJECTION CASCADE
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Test 5: Rejecting a stage marks the stage and entire requisition REJECTED")
    void testStageRejectionCascade() {
        JobRequisition req = JobRequisition.builder()
                .id(400L)
                .companyId(companyId)
                .title("Site Reliability Engineer")
                .department("Infrastructure")
                .hiringManagerId(requesterUser.getId())
                .status(RequisitionStatus.SUBMITTED.name())
                .currentApprovalStage(1)
                .totalApprovalStages(2)
                .version(0L)
                .build();

        ApprovalStageSnapshot stage1 = ApprovalStageSnapshot.builder()
                .id(1007L)
                .requisitionId(400L)
                .companyId(companyId)
                .stageOrder(1)
                .stageName("Budget Review")
                .approverRole("COMPANY_ADMIN")
                .status(ApprovalStageStatus.PENDING.name())
                .build();

        when(requisitionRepository.findByIdAndCompanyId(400L, companyId)).thenReturn(Optional.of(req));
        when(approvalStageRepository.findByRequisitionIdAndStageOrder(400L, 1)).thenReturn(Optional.of(stage1));
        when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(i -> i.getArgument(0));

        RequisitionResponse response = workflowService.rejectStage(400L, 1, "Headcount freeze for Q4", companyId, approverPrincipal, 0L);

        assertThat(response.getStatus()).isEqualTo(RequisitionStatus.REJECTED.name());
        assertThat(stage1.getStatus()).isEqualTo(ApprovalStageStatus.REJECTED.name());
        assertThat(req.getReviewerNotes()).isEqualTo("Headcount freeze for Q4");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 6. STAGE CHANGE REQUEST AND RESUBMISSION
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Test 6: Requesting changes at a stage marks requisition CHANGES_REQUESTED")
    void testStageRequestChanges() {
        JobRequisition req = JobRequisition.builder()
                .id(500L)
                .companyId(companyId)
                .title("Full Stack Developer")
                .department("Product Engineering")
                .hiringManagerId(requesterUser.getId())
                .status(RequisitionStatus.UNDER_REVIEW.name())
                .currentApprovalStage(1)
                .totalApprovalStages(1)
                .version(0L)
                .build();

        ApprovalStageSnapshot stage = ApprovalStageSnapshot.builder()
                .id(1009L)
                .requisitionId(500L)
                .companyId(companyId)
                .stageOrder(1)
                .stageName("Lead Approval")
                .approverRole("COMPANY_ADMIN")
                .status(ApprovalStageStatus.PENDING.name())
                .build();

        when(requisitionRepository.findByIdAndCompanyId(500L, companyId)).thenReturn(Optional.of(req));
        when(approvalStageRepository.findByRequisitionIdAndStageOrder(500L, 1)).thenReturn(Optional.of(stage));
        when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(i -> i.getArgument(0));

        RequisitionResponse response = workflowService.requestChangesStage(500L, 1, "Please specify salary range in CAD", companyId, approverPrincipal, 0L);

        assertThat(response.getStatus()).isEqualTo(RequisitionStatus.CHANGES_REQUESTED.name());
        assertThat(stage.getStatus()).isEqualTo(ApprovalStageStatus.CHANGES_REQUESTED.name());
        assertThat(req.getChangesFeedback()).isEqualTo("Please specify salary range in CAD");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 7. SUBSCRIPTION ENTITLEMENT ENFORCEMENT (FEATURE GATING & QUOTAS)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Test 7A: Company lacking budget_tracking entitlement is rejected when creating requisition with budget")
    void testSubscriptionFeatureGatingBudgetTracking() {
        when(entitlementEvaluationService.hasCapability(billingAccountId, "recruiter.requisitions.budget_tracking")).thenReturn(false);
        when(requisitionRepository.countActiveConcurrentRequisitions(companyId)).thenReturn(1L);

        RequisitionCreateRequest request = RequisitionCreateRequest.builder()
                .companyId(companyId)
                .title("Frontend Developer")
                .department("UI Team")
                .justification("Revamp user portal")
                .allocatedBudget(new BigDecimal("120000.00")) // Needs budget_tracking
                .build();

        assertThatThrownBy(() -> requisitionService.createRequisition(request, companyId, requesterPrincipal))
                .isInstanceOf(FeatureNotEntitledException.class)
                .hasMessageContaining("recruiter.requisitions.budget_tracking");
    }

    @Test
    @DisplayName("Test 7B: Company exceeding active concurrent requisitions quota throws QuotaExceededException")
    void testSubscriptionActiveConcurrencyQuotaExceeded() {
        when(entitlementEvaluationService.getNumericLimit(billingAccountId, "recruiter.requisitions.active_concurrency")).thenReturn(5L);
        when(requisitionRepository.countActiveConcurrentRequisitions(companyId)).thenReturn(5L); // Reached quota

        RequisitionCreateRequest request = RequisitionCreateRequest.builder()
                .companyId(companyId)
                .title("DevOps Engineer")
                .department("DevOps")
                .justification("CI/CD pipeline stabilization")
                .build();

        assertThatThrownBy(() -> requisitionService.createRequisition(request, companyId, requesterPrincipal))
                .isInstanceOf(QuotaExceededException.class)
                .hasMessageContaining("company.requisitions.active_concurrent");
    }

    @Test
    @DisplayName("Test 7C: Multi-stage workflow initialization rejected on plan lacking multistage_approval")
    void testSubscriptionMultiStageWorkflowFeatureGating() {
        when(entitlementEvaluationService.hasCapability(billingAccountId, "recruiter.requisitions.multistage_approval")).thenReturn(false);

        List<RequisitionApprovalStageDto> customStages = List.of(
                RequisitionApprovalStageDto.builder().stageOrder(1).stageName("Stage 1").build(),
                RequisitionApprovalStageDto.builder().stageOrder(2).stageName("Stage 2").build()
        );

        RequisitionCreateRequest request = RequisitionCreateRequest.builder()
                .companyId(companyId)
                .title("Tech Lead")
                .department("Engineering")
                .justification("Lead new project")
                .customStages(customStages)
                .build();

        JobRequisition req = JobRequisition.builder()
                .id(600L)
                .companyId(companyId)
                .title("Tech Lead")
                .build();

        assertThatThrownBy(() -> workflowService.initializeStagesForRequisition(req, request, companyId, requesterPrincipal))
                .isInstanceOf(FeatureNotEntitledException.class)
                .hasMessageContaining("recruiter.requisitions.multistage_approval");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 8. HEADCOUNT & VACANCY TRACKING RECONCILIATION
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Test 8: Headcount summary calculates filled vs remaining based on HIRED applications")
    void testHeadcountAndVacancyReconciliation() {
        JobRequisition req = JobRequisition.builder()
                .id(700L)
                .companyId(companyId)
                .requisitionNumber("REQ-2026-0700")
                .title("Senior Backend Engineer")
                .department("Fintech Services")
                .openingsCount(4)
                .headcountApproved(4)
                .headcountFilled(0)
                .allocatedBudget(new BigDecimal("500000.00"))
                .currency("USD")
                .jobPostingId(9001L)
                .status(RequisitionStatus.APPROVED.name())
                .build();

        when(requisitionRepository.findByIdAndCompanyId(700L, companyId)).thenReturn(Optional.of(req));
        // Mock 2 applications in ApplicationStatus.HIRED
        when(jobApplicationRepository.countByCompanyIdAndJobIdAndStatus(companyId, 9001L, ApplicationStatus.HIRED)).thenReturn(2L);
        when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(i -> i.getArgument(0));

        RequisitionHeadcountSummaryDto summary = workflowService.getHeadcountSummary(700L, companyId, requesterPrincipal);

        assertThat(summary).isNotNull();
        assertThat(summary.getApprovedHeadcount()).isEqualTo(4);
        assertThat(summary.getFilledHeadcount()).isEqualTo(2);
        assertThat(summary.getRemainingHeadcount()).isEqualTo(2);
        assertThat(summary.getFillRatePercentage()).isEqualTo(50.0);
        assertThat(summary.isFullyFilled()).isFalse();

        // When 4th applicant hired -> Fully fulfilled
        when(jobApplicationRepository.countByCompanyIdAndJobIdAndStatus(companyId, 9001L, ApplicationStatus.HIRED)).thenReturn(4L);

        RequisitionHeadcountSummaryDto fullSummary = workflowService.getHeadcountSummary(700L, companyId, requesterPrincipal);
        assertThat(fullSummary.getFilledHeadcount()).isEqualTo(4);
        assertThat(fullSummary.getRemainingHeadcount()).isEqualTo(0);
        assertThat(fullSummary.getFillRatePercentage()).isEqualTo(100.0);
        assertThat(fullSummary.isFullyFilled()).isTrue();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 9. CLOSING REQUISITION
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Test 9: Requisition can be marked CLOSED and record audit reason")
    void testCloseRequisition() {
        JobRequisition req = JobRequisition.builder()
                .id(800L)
                .companyId(companyId)
                .title("QA Automation Lead")
                .status(RequisitionStatus.APPROVED.name())
                .version(0L)
                .build();

        when(requisitionRepository.findByIdAndCompanyId(800L, companyId)).thenReturn(Optional.of(req));
        when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(i -> i.getArgument(0));

        RequisitionResponse response = workflowService.closeRequisition(800L, "All 3 positions successfully hired", companyId, approverPrincipal, 0L);

        assertThat(response.getStatus()).isEqualTo(RequisitionStatus.CLOSED.name());
        verify(requisitionAuditRepository).save(argThat(audit ->
                "CLOSED".equals(audit.getAction()) && audit.getNotes().contains("All 3 positions successfully hired")
        ));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 10. REQUISITION TO CANONICAL JOB CONVERSION
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Test 10: Approved requisition converts to canonical job posting transferring headcount & compensation")
    void testConvertToJobPosting() {
        JobRequisition req = JobRequisition.builder()
                .id(900L)
                .companyId(companyId)
                .companyName("Acme Corp")
                .title("Chief Architect")
                .department("Architecture")
                .location("New York")
                .employmentType("FULL_TIME")
                .experienceLevel("DIRECTOR")
                .openingsCount(2)
                .headcountApproved(2)
                .salaryRange("$200,000 - $250,000")
                .justification("Lead enterprise technological transformation")
                .status(RequisitionStatus.APPROVED.name())
                .jobPostingId(null)
                .build();

        JobResponse mockCreatedJob = JobResponse.builder()
                .id(5500L)
                .title("Chief Architect")
                .company("Acme Corp")
                .status("DRAFT")
                .build();

        when(requisitionRepository.findByIdAndCompanyId(900L, companyId)).thenReturn(Optional.of(req));
        when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(i -> i.getArgument(0));
        when(jobManagementService.createJob(any(JobCreateRequest.class), anyString(), anyLong())).thenReturn(mockCreatedJob);

        RequisitionResponse response = requisitionService.convertToJobPosting(900L, companyId, approverPrincipal, false);

        assertThat(response).isNotNull();
        assertThat(response.getJobPostingId()).isEqualTo(5500L);
        verify(jobManagementService).createJob(argThat(createReq ->
                createReq.getCompanyId().equals(companyId) &&
                "Chief Architect".equals(createReq.getTitle()) &&
                createReq.getOpeningsCount() == 2
        ), anyString(), anyLong());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 11. COMPANY WORKFLOW TEMPLATE MANAGEMENT
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Test 11: Company Admin can create and retrieve workflow templates")
    void testCompanyWorkflowTemplateManagement() {
        String stagesJson = "[{\"stageOrder\":1,\"stageName\":\"Manager Approval\"},{\"stageOrder\":2,\"stageName\":\"HR Review\"}]";

        CompanyRequisitionWorkflowTemplateDto templateDto = CompanyRequisitionWorkflowTemplateDto.builder()
                .name("Standard Tech Hiring Workflow")
                .department("Engineering")
                .isDefault(true)
                .stagesJson(stagesJson)
                .build();

        when(workflowTemplateRepository.save(any(WorkflowTemplateSnapshot.class))).thenAnswer(i -> {
            WorkflowTemplateSnapshot t = i.getArgument(0);
            t.setId(10L);
            return t;
        });

        CompanyRequisitionWorkflowTemplateDto created = workflowService.createOrUpdateWorkflowTemplate(templateDto, companyId, approverPrincipal);

        assertThat(created).isNotNull();
        assertThat(created.getName()).isEqualTo("Standard Tech Hiring Workflow");
        assertThat(created.getDepartment()).isEqualTo("Engineering");
        assertThat(created.getIsDefault()).isTrue();
    }
}
