package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignLifecycleHistoryEntity;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralCampaignJobRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignLifecycleHistoryRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralPolicyVersionRepository;
import com.hyrrapp.modules.referral.service.impl.ReferralCampaignLifecycleServiceImpl;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 10: Referral Campaign Lifecycle Management Service Tests")
class ReferralCampaignLifecycleServiceTest {

    @Mock
    private ReferralCampaignRepository campaignRepository;

    @Mock
    private ReferralCampaignLifecycleHistoryRepository historyRepository;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @Mock
    private ReferralAuditService auditService;

    @Mock
    private ReferralConfigurationService configurationService;

    @Mock
    private ReferralCampaignJobRepository campaignJobRepository;

    @Mock
    private ReferralPolicyVersionRepository policyVersionRepository;

    private ReferralCampaignLifecycleServiceImpl campaignService;

    private Authentication superAdminAuth;
    private Authentication recruiterAuth;

    @BeforeEach
    void setUp() {
        campaignService = new ReferralCampaignLifecycleServiceImpl(
                campaignRepository,
                historyRepository,
                authorizationService,
                tenantIsolationService,
                auditService,
                configurationService,
                campaignJobRepository,
                policyVersionRepository
        );

        UserPrincipal superAdmin = new UserPrincipal(
                1L, "admin@hyrrapp.com", "secret", "Super", "Admin",
                Role.SUPER_ADMIN, true,
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
        );
        superAdminAuth = new UsernamePasswordAuthenticationToken(superAdmin, null, superAdmin.getAuthorities());

        UserPrincipal recruiter = new UserPrincipal(
                10L, "recruiter@acme.com", "secret", "Alice", "Recruiter",
                Role.RECRUITER, true,
                List.of(new SimpleGrantedAuthority("ROLE_RECRUITER"))
        );
        recruiterAuth = new UsernamePasswordAuthenticationToken(recruiter, null, recruiter.getAuthorities());
    }

    @Test
    @DisplayName("createCampaign: creates campaign in DRAFT status, saves history and emits audit event")
    void shouldCreateCampaignInDraftStatus() {
        when(configurationService.isReferralSubsystemEnabled()).thenReturn(true);
        when(campaignRepository.existsByCompanyIdAndCampaignCode(101L, "CAMP-ENG-2026")).thenReturn(false);
        when(campaignRepository.save(any(ReferralCampaignEntity.class))).thenAnswer(inv -> {
            ReferralCampaignEntity e = inv.getArgument(0);
            e.setId(500L);
            return e;
        });

        ReferralCampaignCreateRequest request = ReferralCampaignCreateRequest.builder()
                .name("Engineering Sprint 2026")
                .campaignCode("CAMP-ENG-2026")
                .bountyAmount(new BigDecimal("1500.00"))
                .currency("USD")
                .startDate(LocalDateTime.now().plusDays(1))
                .endDate(LocalDateTime.now().plusDays(30))
                .description("Hiring senior backend engineers")
                .build();

        ReferralCampaignDto created = campaignService.createCampaign(superAdminAuth, 101L, request);

        assertThat(created).isNotNull();
        assertThat(created.getId()).isEqualTo(500L);
        assertThat(created.getCompanyId()).isEqualTo(101L);
        assertThat(created.getStatus()).isEqualTo(ReferralCampaignStatus.DRAFT);
        assertThat(created.getCampaignCode()).isEqualTo("CAMP-ENG-2026");
        assertThat(created.getBountyAmount()).isEqualByComparingTo("1500.00");

        verify(historyRepository).save(any(ReferralCampaignLifecycleHistoryEntity.class));
        verify(auditService).recordEvent(
                eq(superAdminAuth),
                eq(ReferralAuditEventType.REFERRAL_CAMPAIGN_CREATED),
                eq("REFERRAL_CAMPAIGN"),
                eq(500L),
                isNull(),
                isNull(),
                eq(101L),
                eq(ReferralAuditOutcome.SUCCESS),
                contains("Created referral campaign"),
                isNull(),
                anyMap(),
                isNull(),
                isNull(),
                eq("CAMPAIGN_LIFECYCLE_ENGINE"),
                isNull()
        );
    }

    @Test
    @DisplayName("createCampaign: throws ConflictException when campaign code already exists")
    void shouldThrowConflictWhenCampaignCodeExists() {
        when(configurationService.isReferralSubsystemEnabled()).thenReturn(true);
        when(campaignRepository.existsByCompanyIdAndCampaignCode(101L, "CAMP-EXISTING")).thenReturn(true);

        ReferralCampaignCreateRequest request = ReferralCampaignCreateRequest.builder()
                .name("Duplicate Campaign")
                .campaignCode("CAMP-EXISTING")
                .startDate(LocalDateTime.now())
                .build();

        assertThrows(ReferralConflictException.class, () ->
                campaignService.createCampaign(superAdminAuth, 101L, request));
    }

    @Test
    @DisplayName("createCampaign: throws ValidationException when end date precedes start date")
    void shouldThrowValidationWhenEndDatePrecedesStartDate() {
        when(configurationService.isReferralSubsystemEnabled()).thenReturn(true);

        ReferralCampaignCreateRequest request = ReferralCampaignCreateRequest.builder()
                .name("Invalid Dates Campaign")
                .startDate(LocalDateTime.now().plusDays(10))
                .endDate(LocalDateTime.now().plusDays(5)) // before start
                .build();

        assertThrows(ReferralValidationException.class, () ->
                campaignService.createCampaign(superAdminAuth, 101L, request));
    }

    @Test
    @DisplayName("updateCampaign: in DRAFT permits full updates, in ACTIVE rejects bounty alteration")
    void shouldEnforceFieldImmutabilityPerLifecycleState() {
        ReferralCampaignEntity draftCampaign = ReferralCampaignEntity.builder()
                .id(1L)
                .companyId(101L)
                .name("Draft Camp")
                .status(ReferralCampaignStatus.DRAFT)
                .bountyAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .startDate(LocalDateTime.now())
                .build();

        when(campaignRepository.findByIdAndCompanyId(1L, 101L)).thenReturn(Optional.of(draftCampaign));
        when(campaignRepository.save(any(ReferralCampaignEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReferralCampaignUpdateRequest updateDraft = ReferralCampaignUpdateRequest.builder()
                .bountyAmount(new BigDecimal("2000.00"))
                .name("Draft Camp Renamed")
                .build();

        ReferralCampaignDto updatedDraft = campaignService.updateCampaign(superAdminAuth, 101L, 1L, updateDraft);
        assertThat(updatedDraft.getBountyAmount()).isEqualByComparingTo("2000.00");
        assertThat(updatedDraft.getName()).isEqualTo("Draft Camp Renamed");

        // Now test ACTIVE campaign
        ReferralCampaignEntity activeCampaign = ReferralCampaignEntity.builder()
                .id(2L)
                .companyId(101L)
                .name("Active Camp")
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .startDate(LocalDateTime.now().minusDays(1))
                .build();

        when(campaignRepository.findByIdAndCompanyId(2L, 101L)).thenReturn(Optional.of(activeCampaign));

        ReferralCampaignUpdateRequest illegalBountyChange = ReferralCampaignUpdateRequest.builder()
                .bountyAmount(new BigDecimal("2500.00"))
                .build();

        assertThrows(ReferralDomainException.class, () ->
                campaignService.updateCampaign(superAdminAuth, 101L, 2L, illegalBountyChange));
    }

    @Test
    @DisplayName("evaluateActivationReadiness: checks quota, feature flag, dates, and mandatory fields")
    void shouldEvaluateActivationReadinessChecklist() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(300L)
                .companyId(101L)
                .campaignCode("CAMP-300")
                .name("Readiness Campaign")
                .status(ReferralCampaignStatus.DRAFT)
                .bountyAmount(new BigDecimal("1200.00"))
                .currency("USD")
                .startDate(LocalDateTime.now())
                .endDate(LocalDateTime.now().plusDays(60))
                .build();

        when(campaignRepository.findByIdAndCompanyId(300L, 101L)).thenReturn(Optional.of(campaign));
        when(configurationService.isReferralSubsystemEnabled()).thenReturn(true);
        when(configurationService.evaluateFeatureFlag(any(), eq(ReferralConfigKey.FEATURE_COMPANY_CAMPAIGNS.getKey()), eq(101L)))
                .thenReturn(ReferralFeatureFlagEvaluationDto.builder().enabled(true).build());
        when(campaignRepository.countByCompanyIdAndStatus(101L, ReferralCampaignStatus.ACTIVE)).thenReturn(2L);
        when(campaignJobRepository.countByCampaignIdAndCompanyIdAndStatus(300L, 101L, ReferralCampaignJobStatus.ACTIVE)).thenReturn(1L);

        ReferralCampaignActivationReadinessDto readiness = campaignService.evaluateActivationReadiness(
                superAdminAuth, 101L, 300L);

        assertThat(readiness.isCanActivate()).isTrue();
        assertThat(readiness.getChecks()).hasSize(8);
        assertThat(readiness.getChecks()).allMatch(ActivationCheckItemDto::isPassed);
    }

    @Test
    @DisplayName("transitionCampaignState: permits valid state machine paths and rejects illegal transitions")
    void shouldEnforceExplicitStateMachineTransitions() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(400L)
                .companyId(101L)
                .campaignCode("CAMP-400")
                .name("State Machine Campaign")
                .status(ReferralCampaignStatus.DRAFT)
                .bountyAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .startDate(LocalDateTime.now().plusDays(2))
                .build();

        when(campaignRepository.findByIdAndCompanyId(400L, 101L)).thenReturn(Optional.of(campaign));
        when(campaignRepository.save(any(ReferralCampaignEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. DRAFT -> ARCHIVED is forbidden
        ReferralDomainException ex1 = assertThrows(ReferralDomainException.class, () ->
                campaignService.transitionCampaignState(
                        superAdminAuth, 101L, 400L,
                        ReferralCampaignTransitionRequest.builder()
                                .toStatus(ReferralCampaignStatus.ARCHIVED)
                                .build()
                )
        );
        assertThat(ex1.getRuleId()).isEqualTo("REF-CAMP-004");
        assertThat(ex1.getErrorCode()).isEqualTo("INVALID_STATUS_TRANSITION");

        // 2. DRAFT -> SCHEDULED is allowed
        ReferralCampaignDto scheduled = campaignService.scheduleCampaign(
                superAdminAuth, 101L, 400L, LocalDateTime.now().plusDays(3), null);
        assertThat(scheduled.getStatus()).isEqualTo(ReferralCampaignStatus.SCHEDULED);

        // 3. SCHEDULED -> CANCELLED requires reason
        assertThrows(ReferralValidationException.class, () ->
                campaignService.cancelCampaign(superAdminAuth, 101L, 400L, ""));

        // 4. SCHEDULED -> CANCELLED with valid reason succeeds
        ReferralCampaignDto cancelled = campaignService.cancelCampaign(
                superAdminAuth, 101L, 400L, "Budget reallocation canceled Q4 hiring");
        assertThat(cancelled.getStatus()).isEqualTo(ReferralCampaignStatus.CANCELLED);
        assertThat(cancelled.getCancellationReason()).isEqualTo("Budget reallocation canceled Q4 hiring");

        // 5. CANCELLED -> ARCHIVED is allowed
        ReferralCampaignDto archived = campaignService.archiveCampaign(superAdminAuth, 101L, 400L);
        assertThat(archived.getStatus()).isEqualTo(ReferralCampaignStatus.ARCHIVED);

        // 6. ARCHIVED -> ACTIVE is strictly forbidden (terminal state)
        assertThrows(ReferralDomainException.class, () ->
                campaignService.activateCampaign(superAdminAuth, 101L, 400L));
    }

    @Test
    @DisplayName("runScheduledLifecycleSweep: auto-activates due scheduled campaigns and auto-closes expired active campaigns")
    void shouldExecuteScheduledLifecycleSweep() {
        LocalDateTime now = LocalDateTime.now();

        ReferralCampaignEntity dueCampaign = ReferralCampaignEntity.builder()
                .id(701L)
                .companyId(101L)
                .name("Due to start")
                .status(ReferralCampaignStatus.SCHEDULED)
                .startDate(now.minusMinutes(10))
                .build();

        ReferralCampaignEntity expiredCampaign = ReferralCampaignEntity.builder()
                .id(702L)
                .companyId(101L)
                .name("Expired active")
                .status(ReferralCampaignStatus.ACTIVE)
                .startDate(now.minusDays(30))
                .endDate(now.minusMinutes(5))
                .build();

        when(campaignRepository.findByStatusAndStartDateLessThanEqual(eq(ReferralCampaignStatus.SCHEDULED), any()))
                .thenReturn(List.of(dueCampaign));
        when(campaignRepository.findByStatusAndEndDateLessThanEqual(eq(ReferralCampaignStatus.ACTIVE), any()))
                .thenReturn(List.of(expiredCampaign));

        ReferralCampaignSchedulerSweepResultDto result = campaignService.runScheduledLifecycleSweep(superAdminAuth, null);

        assertThat(result.getActivatedCampaignCount()).isEqualTo(1);
        assertThat(result.getClosedCampaignCount()).isEqualTo(1);
        assertThat(result.getActivatedCampaignIds()).contains(701L);
        assertThat(result.getClosedCampaignIds()).contains(702L);
        assertThat(dueCampaign.getStatus()).isEqualTo(ReferralCampaignStatus.ACTIVE);
        assertThat(expiredCampaign.getStatus()).isEqualTo(ReferralCampaignStatus.CLOSED);

        verify(campaignRepository).save(dueCampaign);
        verify(campaignRepository).save(expiredCampaign);
    }

    @Test
    @DisplayName("Module 78: updateCampaign rejects reward alterations if campaign has attributed candidate referrals")
    void shouldRejectRewardAlterationWhenReferralsAttributed() {
        com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository mockSubRepo =
                mock(com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository.class);
        campaignService.setSubmissionRepository(mockSubRepo);

        ReferralCampaignEntity draftCampaign = ReferralCampaignEntity.builder()
                .id(800L)
                .companyId(101L)
                .name("Draft with Referrals")
                .status(ReferralCampaignStatus.DRAFT)
                .bountyAmount(new BigDecimal("1000.00"))
                .defaultCreditReward(new BigDecimal("1000.00"))
                .currency("USD")
                .startDate(LocalDateTime.now())
                .build();

        when(campaignRepository.findByIdAndCompanyId(800L, 101L)).thenReturn(Optional.of(draftCampaign));
        when(mockSubRepo.countByCompanyIdAndCampaignId(101L, 800L)).thenReturn(3L);

        ReferralCampaignUpdateRequest rewardAlteration = ReferralCampaignUpdateRequest.builder()
                .defaultCreditReward(new BigDecimal("1500.00"))
                .build();

        ReferralDomainException ex = assertThrows(ReferralDomainException.class, () ->
                campaignService.updateCampaign(superAdminAuth, 101L, 800L, rewardAlteration));

        assertThat(ex.getRuleId()).isEqualTo("REF-CAMP-003");
        assertThat(ex.getMessage()).contains("Reward configuration cannot be modified after referrals have been attributed");
    }

    @Test
    @DisplayName("Module 78: getWorkspaceSummary aggregates campaign states and credit rewards correctly")
    void shouldAggregateWorkspaceSummary() {
        com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository mockSubRepo =
                mock(com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository.class);
        com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository mockAwardRepo =
                mock(com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository.class);

        campaignService.setSubmissionRepository(mockSubRepo);
        campaignService.setCreditAwardRecordRepository(mockAwardRepo);

        ReferralCampaignEntity c1 = ReferralCampaignEntity.builder().id(1L).status(ReferralCampaignStatus.ACTIVE).build();
        ReferralCampaignEntity c2 = ReferralCampaignEntity.builder().id(2L).status(ReferralCampaignStatus.DRAFT).build();
        ReferralCampaignEntity c3 = ReferralCampaignEntity.builder().id(3L).status(ReferralCampaignStatus.SCHEDULED).build();

        when(campaignRepository.findByCompanyId(101L)).thenReturn(List.of(c1, c2, c3));

        com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity s1 = com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity.builder()
                .id(10L)
                .lifecycleStatus(com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState.IN_RECRUITMENT)
                .build();
        com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity s2 = com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity.builder()
                .id(11L)
                .lifecycleStatus(com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState.COMPLETED)
                .build();

        when(mockSubRepo.findByCompanyId(101L)).thenReturn(List.of(s1, s2));

        com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity award =
                com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity.builder()
                        .id(20L)
                        .creditQuantity(new BigDecimal("750.00"))
                        .lifecycleState(com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState.AVAILABLE)
                        .fraudInvestigationOpen(false)
                        .fraudConfirmed(false)
                        .build();

        when(mockAwardRepo.findByCompanyIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(award));

        RecruiterReferralWorkspaceSummaryDto summary = campaignService.getWorkspaceSummary(superAdminAuth, 101L);

        assertThat(summary.getTotalCampaigns()).isEqualTo(3);
        assertThat(summary.getActiveCampaigns()).isEqualTo(1);
        assertThat(summary.getDraftCampaigns()).isEqualTo(1);
        assertThat(summary.getScheduledCampaigns()).isEqualTo(1);
        assertThat(summary.getTotalReferralsAttributed()).isEqualTo(2);
        assertThat(summary.getReferralsProgressing()).isEqualTo(1);
        assertThat(summary.getCompletedReferrals()).isEqualTo(1);
        assertThat(summary.getConfirmedQualifyingRewardsCount()).isEqualTo(1L);
        assertThat(summary.getTotalConfirmedCreditRewards()).isEqualByComparingTo("750.00");
    }

    @Test
    @DisplayName("Module 78: getCampaignParticipationSummary aggregates job and activity counts")
    void shouldReturnCampaignParticipationSummary() {
        com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository mockSubRepo =
                mock(com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository.class);
        campaignService.setSubmissionRepository(mockSubRepo);

        ReferralCampaignEntity camp = ReferralCampaignEntity.builder()
                .id(900L)
                .companyId(101L)
                .name("Participation Camp")
                .campaignCode("CAMP-PART")
                .status(ReferralCampaignStatus.ACTIVE)
                .defaultCreditReward(new BigDecimal("600.00"))
                .rewardUnitType(com.hyrrapp.modules.referral.credits.enums.RewardUnitType.HIRR_CREDITS)
                .build();

        when(campaignRepository.findByIdAndCompanyId(900L, 101L)).thenReturn(Optional.of(camp));
        when(campaignJobRepository.countByCampaignIdAndCompanyIdAndStatus(900L, 101L, ReferralCampaignJobStatus.ACTIVE)).thenReturn(2L);
        when(campaignJobRepository.countByCampaignIdAndCompanyId(900L, 101L)).thenReturn(3L);

        com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity s1 = com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity.builder()
                .id(101L)
                .candidateFirstName("Alice")
                .candidateLastName("Walker")
                .lifecycleStatus(com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState.APPLICATION_LINKED)
                .submittedAt(LocalDateTime.now())
                .build();

        when(mockSubRepo.findByCompanyIdAndCampaignId(101L, 900L)).thenReturn(List.of(s1));

        ReferralCampaignParticipationSummaryDto part = campaignService.getCampaignParticipationSummary(superAdminAuth, 101L, 900L);

        assertThat(part.getCampaignId()).isEqualTo(900L);
        assertThat(part.getCampaignCode()).isEqualTo("CAMP-PART");
        assertThat(part.getActiveJobsCount()).isEqualTo(2L);
        assertThat(part.getAssociatedJobsCount()).isEqualTo(3L);
        assertThat(part.getTotalReferralsAttributed()).isEqualTo(1L);
        assertThat(part.getReferralsInEvaluation()).isEqualTo(1L);
        assertThat(part.getConfiguredDefaultCreditReward()).isEqualByComparingTo("600.00");
        assertThat(part.getRecentActivity()).hasSize(1);
        assertThat(part.getRecentActivity().get(0).getCandidateInitials()).isEqualTo("A. W.");
    }
}

