package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.RecruiterReferralPipelineDetailDto;
import com.hyrrapp.modules.referral.dto.RecruiterReferralPipelineItemDto;
import com.hyrrapp.modules.referral.dto.RecruiterReferralPipelineSummaryDto;
import com.hyrrapp.modules.referral.dto.ReferralPipelineTimelineEventDto;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.lifecycle.entity.ReferralLifecycleHistoryEntity;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import com.hyrrapp.modules.referral.lifecycle.repository.ReferralLifecycleHistoryRepository;
import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.impl.ReferralPipelineServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 79: Referral Pipeline Service Tests")
class ReferralPipelineServiceTest {

    @Mock
    private ReferralSubmissionRepository submissionRepository;
    @Mock
    private ReferralLifecycleHistoryRepository historyRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private ApplicationStatusHistoryRepository applicationStatusHistoryRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private ReferralCampaignRepository campaignRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ReferralAuthorizationService authorizationService;
    @Mock
    private ReferralTenantIsolationService tenantIsolationService;
    @Mock
    private Authentication authentication;

    @InjectMocks
    private ReferralPipelineServiceImpl pipelineService;

    private UserPrincipal recruiterPrincipal;
    private Long companyId = 42L;

    @BeforeEach
    void setUp() {
        recruiterPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("recruiter@example.com")
                .role(Role.RECRUITER)
                .enabled(true)
                .build();
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    private void mockAuthSuccess() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ), eq(companyId)))
                .thenReturn(true);
    }

    @Test
    @DisplayName("getPipelineSummary computes accurate category metrics and attention counts")
    void shouldComputePipelineSummary() {
        mockAuthSuccess();

        ReferralSubmissionEntity sub1 = ReferralSubmissionEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(200L)
                .referrerUserId(300L)
                .candidateEmail("cand1@example.com")
                .jobId(400L)
                .lifecycleStatus(ReferralLifecycleState.SUBMITTED)
                .submittedAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now().minusHours(2))
                .build(); // AWAITING_REVIEW, unlinked -> Attention: UNLINKED_APPLICATION, recent

        ReferralSubmissionEntity sub2 = ReferralSubmissionEntity.builder()
                .id(2L)
                .companyId(companyId)
                .campaignId(200L)
                .referrerUserId(300L)
                .candidateEmail("cand2@example.com")
                .jobId(400L)
                .jobApplicationId(501L)
                .lifecycleStatus(ReferralLifecycleState.IN_RECRUITMENT)
                .submittedAt(LocalDateTime.now().minusDays(20))
                .updatedAt(LocalDateTime.now().minusDays(16))
                .build(); // IN_EVALUATION, active > 14d -> Attention: STALE_PROGRESS

        ReferralSubmissionEntity sub3 = ReferralSubmissionEntity.builder()
                .id(3L)
                .companyId(companyId)
                .campaignId(200L)
                .referrerUserId(300L)
                .candidateEmail("cand3@example.com")
                .jobId(400L)
                .jobApplicationId(502L)
                .lifecycleStatus(ReferralLifecycleState.COMPLETED)
                .submittedAt(LocalDateTime.now().minusDays(30))
                .updatedAt(LocalDateTime.now().minusDays(25))
                .build(); // HIRED, no attention

        ReferralSubmissionEntity sub4 = ReferralSubmissionEntity.builder()
                .id(4L)
                .companyId(companyId)
                .campaignId(200L)
                .referrerUserId(300L)
                .candidateEmail("cand4@example.com")
                .jobId(400L)
                .lifecycleStatus(ReferralLifecycleState.DISQUALIFIED)
                .submittedAt(LocalDateTime.now().minusDays(10))
                .updatedAt(LocalDateTime.now().minusDays(9))
                .build(); // CLOSED_INACTIVE, terminal -> no attention

        when(submissionRepository.findByCompanyId(companyId)).thenReturn(List.of(sub1, sub2, sub3, sub4));

        JobApplication app2 = JobApplication.builder()
                .id(501L)
                .status(ApplicationStatus.INTERVIEW)
                .updatedAt(LocalDateTime.now().minusDays(16))
                .build();
        JobApplication app3 = JobApplication.builder()
                .id(502L)
                .status(ApplicationStatus.HIRED)
                .build();

        when(jobApplicationRepository.findAllById(anySet())).thenReturn(List.of(app2, app3));

        RecruiterReferralPipelineSummaryDto summary = pipelineService.getPipelineSummary(authentication, companyId);

        assertThat(summary).isNotNull();
        assertThat(summary.getCompanyId()).isEqualTo(companyId);
        assertThat(summary.getTotalReferrals()).isEqualTo(4);
        assertThat(summary.getAwaitingReviewCount()).isEqualTo(1); // sub1
        assertThat(summary.getInEvaluationCount()).isEqualTo(1);   // sub2
        assertThat(summary.getHiredCount()).isEqualTo(1);          // sub3
        assertThat(summary.getTerminalInactiveCount()).isEqualTo(1); // sub4
        assertThat(summary.getAttentionRequiredCount()).isEqualTo(2); // sub1 (unlinked) and sub2 (stale)
        assertThat(summary.getRecentUpdatesCount()).isEqualTo(1);  // sub1
    }

    @Test
    @DisplayName("listPipeline returns paginated items with batch-loaded relations")
    void shouldListPipeline() {
        mockAuthSuccess();

        ReferralSubmissionEntity sub = ReferralSubmissionEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(200L)
                .referrerUserId(300L)
                .candidateUserId(400L)
                .candidateFirstName("Jane")
                .candidateLastName("Smith")
                .candidateEmail("jane@example.com")
                .candidatePhone("+1234567890")
                .jobId(500L)
                .jobApplicationId(600L)
                .submissionStatus(ReferralStatus.ACCEPTED)
                .lifecycleStatus(ReferralLifecycleState.APPLICATION_LINKED)
                .eligibilityStatus(ReferralEligibilityStatus.ELIGIBLE)
                .submittedAt(LocalDateTime.now().minusDays(2))
                .updatedAt(LocalDateTime.now().minusHours(1))
                .build();

        Page<ReferralSubmissionEntity> pagedResult = new PageImpl<>(List.of(sub), PageRequest.of(0, 20), 1);
        when(submissionRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(pagedResult);

        JobApplication app = JobApplication.builder()
                .id(600L)
                .status(ApplicationStatus.SCREENING)
                .updatedAt(LocalDateTime.now().minusHours(1))
                .build();
        when(jobApplicationRepository.findAllById(anySet())).thenReturn(List.of(app));

        JobPosting job = JobPosting.builder()
                .id(500L)
                .title("Staff Backend Engineer")
                .department("Engineering")
                .build();
        when(jobPostingRepository.findAllById(anySet())).thenReturn(List.of(job));

        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(200L)
                .companyId(companyId)
                .campaignCode("TECH-2026")
                .name("Technical Referrals")
                .build();
        when(campaignRepository.findByIdInAndCompanyId(anySet(), eq(companyId))).thenReturn(List.of(campaign));

        User referrer = User.builder()
                .id(300L)
                .firstName("Bob")
                .lastName("Referrer")
                .email("bob@example.com")
                .build();
        User candidate = User.builder()
                .id(400L)
                .firstName("Jane")
                .lastName("Smith")
                .email("jane@example.com")
                .build();
        when(userRepository.findAllById(anySet())).thenReturn(List.of(referrer, candidate));

        Page<RecruiterReferralPipelineItemDto> result = pipelineService.listPipeline(
                authentication, companyId, "Jane", 500L, 200L, "IN_EVALUATION", false, PageRequest.of(0, 20));

        assertThat(result).isNotNull();
        assertThat(result.getTotalElements()).isEqualTo(1);
        RecruiterReferralPipelineItemDto item = result.getContent().get(0);
        assertThat(item.getSubmissionId()).isEqualTo(1L);
        assertThat(item.getCandidateName()).isEqualTo("Jane Smith");
        assertThat(item.getJobTitle()).isEqualTo("Staff Backend Engineer");
        assertThat(item.getCampaignName()).isEqualTo("Technical Referrals");
        assertThat(item.getReferrerName()).isEqualTo("Bob Referrer");
        assertThat(item.getReferralStageLabel()).isEqualTo("Application Linked");
        assertThat(item.getApplicationStageLabel()).isEqualTo("Screening");
    }

    @Test
    @DisplayName("getPipelineDetail returns detailed entity with linked application, recruiter, and timeline")
    void shouldGetPipelineDetail() {
        mockAuthSuccess();

        ReferralSubmissionEntity sub = ReferralSubmissionEntity.builder()
                .id(10L)
                .companyId(companyId)
                .campaignId(200L)
                .referrerUserId(300L)
                .candidateFirstName("Alice")
                .candidateLastName("Wong")
                .candidateEmail("alice@example.com")
                .jobId(500L)
                .jobApplicationId(600L)
                .submissionStatus(ReferralStatus.ACCEPTED)
                .lifecycleStatus(ReferralLifecycleState.IN_RECRUITMENT)
                .eligibilityStatus(ReferralEligibilityStatus.ELIGIBLE)
                .notes("Excellent engineering referral")
                .submittedAt(LocalDateTime.now().minusDays(4))
                .updatedAt(LocalDateTime.now().minusHours(2))
                .build();

        when(submissionRepository.findByIdAndCompanyId(10L, companyId)).thenReturn(Optional.of(sub));

        User recruiterUser = User.builder().id(700L).firstName("Sarah").lastName("Recruiter").build();
        User hmUser = User.builder().id(800L).firstName("Mark").lastName("HiringManager").build();

        JobApplication app = JobApplication.builder()
                .id(600L)
                .status(ApplicationStatus.INTERVIEW)
                .assignedRecruiter(recruiterUser)
                .assignedRecruiterId(700L)
                .assignedHiringManager(hmUser)
                .assignedHiringManagerId(800L)
                .nextAction("Panel Interview")
                .nextActionDueAt(LocalDateTime.now().plusDays(1))
                .build();
        when(jobApplicationRepository.findById(600L)).thenReturn(Optional.of(app));

        JobPosting job = JobPosting.builder().id(500L).title("Lead Architect").build();
        when(jobPostingRepository.findById(500L)).thenReturn(Optional.of(job));

        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(200L).companyId(companyId).name("Engineering Drive").build();
        when(campaignRepository.findByIdAndCompanyId(200L, companyId)).thenReturn(Optional.of(campaign));

        User referrer = User.builder().id(300L).firstName("Dave").lastName("Referrer").email("dave@example.com").build();
        when(userRepository.findById(300L)).thenReturn(Optional.of(referrer));

        ReferralLifecycleHistoryEntity history = ReferralLifecycleHistoryEntity.builder()
                .id(1L)
                .referralSubmissionId(10L)
                .fromState(ReferralLifecycleState.SUBMITTED)
                .toState(ReferralLifecycleState.IN_RECRUITMENT)
                .transitionId(ReferralTransitionId.TR_START_RECRUITMENT)
                .occurredAt(LocalDateTime.now().minusDays(2))
                .actorRole("RECRUITER")
                .reason("Started technical screening")
                .build();
        when(historyRepository.findByReferralSubmissionIdOrderByOccurredAtDesc(10L)).thenReturn(List.of(history));

        ApplicationStatusHistory ash = ApplicationStatusHistory.builder()
                .id(101L)
                .application(app)
                .previousStatus(ApplicationStatus.SCREENING)
                .newStatus(ApplicationStatus.INTERVIEW)
                .changedAt(LocalDateTime.now().minusDays(1))
                .actorRole("RECRUITER")
                .reason("Passed phone screen")
                .build();
        when(applicationStatusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(600L)).thenReturn(List.of(ash));

        RecruiterReferralPipelineDetailDto detail = pipelineService.getPipelineDetail(authentication, companyId, 10L);

        assertThat(detail).isNotNull();
        assertThat(detail.getReferral().getSubmissionId()).isEqualTo(10L);
        assertThat(detail.getReferral().getCandidateName()).isEqualTo("Alice Wong");
        assertThat(detail.getAssignedRecruiterName()).isEqualTo("Sarah Recruiter");
        assertThat(detail.getAssignedHiringManagerName()).isEqualTo("Mark HiringManager");
        assertThat(detail.getNextAction()).isEqualTo("Panel Interview");
        assertThat(detail.getNotes()).isEqualTo("Excellent engineering referral");

        // Verify timeline contains submission, lifecycle history, and application status history
        assertThat(detail.getTimeline()).hasSize(3);
        assertThat(detail.getTimeline().get(0).getTitle()).isEqualTo("Referral Submitted");
        assertThat(detail.getTimeline().get(1).getSourceType()).isEqualTo("REFERRAL");
        assertThat(detail.getTimeline().get(2).getSourceType()).isEqualTo("APPLICATION");
    }

    @Test
    @DisplayName("getPipelineDetail throws ReferralNotFoundException when record not found")
    void shouldThrowNotFoundWhenDetailMissing() {
        mockAuthSuccess();
        when(submissionRepository.findByIdAndCompanyId(999L, companyId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pipelineService.getPipelineDetail(authentication, companyId, 999L))
                .isInstanceOf(ReferralNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    @DisplayName("throws ReferralAccessDeniedException when caller lacks REFERRAL_PIPELINE_COMPANY_READ")
    void shouldDenyAccessWhenPermissionMissing() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ), eq(companyId)))
                .thenReturn(false);

        assertThatThrownBy(() -> pipelineService.getPipelineSummary(authentication, companyId))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("REFERRAL_PIPELINE_COMPANY_READ");
    }
}
