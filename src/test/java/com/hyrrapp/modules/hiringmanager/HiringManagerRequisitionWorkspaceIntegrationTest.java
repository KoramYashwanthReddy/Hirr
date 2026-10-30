package com.hyrrapp.modules.hiringmanager;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.hiringmanager.controller.HiringManagerController;
import com.hyrrapp.modules.hiringmanager.dto.*;
import com.hyrrapp.modules.hiringmanager.entity.JobRequisition;
import com.hyrrapp.modules.hiringmanager.entity.JobRequisitionAudit;
import com.hyrrapp.modules.hiringmanager.enums.RequisitionPriority;
import com.hyrrapp.modules.hiringmanager.enums.RequisitionStatus;
import com.hyrrapp.modules.hiringmanager.repository.JobRequisitionAuditRepository;
import com.hyrrapp.modules.hiringmanager.repository.JobRequisitionRepository;
import com.hyrrapp.modules.hiringmanager.service.JobRequisitionService;
import com.hyrrapp.modules.hiringmanager.service.impl.JobRequisitionServiceImpl;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.dto.JobCreateRequest;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 13 — Hiring Manager Requisitions & Approval Workspace Integration Tests")
class HiringManagerRequisitionWorkspaceIntegrationTest {

    @Mock private JobRequisitionRepository requisitionRepository;
    @Mock private JobRequisitionAuditRepository auditRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private UserRepository userRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private InterviewRepository interviewRepository;
    @Mock private InterviewEvaluationRepository interviewEvaluationRepository;
    @Mock private JobManagementService jobManagementService;
    @Mock private CacheInvalidationService cacheInvalidationService;
    @Mock private com.hyrrapp.modules.billing.repository.BillingAccountRepository billingAccountRepository;
    @Mock private com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService entitlementEvaluationService;
    @Mock private com.hyrrapp.modules.hiringmanager.service.RequisitionApprovalWorkflowService workflowService;
    @Mock private com.hyrrapp.modules.hiringmanager.repository.RequisitionApprovalStageRepository approvalStageRepository;

    private JobRequisitionService requisitionService;
    private HiringManagerController hiringManagerController;

    private UserPrincipal hiringManagerPrincipal;
    private UserPrincipal companyAdminPrincipal;
    private User hiringManagerUser;
    private User companyAdminUser;
    private Company companyA;
    private Company companyB;

    private JobRequisition draftRequisition;
    private JobRequisition underReviewRequisition;
    private JobRequisition approvedRequisition;

    @BeforeEach
    void setUp() {
        requisitionService = new JobRequisitionServiceImpl(
                requisitionRepository,
                auditRepository,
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

        hiringManagerController = new HiringManagerController(
                requisitionService,
                workflowService,
                jobPostingRepository,
                jobApplicationRepository,
                interviewRepository,
                interviewEvaluationRepository,
                userRepository,
                companyRepository,
                companyMemberRepository,
                companyAccessPolicyService,
                cacheInvalidationService
        );

        when(entitlementEvaluationService.hasCapability(anyLong(), anyString())).thenReturn(true);
        when(entitlementEvaluationService.getNumericLimit(anyLong(), anyString())).thenReturn(100L);

        // Principals
        hiringManagerPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("hiring.manager@acme.com")
                .role(Role.HIRING_MANAGER)
                .build();

        companyAdminPrincipal = UserPrincipal.builder()
                .id(102L)
                .email("admin@acme.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        // Users
        hiringManagerUser = new User();
        hiringManagerUser.setId(101L);
        hiringManagerUser.setEmail("hiring.manager@acme.com");
        hiringManagerUser.setFirstName("Hiring");
        hiringManagerUser.setLastName("Manager");
        hiringManagerUser.setEnabled(true);
        hiringManagerUser.setRole(Role.HIRING_MANAGER);

        companyAdminUser = new User();
        companyAdminUser.setId(102L);
        companyAdminUser.setEmail("admin@acme.com");
        companyAdminUser.setFirstName("Company");
        companyAdminUser.setLastName("Admin");
        companyAdminUser.setEnabled(true);
        companyAdminUser.setRole(Role.COMPANY_ADMIN);

        // Companies
        companyA = new Company();
        companyA.setId(1L);
        companyA.setName("Acme Corporation");

        companyB = new Company();
        companyB.setId(2L);
        companyB.setName("Globex Inc");

        // Company Memberships
        CompanyMember memberA = new CompanyMember();
        memberA.setId(501L);
        memberA.setCompany(companyA);
        memberA.setUser(hiringManagerUser);
        memberA.setRole(CompanyRole.HIRING_MANAGER);
        memberA.setStatus(CompanyMemberStatus.ACTIVE);

        CompanyMember adminMemberA = new CompanyMember();
        adminMemberA.setId(502L);
        adminMemberA.setCompany(companyA);
        adminMemberA.setUser(companyAdminUser);
        adminMemberA.setRole(CompanyRole.COMPANY_ADMIN);
        adminMemberA.setStatus(CompanyMemberStatus.ACTIVE);

        when(userRepository.findById(101L)).thenReturn(Optional.of(hiringManagerUser));
        when(userRepository.findById(102L)).thenReturn(Optional.of(companyAdminUser));
        when(userRepository.findByEmail("hiring.manager@acme.com")).thenReturn(Optional.of(hiringManagerUser));
        when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(companyAdminUser));

        when(companyRepository.findById(1L)).thenReturn(Optional.of(companyA));
        when(companyRepository.findById(2L)).thenReturn(Optional.of(companyB));

        when(companyMemberRepository.findByCompanyIdAndUserId(1L, 101L)).thenReturn(Optional.of(memberA));
        when(companyMemberRepository.findByCompanyIdAndUserId(1L, 102L)).thenReturn(Optional.of(adminMemberA));
        when(companyMemberRepository.findByUserId(101L)).thenReturn(List.of(memberA));
        when(companyMemberRepository.findByUserId(102L)).thenReturn(List.of(adminMemberA));

        // Sample Requisitions
        draftRequisition = JobRequisition.builder()
                .id(201L)
                .requisitionNumber("REQ-2026-0001")
                .companyId(1L)
                .companyName("Acme Corporation")
                .hiringManagerId(101L)
                .hiringManagerName("Hiring Manager")
                .hiringManagerEmail("hiring.manager@acme.com")
                .title("Senior Backend Engineer")
                .department("Engineering")
                .justification("Expanding payment platform")
                .status(RequisitionStatus.DRAFT.name())
                .priority(RequisitionPriority.HIGH.name())
                .openingsCount(2)
                .version(1L)
                .build();

        underReviewRequisition = JobRequisition.builder()
                .id(202L)
                .requisitionNumber("REQ-2026-0002")
                .companyId(1L)
                .companyName("Acme Corporation")
                .hiringManagerId(101L)
                .hiringManagerName("Hiring Manager")
                .hiringManagerEmail("hiring.manager@acme.com")
                .title("Product Designer")
                .department("Design")
                .justification("Mobile app redesign")
                .status(RequisitionStatus.UNDER_REVIEW.name())
                .priority(RequisitionPriority.MEDIUM.name())
                .openingsCount(1)
                .version(1L)
                .build();

        approvedRequisition = JobRequisition.builder()
                .id(203L)
                .requisitionNumber("REQ-2026-0003")
                .companyId(1L)
                .companyName("Acme Corporation")
                .hiringManagerId(101L)
                .hiringManagerName("Hiring Manager")
                .hiringManagerEmail("hiring.manager@acme.com")
                .title("Staff DevOps Specialist")
                .department("Infrastructure")
                .justification("Cloud migration")
                .status(RequisitionStatus.APPROVED.name())
                .priority(RequisitionPriority.URGENT.name())
                .openingsCount(1)
                .version(1L)
                .build();
    }

    // ==========================================
    // 1. DASHBOARD & KPIS
    // ==========================================

    @Nested
    @DisplayName("Dashboard Metrics & Zero-State Tests")
    class DashboardTests {

        @Test
        @DisplayName("Computes live dashboard KPIs without hardcoded placeholders")
        void testComputeRequisitionDashboardKPIs() {
            when(requisitionRepository.countByCompanyId(1L)).thenReturn(10L);
            when(requisitionRepository.countByCompanyIdAndHiringManagerId(1L, 101L)).thenReturn(4L);
            when(requisitionRepository.countByCompanyIdAndStatusIgnoreCase(1L, "DRAFT")).thenReturn(2L);
            when(requisitionRepository.countAwaitingApproval(1L)).thenReturn(3L);
            when(requisitionRepository.countByCompanyIdAndStatusIgnoreCase(1L, "CHANGES_REQUESTED")).thenReturn(1L);
            when(requisitionRepository.countByCompanyIdAndStatusIgnoreCase(1L, "APPROVED")).thenReturn(3L);
            when(requisitionRepository.findByCompanyIdAndJobPostingIdNotNull(1L)).thenReturn(List.of(approvedRequisition));

            when(jobPostingRepository.countByCompanyIdAndStatus(1L, "ACTIVE")).thenReturn(8L);
            when(jobApplicationRepository.countByCompanyIdAndStatus(1L, ApplicationStatus.SCREENING)).thenReturn(12L);
            when(interviewRepository.countByCompanyId(1L)).thenReturn(14L);

            RequisitionDashboardDto dto = requisitionService.getDashboard(1L, 101L, hiringManagerPrincipal);

            assertThat(dto).isNotNull();
            assertThat(dto.getTotalRequisitions()).isEqualTo(10L);
            assertThat(dto.getMyOpenRequisitions()).isEqualTo(4L);
            assertThat(dto.getDraftRequisitions()).isEqualTo(2L);
            assertThat(dto.getAwaitingApproval()).isEqualTo(3L);
            assertThat(dto.getChangesRequested()).isEqualTo(1L);
            assertThat(dto.getApprovedRequisitions()).isEqualTo(3L);
            assertThat(dto.getPublishedJobs()).isEqualTo(1L);
            assertThat(dto.getOpenPositions()).isEqualTo(8L);
            assertThat(dto.getTotalInterviews()).isEqualTo(14L);
        }

        @Test
        @DisplayName("Returns clean zero-state without mock artifacts when company has no requisitions")
        void testZeroStateRequisitionDashboard() {
            when(requisitionRepository.countByCompanyId(1L)).thenReturn(0L);
            when(requisitionRepository.countByCompanyIdAndHiringManagerId(1L, 101L)).thenReturn(0L);
            when(requisitionRepository.countByCompanyIdAndStatusIgnoreCase(1L, "DRAFT")).thenReturn(0L);
            when(requisitionRepository.countAwaitingApproval(1L)).thenReturn(0L);
            when(requisitionRepository.countByCompanyIdAndStatusIgnoreCase(1L, "CHANGES_REQUESTED")).thenReturn(0L);
            when(requisitionRepository.countByCompanyIdAndStatusIgnoreCase(1L, "APPROVED")).thenReturn(0L);
            when(requisitionRepository.findByCompanyIdAndJobPostingIdNotNull(1L)).thenReturn(Collections.emptyList());

            when(jobPostingRepository.countByCompanyIdAndStatus(1L, "ACTIVE")).thenReturn(0L);
            when(jobApplicationRepository.countByCompanyIdAndStatus(1L, ApplicationStatus.SCREENING)).thenReturn(0L);
            when(interviewRepository.countByCompanyId(1L)).thenReturn(0L);

            RequisitionDashboardDto dto = requisitionService.getDashboard(1L, 101L, hiringManagerPrincipal);

            assertThat(dto.getTotalRequisitions()).isEqualTo(0L);
            assertThat(dto.getDraftRequisitions()).isEqualTo(0L);
            assertThat(dto.getAwaitingApproval()).isEqualTo(0L);
            assertThat(dto.getPublishedJobs()).isEqualTo(0L);
            assertThat(dto.getOpenPositions()).isEqualTo(0L);
        }
    }

    // ==========================================
    // 2. SEARCH & LISTING
    // ==========================================

    @Nested
    @DisplayName("Search & Pagination Tests")
    class SearchTests {

        @Test
        @DisplayName("Filters requisitions by query, status, department, and myOnly")
        void testSearchRequisitionsWithFilters() {
            List<JobRequisition> list = List.of(draftRequisition);
            PageImpl<JobRequisition> page = new PageImpl<>(list, PageRequest.of(0, 10), 1);
            when(requisitionRepository.searchRequisitions(
                    eq(1L), any(), any(), any(), any(), any(), any(Pageable.class)
            )).thenReturn(page);

            PageResponse<RequisitionResponse> res = requisitionService.searchRequisitions(
                    1L, 101L, true, "Backend", "DRAFT", "Engineering", "HIGH", PageRequest.of(0, 10), hiringManagerPrincipal
            );

            assertThat(res.getContent()).hasSize(1);
            RequisitionResponse item = res.getContent().get(0);
            assertThat(item.getRequisitionNumber()).isEqualTo("REQ-2026-0001");
            assertThat(item.getTitle()).isEqualTo("Senior Backend Engineer");
        }
    }

    // ==========================================
    // 3. REQUISITION CRUD & LIFECYCLE
    // ==========================================

    @Nested
    @DisplayName("Lifecycle State Machine Tests")
    class LifecycleTests {

        @Test
        @DisplayName("Creates requisition in DRAFT status with collision-resistant reference number")
        void testCreateRequisitionDraft() {
            RequisitionCreateRequest request = RequisitionCreateRequest.builder()
                    .title("Staff Frontend Engineer")
                    .department("Web Platform")
                    .justification("Lead UI architecture redesign")
                    .openingsCount(1)
                    .priority("HIGH")
                    .build();

            when(requisitionRepository.countByCompanyId(1L)).thenReturn(5L);
            when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(inv -> {
                JobRequisition r = inv.getArgument(0);
                r.setId(301L);
                return r;
            });

            RequisitionResponse res = requisitionService.createRequisition(request, 1L, hiringManagerPrincipal);

            assertThat(res.getId()).isEqualTo(301L);
            assertThat(res.getStatus()).isEqualTo("DRAFT");
            assertThat(res.getRequisitionNumber()).contains("REQ-");
            assertThat(res.getTitle()).isEqualTo("Staff Frontend Engineer");

            // Verify audit entry created
            verify(auditRepository).save(any(JobRequisitionAudit.class));
        }

        @Test
        @DisplayName("Updates draft requisition successfully")
        void testUpdateDraftRequisition() {
            when(requisitionRepository.findByIdAndCompanyId(201L, 1L)).thenReturn(Optional.of(draftRequisition));
            when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(inv -> inv.getArgument(0));

            RequisitionUpdateRequest req = RequisitionUpdateRequest.builder()
                    .title("Senior Backend Engineer (Distributed Systems)")
                    .department("Core Platform")
                    .justification("Updated business need")
                    .openingsCount(3)
                    .priority("URGENT")
                    .build();

            RequisitionResponse res = requisitionService.updateDraftRequisition(201L, req, 1L, hiringManagerPrincipal);

            assertThat(res.getTitle()).isEqualTo("Senior Backend Engineer (Distributed Systems)");
            assertThat(res.getDepartment()).isEqualTo("Core Platform");
            assertThat(res.getOpeningsCount()).isEqualTo(3);
        }

        @Test
        @DisplayName("Rejects edits to requisitions not in DRAFT or CHANGES_REQUESTED")
        void testUpdateNonDraftRequisitionThrowsException() {
            when(requisitionRepository.findByIdAndCompanyId(202L, 1L)).thenReturn(Optional.of(underReviewRequisition));

            RequisitionUpdateRequest req = RequisitionUpdateRequest.builder()
                    .title("New Title")
                    .department("Design")
                    .justification("Rationale")
                    .build();

            assertThatThrownBy(() -> requisitionService.updateDraftRequisition(202L, req, 1L, hiringManagerPrincipal))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Only requisitions in DRAFT or CHANGES_REQUESTED status can be edited");
        }

        @Test
        @DisplayName("Transitions DRAFT -> SUBMITTED on submission")
        void testSubmitRequisition() {
            when(requisitionRepository.findByIdAndCompanyId(201L, 1L)).thenReturn(Optional.of(draftRequisition));
            when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(inv -> inv.getArgument(0));

            RequisitionResponse res = requisitionService.submitRequisition(201L, 1L, hiringManagerPrincipal, null);

            assertThat(res.getStatus()).isEqualTo("SUBMITTED");
            assertThat(draftRequisition.getSubmittedAt()).isNotNull();

            verify(auditRepository).save(argThat(a -> a.getAction().equals("SUBMITTED")));
        }

        @Test
        @DisplayName("Transitions SUBMITTED -> UNDER_REVIEW when reviewer claims review")
        void testStartReview() {
            draftRequisition.setStatus("SUBMITTED");
            when(requisitionRepository.findByIdAndCompanyId(201L, 1L)).thenReturn(Optional.of(draftRequisition));
            when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(inv -> inv.getArgument(0));

            RequisitionResponse res = requisitionService.startReview(201L, 1L, companyAdminPrincipal, null);

            assertThat(res.getStatus()).isEqualTo("UNDER_REVIEW");
            verify(auditRepository).save(argThat(a -> a.getAction().equals("REVIEW_STARTED")));
        }

        @Test
        @DisplayName("Transitions UNDER_REVIEW -> CHANGES_REQUESTED with mandatory feedback")
        void testRequestChanges() {
            when(requisitionRepository.findByIdAndCompanyId(202L, 1L)).thenReturn(Optional.of(underReviewRequisition));
            when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(inv -> inv.getArgument(0));

            RequisitionResponse res = requisitionService.requestChanges(
                    202L, "Please provide more details on compensation benchmark", 1L, companyAdminPrincipal, null
            );

            assertThat(res.getStatus()).isEqualTo("CHANGES_REQUESTED");
            assertThat(res.getChangesFeedback()).isEqualTo("Please provide more details on compensation benchmark");
            verify(auditRepository).save(argThat(a -> a.getAction().equals("CHANGES_REQUESTED")));
        }

        @Test
        @DisplayName("Transitions CHANGES_REQUESTED -> SUBMITTED on resubmission")
        void testResubmitRequisition() {
            draftRequisition.setStatus("CHANGES_REQUESTED");
            when(requisitionRepository.findByIdAndCompanyId(201L, 1L)).thenReturn(Optional.of(draftRequisition));
            when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(inv -> inv.getArgument(0));

            RequisitionResponse res = requisitionService.resubmitRequisition(201L, null, 1L, hiringManagerPrincipal);

            assertThat(res.getStatus()).isEqualTo("SUBMITTED");
            verify(auditRepository).save(argThat(a -> a.getAction().equals("RESUBMITTED")));
        }
    }

    // ==========================================
    // 4. SEPARATION OF DUTIES & APPROVAL
    // ==========================================

    @Nested
    @DisplayName("Separation of Duties & Approval Security")
    class ApprovalSecurityTests {

        @Test
        @DisplayName("Separation of duties: Hiring Manager CANNOT self-approve requisition")
        void testHiringManagerCannotApproveRequisition() {
            when(requisitionRepository.findByIdAndCompanyId(202L, 1L)).thenReturn(Optional.of(underReviewRequisition));

            // Hiring Manager principal has role HIRING_MANAGER
            assertThatThrownBy(() -> requisitionService.approveRequisition(202L, "Self-approval", 1L, hiringManagerPrincipal, null))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("must be a Company Owner or Company Admin to approve requisitions");
        }

        @Test
        @DisplayName("Authorized Company Admin approves requisition and records decision notes")
        void testCompanyAdminCanApproveRequisition() {
            when(requisitionRepository.findByIdAndCompanyId(202L, 1L)).thenReturn(Optional.of(underReviewRequisition));
            when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(inv -> inv.getArgument(0));

            RequisitionResponse res = requisitionService.approveRequisition(
                    202L, "Budget approved by Finance for H2 headcount", 1L, companyAdminPrincipal, null
            );

            assertThat(res.getStatus()).isEqualTo("APPROVED");
            assertThat(res.getDecisionAt()).isNotNull();
            assertThat(res.getReviewerId()).isEqualTo(102L);

            verify(auditRepository).save(argThat(a -> a.getAction().equals("APPROVED")));
        }

        @Test
        @DisplayName("Rejects requisition with mandatory rejection reason")
        void testRejectRequisition() {
            when(requisitionRepository.findByIdAndCompanyId(202L, 1L)).thenReturn(Optional.of(underReviewRequisition));
            when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(inv -> inv.getArgument(0));

            RequisitionResponse res = requisitionService.rejectRequisition(
                    202L, "Headcount frozen for design team until Q4", 1L, companyAdminPrincipal, null
            );

            assertThat(res.getStatus()).isEqualTo("REJECTED");
            verify(auditRepository).save(argThat(a -> a.getAction().equals("REJECTED")));
        }

        @Test
        @DisplayName("Cancels requisition from allowed states")
        void testCancelRequisition() {
            when(requisitionRepository.findByIdAndCompanyId(201L, 1L)).thenReturn(Optional.of(draftRequisition));
            when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(inv -> inv.getArgument(0));

            RequisitionResponse res = requisitionService.cancelRequisition(201L, "Position no longer needed", 1L, hiringManagerPrincipal, null);

            assertThat(res.getStatus()).isEqualTo("CANCELLED");
            verify(auditRepository).save(argThat(a -> a.getAction().equals("CANCELLED")));
        }
    }

    // ==========================================
    // 5. CANONICAL JOB PUBLISHING INTEGRATION
    // ==========================================

    @Nested
    @DisplayName("Canonical Job Conversion & Publication Tests")
    class CanonicalJobIntegrationTests {

        @Test
        @DisplayName("Converts approved requisition to canonical JobPosting using existing JobManagementService")
        void testConvertToJobPosting() {
            when(requisitionRepository.findByIdAndCompanyId(203L, 1L)).thenReturn(Optional.of(approvedRequisition));
            when(requisitionRepository.save(any(JobRequisition.class))).thenAnswer(inv -> inv.getArgument(0));

            JobResponse mockJob = JobResponse.builder()
                    .id(999L)
                    .title("Staff DevOps Specialist")
                    .status("DRAFT")
                    .companyId(1L)
                    .build();

            when(jobManagementService.createJob(any(JobCreateRequest.class), eq(companyAdminPrincipal.getUsername()), eq(companyAdminPrincipal.getId())))
                    .thenReturn(mockJob);

            RequisitionResponse res = requisitionService.convertToJobPosting(203L, 1L, companyAdminPrincipal, false);

            assertThat(res.getJobPostingId()).isEqualTo(999L);
            assertThat(approvedRequisition.getJobPostingId()).isEqualTo(999L);

            ArgumentCaptor<JobCreateRequest> captor = ArgumentCaptor.forClass(JobCreateRequest.class);
            verify(jobManagementService).createJob(captor.capture(), eq(companyAdminPrincipal.getUsername()), eq(companyAdminPrincipal.getId()));
            assertThat(captor.getValue().getTitle()).isEqualTo("Staff DevOps Specialist");
            assertThat(captor.getValue().getDepartment()).isEqualTo("Infrastructure");

            verify(auditRepository).save(argThat(a -> a.getAction().equals("JOB_CONVERTED")));
        }

        @Test
        @DisplayName("Prevents duplicate canonical job conversion on approved requisition")
        void testPreventDuplicateJobConversion() {
            approvedRequisition.setJobPostingId(999L);
            when(requisitionRepository.findByIdAndCompanyId(203L, 1L)).thenReturn(Optional.of(approvedRequisition));

            assertThatThrownBy(() -> requisitionService.convertToJobPosting(203L, 1L, companyAdminPrincipal, false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("already linked to Job Posting #999");
        }

        @Test
        @DisplayName("Prevents conversion of unapproved requisition")
        void testPreventConversionOfUnapprovedRequisition() {
            when(requisitionRepository.findByIdAndCompanyId(201L, 1L)).thenReturn(Optional.of(draftRequisition));

            assertThatThrownBy(() -> requisitionService.convertToJobPosting(201L, 1L, hiringManagerPrincipal, false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Only APPROVED requisitions can be converted");
        }
    }

    // ==========================================
    // 6. MULTI-TENANT ISOLATION & AUDITS
    // ==========================================

    @Nested
    @DisplayName("Multi-Tenant Isolation & Audit History Tests")
    class MultiTenantSecurityTests {

        @Test
        @DisplayName("Prevents user from Company A from accessing Company B requisition")
        void testCrossTenantIsolation() {
            // Requisition repository scoped by companyId returns empty when companyId does not match
            when(requisitionRepository.findByIdAndCompanyId(201L, 2L)).thenReturn(Optional.empty());

            // hiringManagerPrincipal attempting to query requisition under Company 2 (Globex)
            assertThatThrownBy(() -> requisitionService.getRequisitionById(201L, 2L, hiringManagerPrincipal))
                    .isInstanceOf(com.hyrrapp.common.exception.UnauthorizedException.class)
                    .hasMessageContaining("do not have active membership in company");
        }

        @Test
        @DisplayName("Returns chronological audit history for requisition")
        void testGetRequisitionAudits() {
            when(requisitionRepository.findByIdAndCompanyId(201L, 1L)).thenReturn(Optional.of(draftRequisition));

            JobRequisitionAudit a1 = JobRequisitionAudit.builder()
                    .id(1L)
                    .action("CREATED")
                    .actorName("Hiring Manager")
                    .timestamp(LocalDateTime.now().minusHours(2))
                    .build();

            JobRequisitionAudit a2 = JobRequisitionAudit.builder()
                    .id(2L)
                    .action("SUBMITTED")
                    .actorName("Hiring Manager")
                    .timestamp(LocalDateTime.now().minusHours(1))
                    .build();

            when(auditRepository.findByRequisitionIdOrderByTimestampDesc(201L)).thenReturn(List.of(a2, a1));

            List<RequisitionAuditDto> audits = requisitionService.getRequisitionAudits(201L, 1L, hiringManagerPrincipal);

            assertThat(audits).hasSize(2);
            assertThat(audits.get(0).getAction()).isEqualTo("SUBMITTED");
            assertThat(audits.get(1).getAction()).isEqualTo("CREATED");
        }
    }
}
