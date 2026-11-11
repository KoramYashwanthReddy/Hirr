package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignJobEntity;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.repository.ReferralCampaignJobRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.service.impl.ReferralCampaignJobServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralCampaignJobServiceTest {

    @Mock
    private ReferralCampaignRepository campaignRepository;

    @Mock
    private ReferralCampaignJobRepository campaignJobRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralAuditService auditService;

    private ReferralCampaignJobServiceImpl jobService;

    private Authentication recruiterAuth;
    private ReferralCampaignEntity activeCampaign;
    private JobPosting validJob;

    @BeforeEach
    void setUp() {
        jobService = new ReferralCampaignJobServiceImpl(
                campaignRepository,
                campaignJobRepository,
                jobPostingRepository,
                tenantIsolationService,
                authorizationService,
                auditService
        );

        UserPrincipal recruiter = new UserPrincipal(
                10L, "recruiter@acme.com", "secret", "Alice", "Recruiter",
                Role.RECRUITER, true,
                List.of(new SimpleGrantedAuthority("ROLE_RECRUITER"))
        );
        recruiterAuth = new UsernamePasswordAuthenticationToken(recruiter, null, recruiter.getAuthorities());

        activeCampaign = ReferralCampaignEntity.builder()
                .id(100L)
                .companyId(101L)
                .campaignCode("CAMP-100")
                .name("Senior Staff Engineering Drive")
                .status(ReferralCampaignStatus.DRAFT)
                .build();

        validJob = JobPosting.builder()
                .id(501L)
                .companyId(101L)
                .title("Senior Backend Engineer")
                .department("Engineering")
                .location("San Francisco, CA")
                .status("ACTIVE")
                .employmentType("FULL_TIME")
                .openingsCount(3)
                .publishedAt(LocalDateTime.now().minusDays(2))
                .expiresAt(LocalDateTime.now().plusDays(30))
                .build();

        TenantContextDescriptor tenantDescriptor = TenantContextDescriptor.builder()
                .tenantId(101L)
                .build();
        lenient().when(tenantIsolationService.resolveTrustedTenantContext(any(), any())).thenReturn(tenantDescriptor);
        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("associateJob: successfully links an active eligible job to campaign")
    void shouldAssociateJobSuccessfully() {
        when(campaignRepository.findById(100L)).thenReturn(Optional.of(activeCampaign));
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(validJob));
        when(campaignJobRepository.findByCampaignIdAndJobId(100L, 501L)).thenReturn(Optional.empty());

        ReferralCampaignJobEntity savedEntity = ReferralCampaignJobEntity.builder()
                .id(1L)
                .campaignId(100L)
                .jobId(501L)
                .companyId(101L)
                .status(ReferralCampaignJobStatus.ACTIVE)
                .displayPriority(10)
                .customNotes("Targeting top quartile talent")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(campaignJobRepository.save(any(ReferralCampaignJobEntity.class))).thenReturn(savedEntity);

        AssociateJobToCampaignRequest request = AssociateJobToCampaignRequest.builder()
                .jobId(501L)
                .displayPriority(10)
                .customNotes("Targeting top quartile talent")
                .build();

        ReferralCampaignJobDto dto = jobService.associateJob(recruiterAuth, 101L, 100L, request);

        assertThat(dto).isNotNull();
        assertThat(dto.getJobId()).isEqualTo(501L);
        assertThat(dto.getJobTitle()).isEqualTo("Senior Backend Engineer");
        assertThat(dto.getAssociationStatus()).isEqualTo(ReferralCampaignJobStatus.ACTIVE);
        assertThat(dto.isEligibleForReferral()).isTrue();

        verify(auditService).recordEvent(
                eq(recruiterAuth),
                any(),
                eq("REFERRAL_CAMPAIGN_JOB"),
                eq(1L),
                isNull(),
                eq(100L),
                eq(101L),
                any(),
                anyString(),
                isNull(),
                anyMap(),
                isNull(),
                isNull(),
                anyString(),
                anyMap()
        );
    }

    @Test
    @DisplayName("associateJob: rejects when target job belongs to a different company tenant")
    void shouldRejectCrossTenantJobAssociation() {
        JobPosting crossTenantJob = JobPosting.builder()
                .id(999L)
                .companyId(202L) // Different company
                .title("Staff Architect")
                .status("ACTIVE")
                .build();

        when(campaignRepository.findById(100L)).thenReturn(Optional.of(activeCampaign));
        when(jobPostingRepository.findById(999L)).thenReturn(Optional.of(crossTenantJob));

        AssociateJobToCampaignRequest request = AssociateJobToCampaignRequest.builder()
                .jobId(999L)
                .build();

        assertThrows(ReferralAccessDeniedException.class, () ->
                jobService.associateJob(recruiterAuth, 101L, 100L, request));

        verify(campaignJobRepository, never()).save(any());
    }

    @Test
    @DisplayName("associateJob: rejects when target job is in DRAFT or EXPIRED status")
    void shouldRejectIneligibleJobAssociation() {
        JobPosting draftJob = JobPosting.builder()
                .id(502L)
                .companyId(101L)
                .title("Unpublished Role")
                .status("DRAFT")
                .build();

        JobPosting expiredJob = JobPosting.builder()
                .id(503L)
                .companyId(101L)
                .title("Expired Role")
                .status("ACTIVE")
                .expiresAt(LocalDateTime.now().minusDays(1))
                .build();

        when(campaignRepository.findById(100L)).thenReturn(Optional.of(activeCampaign));
        when(jobPostingRepository.findById(502L)).thenReturn(Optional.of(draftJob));
        when(jobPostingRepository.findById(503L)).thenReturn(Optional.of(expiredJob));

        AssociateJobToCampaignRequest draftRequest = AssociateJobToCampaignRequest.builder().jobId(502L).build();
        assertThrows(ReferralValidationException.class, () ->
                jobService.associateJob(recruiterAuth, 101L, 100L, draftRequest));

        AssociateJobToCampaignRequest expiredRequest = AssociateJobToCampaignRequest.builder().jobId(503L).build();
        assertThrows(ReferralValidationException.class, () ->
                jobService.associateJob(recruiterAuth, 101L, 100L, expiredRequest));
    }

    @Test
    @DisplayName("associateJob: rejects modification when campaign is in ARCHIVED status")
    void shouldRejectAssociationWhenCampaignArchived() {
        ReferralCampaignEntity archivedCampaign = ReferralCampaignEntity.builder()
                .id(105L)
                .companyId(101L)
                .status(ReferralCampaignStatus.ARCHIVED)
                .build();

        when(campaignRepository.findById(105L)).thenReturn(Optional.of(archivedCampaign));

        AssociateJobToCampaignRequest request = AssociateJobToCampaignRequest.builder().jobId(501L).build();

        assertThrows(ReferralDomainException.class, () ->
                jobService.associateJob(recruiterAuth, 101L, 105L, request));
    }

    @Test
    @DisplayName("associateJob: rejects when job is already actively associated, reactivates if REMOVED")
    void shouldHandleDuplicateAndReactivation() {
        when(campaignRepository.findById(100L)).thenReturn(Optional.of(activeCampaign));
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(validJob));

        ReferralCampaignJobEntity activeEntity = ReferralCampaignJobEntity.builder()
                .id(10L)
                .campaignId(100L)
                .jobId(501L)
                .companyId(101L)
                .status(ReferralCampaignJobStatus.ACTIVE)
                .build();

        when(campaignJobRepository.findByCampaignIdAndJobId(100L, 501L)).thenReturn(Optional.of(activeEntity));

        AssociateJobToCampaignRequest request = AssociateJobToCampaignRequest.builder().jobId(501L).build();
        assertThrows(ReferralDomainException.class, () ->
                jobService.associateJob(recruiterAuth, 101L, 100L, request));

        // Test reactivation when status is REMOVED
        ReferralCampaignJobEntity removedEntity = ReferralCampaignJobEntity.builder()
                .id(11L)
                .campaignId(100L)
                .jobId(501L)
                .companyId(101L)
                .status(ReferralCampaignJobStatus.REMOVED)
                .build();

        when(campaignJobRepository.findByCampaignIdAndJobId(100L, 501L)).thenReturn(Optional.of(removedEntity));
        when(campaignJobRepository.save(any(ReferralCampaignJobEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReferralCampaignJobDto reactivated = jobService.associateJob(recruiterAuth, 101L, 100L, request);
        assertThat(reactivated.getAssociationStatus()).isEqualTo(ReferralCampaignJobStatus.ACTIVE);
    }

    @Test
    @DisplayName("removeJobAssociation: updates status to REMOVED and emits audit event")
    void shouldRemoveJobAssociationSuccessfully() {
        when(campaignRepository.findById(100L)).thenReturn(Optional.of(activeCampaign));

        ReferralCampaignJobEntity existing = ReferralCampaignJobEntity.builder()
                .id(15L)
                .campaignId(100L)
                .jobId(501L)
                .companyId(101L)
                .status(ReferralCampaignJobStatus.ACTIVE)
                .build();

        when(campaignJobRepository.findByCompanyIdAndCampaignIdAndJobId(101L, 100L, 501L))
                .thenReturn(Optional.of(existing));
        when(campaignJobRepository.save(any(ReferralCampaignJobEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReferralCampaignJobDto removed = jobService.removeJobAssociation(recruiterAuth, 101L, 100L, 501L);

        assertThat(removed.getAssociationStatus()).isEqualTo(ReferralCampaignJobStatus.REMOVED);
        verify(auditService).recordEvent(any(), any(), any(), eq(15L), any(), eq(100L), eq(101L), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("searchAvailableJobs: returns paginated company jobs annotated with association and eligibility")
    void shouldSearchAvailableJobs() {
        when(campaignRepository.findById(100L)).thenReturn(Optional.of(activeCampaign));
        when(campaignJobRepository.findActiveJobIdsByCampaignAndCompany(100L, 101L))
                .thenReturn(List.of(501L));

        JobPosting job2 = JobPosting.builder()
                .id(502L)
                .companyId(101L)
                .title("Product Manager")
                .status("DRAFT")
                .build();

        Page<JobPosting> page = new PageImpl<>(List.of(validJob, job2), PageRequest.of(0, 10), 2);
        when(jobPostingRepository.searchCompanyJobs(eq(101L), eq("Eng"), any(), any(), any(), any()))
                .thenReturn(page);

        Page<AvailableJobSummaryDto> result = jobService.searchAvailableJobs(
                recruiterAuth, 101L, 100L, "Eng", PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(2);

        AvailableJobSummaryDto item1 = result.getContent().getFirst();
        assertThat(item1.getJobId()).isEqualTo(501L);
        assertThat(item1.isAlreadyAssociated()).isTrue();
        assertThat(item1.isEligibleForReferral()).isTrue();

        AvailableJobSummaryDto item2 = result.getContent().get(1);
        assertThat(item2.getJobId()).isEqualTo(502L);
        assertThat(item2.isAlreadyAssociated()).isFalse();
        assertThat(item2.isEligibleForReferral()).isFalse();
        assertThat(item2.getIneligibilityReason()).contains("DRAFT");
    }

    @Test
    @DisplayName("hasEligibleActiveJobs: accurately identifies presence of active eligible jobs")
    void shouldCheckHasEligibleActiveJobs() {
        ReferralCampaignJobEntity activeJob = ReferralCampaignJobEntity.builder()
                .id(1L)
                .campaignId(100L)
                .jobId(501L)
                .companyId(101L)
                .status(ReferralCampaignJobStatus.ACTIVE)
                .jobPosting(validJob)
                .build();

        when(campaignJobRepository.findByCampaignIdAndCompanyIdAndStatusOrderByDisplayPriorityDescCreatedAtDesc(
                100L, 101L, ReferralCampaignJobStatus.ACTIVE))
                .thenReturn(List.of(activeJob));

        boolean hasJobs = jobService.hasEligibleActiveJobs(101L, 100L);
        assertThat(hasJobs).isTrue();

        // Expired job case
        JobPosting expired = JobPosting.builder()
                .id(501L)
                .companyId(101L)
                .status("ACTIVE")
                .expiresAt(LocalDateTime.now().minusMinutes(5))
                .build();
        activeJob.setJobPosting(expired);

        boolean expiredHasJobs = jobService.hasEligibleActiveJobs(101L, 100L);
        assertThat(expiredHasJobs).isFalse();
    }
}

