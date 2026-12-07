package com.hyrrapp.modules.application;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.*;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.service.RecruitmentPipelineService;
import com.hyrrapp.modules.application.service.impl.AtsServiceImpl;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 15 — Applicant Tracking System & Pipeline Management Tests")
class AtsAndRecruitmentPipelineManagementTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private ApplicationRecruiterAuthorization applicationRecruiterAuthorization;

    @Mock
    private ApplicationLifecycleEngine applicationLifecycleEngine;

    @Mock
    private RecruitmentPipelineService recruitmentPipelineService;

    @InjectMocks
    private AtsServiceImpl atsService;

    private User recruiterUser;
    private Company companyA;
    private Company companyB;
    private JobApplication application1;
    private JobApplication application2;

    @BeforeEach
    void setUp() {
        lenient().when(applicationRecruiterAuthorization.assignedRecruiterScope(any(), anyString())).thenReturn(null);
        recruiterUser = User.builder()
                .id(100L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .enabled(true)
                .build();

        companyA = Company.builder()
                .id(1L)
                .name("Acme Corp")
                .build();

        companyB = Company.builder()
                .id(2L)
                .name("Globex Corp")
                .build();

        application1 = JobApplication.builder()
                .id(1001L)
                .companyId(1L)
                .jobId(501L)
                .jobTitle("Backend Engineer")
                .candidateNameSnapshot("Alice Smith")
                .candidateEmailSnapshot("alice@example.com")
                .status(ApplicationStatus.APPLIED)
                .version(1L)
                .createdAt(LocalDateTime.now().minusDays(2))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .build();

        application2 = JobApplication.builder()
                .id(1002L)
                .companyId(1L)
                .jobId(501L)
                .jobTitle("Backend Engineer")
                .candidateNameSnapshot("Bob Jones")
                .candidateEmailSnapshot("bob@example.com")
                .status(ApplicationStatus.SCREENING)
                .assignedRecruiterId(100L)
                .version(1L)
                .createdAt(LocalDateTime.now().minusDays(5))
                .updatedAt(LocalDateTime.now().minusDays(3))
                .build();
    }

    @Nested
    @DisplayName("1. Application Search, Filtering & Pagination")
    class SearchAndFilteringTests {

        @Test
        @DisplayName("Search applications within recruiter's authorized company")
        void testSearchApplicationsSuccess() {
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            CompanyMember member = CompanyMember.builder().user(recruiterUser).company(companyA).build();
            when(companyMemberRepository.findByUserId(100L)).thenReturn(List.of(member));

            Page<JobApplication> page = new PageImpl<>(List.of(application1, application2));
            when(jobApplicationRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

            AtsApplicationSearchCriteria criteria = AtsApplicationSearchCriteria.builder()
                    .search("Alice")
                    .status(ApplicationStatus.APPLIED)
                    .page(0)
                    .size(20)
                    .build();

            PageResponse<JobApplicationResponse> response = atsService.searchApplications(criteria, "recruiter@acme.com");

            assertThat(response).isNotNull();
            assertThat(response.getContent()).hasSize(2);
            verify(applicationRecruiterAuthorization).authorizeCompany(eq(1L), eq("recruiter@acme.com"), eq("VIEW_APPLICATIONS"));
        }

        @Test
        @DisplayName("Recruiter unauthorized for requested company is denied")
        void testSearchApplicationsUnauthorizedCompanyFails() {
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            CompanyMember member = CompanyMember.builder().user(recruiterUser).company(companyA).build();
            when(companyMemberRepository.findByUserId(100L)).thenReturn(List.of(member));

            AtsApplicationSearchCriteria criteria = AtsApplicationSearchCriteria.builder()
                    .companyId(2L) // Company B requested, but member only of Company A
                    .build();

            assertThatThrownBy(() -> atsService.searchApplications(criteria, "recruiter@acme.com"))
                    .isInstanceOf(AccessDeniedException.class);
        }
    }

    @Nested
    @DisplayName("2. Application Details & Security")
    class ApplicationDetailsTests {

        @Test
        @DisplayName("Authorized recruiter can retrieve application details")
        void testGetApplicationDetailsSuccess() {
            when(jobApplicationRepository.findById(1001L)).thenReturn(Optional.of(application1));

            JobApplicationResponse response = atsService.getApplicationDetails(1001L, "recruiter@acme.com");

            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(1001L);
            assertThat(response.getApplicantName()).isEqualTo("Alice Smith");
            verify(applicationRecruiterAuthorization).authorizeApplication(eq(application1), eq("recruiter@acme.com"), eq("VIEW_APPLICATIONS"));
        }

        @Test
        @DisplayName("Non-existent application throws ResourceNotFoundException")
        void testGetApplicationDetailsNotFound() {
            when(jobApplicationRepository.findById(9999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> atsService.getApplicationDetails(9999L, "recruiter@acme.com"))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("3. Operational Pipeline Metrics")
    class PipelineMetricsTests {

        @Test
        @DisplayName("Computes operational pipeline metrics correctly from database counts")
        void testGetPipelineMetricsCompanyWide() {
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            CompanyMember member = CompanyMember.builder().user(recruiterUser).company(companyA).build();
            when(companyMemberRepository.findByUserId(100L)).thenReturn(List.of(member));

            when(jobApplicationRepository.countByCompanyId(1L)).thenReturn(10L);
            List<Object[]> dist = List.of(
                    new Object[]{ApplicationStatus.APPLIED, 4L},
                    new Object[]{ApplicationStatus.SCREENING, 2L},
                    new Object[]{ApplicationStatus.SHORTLISTED, 1L},
                    new Object[]{ApplicationStatus.INTERVIEW, 1L},
                    new Object[]{ApplicationStatus.OFFER, 1L},
                    new Object[]{ApplicationStatus.HIRED, 1L}
            );
            when(jobApplicationRepository.findStatusDistributionByCompanyId(1L)).thenReturn(dist);
            when(jobApplicationRepository.countByCompanyIdAndAssignedRecruiterIdIsNull(1L)).thenReturn(3L);
            when(jobApplicationRepository.countByCompanyIdAndStatusInAndUpdatedAtBefore(eq(1L), anyCollection(), any(LocalDateTime.class))).thenReturn(2L);
            when(jobApplicationRepository.countByCompanyIdAndCreatedAtAfter(eq(1L), any(LocalDateTime.class))).thenReturn(5L);

            AtsPipelineMetricsResponse metrics = atsService.getPipelineMetrics(1L, null, "recruiter@acme.com");

            assertThat(metrics).isNotNull();
            assertThat(metrics.getTotalApplications()).isEqualTo(10L);
            assertThat(metrics.getActiveApplications()).isEqualTo(9L);
            assertThat(metrics.getTerminalApplications()).isEqualTo(1L);
            assertThat(metrics.getAwaitingReviewCount()).isEqualTo(6L); // 4 applied + 2 screening
            assertThat(metrics.getUnassignedCount()).isEqualTo(3L);
            assertThat(metrics.getOverdueCount()).isEqualTo(2L);
            assertThat(metrics.getRecentlySubmittedCount()).isEqualTo(5L);
        }
    }

    @Nested
    @DisplayName("4. Bulk Status Transitions")
    class BulkTransitionTests {

        @Test
        @DisplayName("Executes bulk status transitions with per-application partial success semantics")
        void testExecuteBulkStatusTransitionPartialSuccess() {
            when(jobApplicationRepository.findById(1001L)).thenReturn(Optional.of(application1));
            when(jobApplicationRepository.findById(1002L)).thenReturn(Optional.of(application2));

            // Application 1001 succeeds (APPLIED -> SCREENING)
            when(applicationLifecycleEngine.executeTransition(argThat(cmd -> cmd != null && Long.valueOf(1001L).equals(cmd.getApplicationId()))))
                    .thenReturn(JobApplicationResponse.fromEntity(application1));

            // Application 1002 fails (concurrency conflict or illegal jump)
            when(applicationLifecycleEngine.executeTransition(argThat(cmd -> cmd != null && Long.valueOf(1002L).equals(cmd.getApplicationId()))))
                    .thenThrow(new IllegalStateException("Invalid state transition"));

            AtsBulkStatusTransitionRequest request = AtsBulkStatusTransitionRequest.builder()
                    .applicationIds(List.of(1001L, 1002L))
                    .targetStatus(ApplicationStatus.SCREENING)
                    .reason("Bulk screening batch")
                    .build();

            AtsBulkOperationResponse response = atsService.executeBulkStatusTransition(request, "recruiter@acme.com");

            assertThat(response).isNotNull();
            assertThat(response.getTotalRequested()).isEqualTo(2);
            assertThat(response.getSuccessCount()).isEqualTo(1);
            assertThat(response.getFailureCount()).isEqualTo(1);

            AtsBulkItemResult item1 = response.getResults().get(0);
            assertThat(item1.getApplicationId()).isEqualTo(1001L);
            assertThat(item1.isSuccess()).isTrue();
            assertThat(item1.getStatus()).isEqualTo(ApplicationStatus.SCREENING);

            AtsBulkItemResult item2 = response.getResults().get(1);
            assertThat(item2.getApplicationId()).isEqualTo(1002L);
            assertThat(item2.isSuccess()).isFalse();
            assertThat(item2.getErrorMessage()).contains("Invalid state transition");
        }
    }

    @Nested
    @DisplayName("5. Recruiter Assignment & Bulk Assignment")
    class AssignmentTests {

        @Test
        @DisplayName("Assigns recruiter to single application via RecruitmentPipelineService")
        void testAssignRecruiterSuccess() {
            RecruiterAssignmentRequest req = RecruiterAssignmentRequest.builder()
                    .recruiterUserId(105L)
                    .notes("Primary recruiter assigned")
                    .build();

            when(recruitmentPipelineService.assignRecruiter(1001L, req, "recruiter@acme.com"))
                    .thenReturn(JobApplicationResponse.fromEntity(application1));

            JobApplicationResponse res = atsService.assignRecruiter(1001L, req, "recruiter@acme.com");

            assertThat(res).isNotNull();
            verify(recruitmentPipelineService).assignRecruiter(1001L, req, "recruiter@acme.com");
        }

        @Test
        @DisplayName("Unassigns recruiter from single application")
        void testUnassignRecruiterSuccess() {
            when(recruitmentPipelineService.unassignRecruiter(1001L, "Reassigned workload", "recruiter@acme.com"))
                    .thenReturn(JobApplicationResponse.fromEntity(application1));

            JobApplicationResponse res = atsService.unassignRecruiter(1001L, "Reassigned workload", "recruiter@acme.com");

            assertThat(res).isNotNull();
            verify(recruitmentPipelineService).unassignRecruiter(1001L, "Reassigned workload", "recruiter@acme.com");
        }

        @Test
        @DisplayName("Executes bulk recruiter assignment across multiple applications")
        void testBulkRecruiterAssignment() {
            when(recruitmentPipelineService.assignRecruiter(eq(1001L), any(), eq("recruiter@acme.com")))
                    .thenReturn(JobApplicationResponse.fromEntity(application1));

            when(recruitmentPipelineService.assignRecruiter(eq(1002L), any(), eq("recruiter@acme.com")))
                    .thenReturn(JobApplicationResponse.fromEntity(application2));

            AtsBulkAssignmentRequest request = AtsBulkAssignmentRequest.builder()
                    .applicationIds(List.of(1001L, 1002L))
                    .recruiterUserId(105L)
                    .notes("Bulk rebalancing")
                    .build();

            AtsBulkOperationResponse res = atsService.executeBulkRecruiterAssignment(request, "recruiter@acme.com");

            assertThat(res).isNotNull();
            assertThat(res.getTotalRequested()).isEqualTo(2);
            assertThat(res.getSuccessCount()).isEqualTo(2);
            assertThat(res.getFailureCount()).isEqualTo(0);
        }
    }
}

