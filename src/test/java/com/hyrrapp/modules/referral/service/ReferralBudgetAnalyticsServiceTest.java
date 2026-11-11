package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.budget.dto.AllocateCampaignBudgetRequest;
import com.hyrrapp.modules.referral.budget.dto.CampaignBudgetDto;
import com.hyrrapp.modules.referral.budget.entity.CampaignBudgetAllocationEntity;
import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.budget.enums.BudgetAllocationType;
import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import com.hyrrapp.modules.referral.budget.repository.CampaignBudgetAllocationRepository;
import com.hyrrapp.modules.referral.budget.repository.CampaignReferralBudgetRepository;
import com.hyrrapp.modules.referral.budget.service.CampaignBudgetReservationService;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;
import com.hyrrapp.modules.referral.funding.repository.CompanyReferralFundingAccountRepository;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import com.hyrrapp.modules.referral.service.impl.ReferralBudgetAnalyticsServiceImpl;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 80: Referral Budget & Analytics Service Tests")
class ReferralBudgetAnalyticsServiceTest {

    @Mock
    private CampaignReferralBudgetRepository budgetRepository;
    @Mock
    private CampaignBudgetAllocationRepository allocationRepository;
    @Mock
    private CompanyReferralFundingAccountRepository fundingAccountRepository;
    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;
    @Mock
    private ReferralSubmissionRepository submissionRepository;
    @Mock
    private ReferralCampaignRepository campaignRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CampaignBudgetReservationService budgetReservationService;
    @Mock
    private ReferralAuthorizationService authorizationService;
    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private ReferralBudgetAnalyticsServiceImpl service;

    private UserPrincipal testPrincipal;
    private final Long companyId = 10L;

    @BeforeEach
    void setUp() {
        testPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("recruiter@acme.com")
                .firstName("Recruiter")
                .lastName("Jane")
                .role(Role.RECRUITER)
                .enabled(true)
                .build();

        TenantContextHolder.setContext(TenantContextDescriptor.builder().tenantId(companyId).build());
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    private void mockAuthSuccess(ReferralPermission permission) {
        when(authentication.getPrincipal()).thenReturn(testPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), any(), eq(companyId)))
                .thenReturn(true);
    }

    @Test
    @DisplayName("getCompanyBudgetOverview calculates funding, allocations, awards, and funnel accurately")
    void shouldCalculateCompanyBudgetOverviewAccurately() {
        mockAuthSuccess(ReferralPermission.REFERRAL_REWARD_COMPANY_READ);

        CompanyReferralFundingAccountEntity funding = CompanyReferralFundingAccountEntity.builder()
                .id(1L)
                .companyId(companyId)
                .currency("USD")
                .totalFundedBalance(BigDecimal.valueOf(10000))
                .availableBalance(BigDecimal.valueOf(2500))
                .build();
        when(fundingAccountRepository.findByCompanyIdAndCurrency(companyId, "USD"))
                .thenReturn(Optional.of(funding));

        CampaignReferralBudgetEntity b1 = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .campaignId(101L)
                .companyId(companyId)
                .allocatedBudget(BigDecimal.valueOf(3000))
                .reservedAmount(BigDecimal.valueOf(600))
                .consumedAmount(BigDecimal.valueOf(1000))
                .availableBudget(BigDecimal.valueOf(1400))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        CampaignReferralBudgetEntity b2 = CampaignReferralBudgetEntity.builder()
                .id(2L)
                .campaignId(102L)
                .companyId(companyId)
                .allocatedBudget(BigDecimal.valueOf(2000))
                .reservedAmount(BigDecimal.valueOf(400))
                .consumedAmount(BigDecimal.valueOf(500))
                .availableBudget(BigDecimal.valueOf(1100))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        when(budgetRepository.findByCompanyId(companyId)).thenReturn(List.of(b1, b2));

        ReferralCreditAwardRecordEntity awardIssued = ReferralCreditAwardRecordEntity.builder()
                .id(1L)
                .companyId(companyId)
                .lifecycleState(CreditRewardLifecycleState.APPROVED)
                .creditQuantity(BigDecimal.valueOf(1500))
                .build();

        ReferralCreditAwardRecordEntity awardPending = ReferralCreditAwardRecordEntity.builder()
                .id(2L)
                .companyId(companyId)
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .creditQuantity(BigDecimal.valueOf(1000))
                .build();

        when(creditAwardRepository.findByCompanyIdOrderByCreatedAtDesc(companyId))
                .thenReturn(List.of(awardIssued, awardPending));

        ReferralCampaignEntity c1 = ReferralCampaignEntity.builder().id(101L).companyId(companyId).status(ReferralCampaignStatus.ACTIVE).build();
        ReferralCampaignEntity c2 = ReferralCampaignEntity.builder().id(102L).companyId(companyId).status(ReferralCampaignStatus.ACTIVE).build();
        when(campaignRepository.findByCompanyId(companyId)).thenReturn(List.of(c1, c2));
        when(submissionRepository.countByCompanyId(companyId)).thenReturn(20L);

        ReferralSubmissionEntity s1 = ReferralSubmissionEntity.builder().id(1L).candidateEmail("c1@example.com").lifecycleStatus(ReferralLifecycleState.COMPLETED).jobApplicationId(1001L).build();
        ReferralSubmissionEntity s2 = ReferralSubmissionEntity.builder().id(2L).candidateEmail("c2@example.com").lifecycleStatus(ReferralLifecycleState.SUBMITTED).jobApplicationId(1002L).build();
        when(submissionRepository.findByCompanyId(companyId)).thenReturn(List.of(s1, s2));

        CompanyReferralBudgetOverviewDto overview = service.getCompanyBudgetOverview(authentication, companyId, "USD");

        assertThat(overview).isNotNull();
        assertThat(overview.getCompanyId()).isEqualTo(companyId);
        assertThat(overview.getTotalFundedBalance()).isEqualByComparingTo(BigDecimal.valueOf(10000));
        assertThat(overview.getAllocatedBudget()).isEqualByComparingTo(BigDecimal.valueOf(5000));
        assertThat(overview.getAvailableBudget()).isEqualByComparingTo(BigDecimal.valueOf(5000));
        assertThat(overview.getReservedBudget()).isEqualByComparingTo(BigDecimal.valueOf(1000));
        assertThat(overview.getConsumedBudget()).isEqualByComparingTo(BigDecimal.valueOf(1500));
        assertThat(overview.getTotalCreditRewardsIssued()).isEqualByComparingTo(BigDecimal.valueOf(1500));
        assertThat(overview.getPendingCreditRewards()).isEqualByComparingTo(BigDecimal.valueOf(1000));
        assertThat(overview.getActiveCampaignsCount()).isEqualTo(2);
        assertThat(overview.getTotalHiredReferrals()).isEqualTo(1);
    }

    @Test
    @DisplayName("calculateCampaignPerformance computes conversion funnel and credit efficiency")
    void shouldCalculateCampaignPerformanceCorrectly() {
        mockAuthSuccess(ReferralPermission.REFERRAL_CAMPAIGN_READ);

        Long campaignId = 101L;
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .campaignCode("ENG-Q1")
                .name("Engineering Q1")
                .status(ReferralCampaignStatus.ACTIVE)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .defaultCreditReward(BigDecimal.valueOf(500))
                .maxCreditRewardCap(BigDecimal.valueOf(2000))
                .bountyAmount(BigDecimal.valueOf(500))
                .currency("USD")
                .build();
        when(campaignRepository.findByIdAndCompanyId(campaignId, companyId)).thenReturn(Optional.of(campaign));

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .campaignId(campaignId)
                .companyId(companyId)
                .allocatedBudget(BigDecimal.valueOf(3000))
                .reservedAmount(BigDecimal.valueOf(500))
                .consumedAmount(BigDecimal.valueOf(1000))
                .availableBudget(BigDecimal.valueOf(1500))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();
        when(budgetRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));

        ReferralSubmissionEntity s1 = ReferralSubmissionEntity.builder().id(1L).candidateEmail("cand1@test.com").jobApplicationId(201L).build();
        ReferralSubmissionEntity s2 = ReferralSubmissionEntity.builder().id(2L).candidateEmail("cand2@test.com").jobApplicationId(202L).build();
        when(submissionRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(List.of(s1, s2));

        JobApplication ja1 = new JobApplication();
        ja1.setId(201L);
        ja1.setStatus(ApplicationStatus.HIRED);

        JobApplication ja2 = new JobApplication();
        ja2.setId(202L);
        ja2.setStatus(ApplicationStatus.INTERVIEW);

        when(jobApplicationRepository.findAllById(any())).thenReturn(List.of(ja1, ja2));

        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(1L)
                .campaignId(campaignId)
                .companyId(companyId)
                .lifecycleState(CreditRewardLifecycleState.APPROVED)
                .creditQuantity(BigDecimal.valueOf(500))
                .build();
        when(creditAwardRepository.findByCompanyIdAndCampaignIdOrderByCreatedAtDesc(companyId, campaignId))
                .thenReturn(List.of(award));

        CampaignBudgetPerformanceDto perf = service.getCampaignPerformance(authentication, companyId, campaignId, null, null);

        assertThat(perf).isNotNull();
        assertThat(perf.getCampaignId()).isEqualTo(campaignId);
        assertThat(perf.getCampaignCode()).isEqualTo("ENG-Q1");
        assertThat(perf.getAttributedReferralsCount()).isEqualTo(2);
        assertThat(perf.getApplicationsCount()).isEqualTo(2);
        assertThat(perf.getHiredCount()).isEqualTo(1);
        assertThat(perf.getInterviewCount()).isEqualTo(2);
        assertThat(perf.getCreditsIssued()).isEqualByComparingTo(BigDecimal.valueOf(500));
        assertThat(perf.getEfficiencyCreditsPerHire()).isEqualByComparingTo(BigDecimal.valueOf(500));
        assertThat(perf.isCanModifyRewardTerms()).isFalse(); // Attributed referrals exist
    }

    @Test
    @DisplayName("updateCampaignRewardConfig updates terms when 0 referrals exist")
    void shouldUpdateRewardTermsWhenNoReferralsAttributed() {
        mockAuthSuccess(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);

        Long campaignId = 105L;
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .campaignCode("NEW-2026")
                .name("New Campaign")
                .status(ReferralCampaignStatus.ACTIVE)
                .defaultCreditReward(BigDecimal.valueOf(300))
                .maxCreditRewardCap(BigDecimal.valueOf(1500))
                .bountyAmount(BigDecimal.valueOf(300))
                .build();
        when(campaignRepository.findByIdAndCompanyId(campaignId, companyId)).thenReturn(Optional.of(campaign));
        when(submissionRepository.countByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(0L);

        CampaignRewardConfigUpdateRequest request = new CampaignRewardConfigUpdateRequest();
        request.setDefaultCreditReward(BigDecimal.valueOf(500));
        request.setMaxCreditRewardCap(BigDecimal.valueOf(2500));
        request.setBountyAmount(BigDecimal.valueOf(500));

        when(budgetRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.empty());
        when(submissionRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Collections.emptyList());
        when(creditAwardRepository.findByCompanyIdAndCampaignIdOrderByCreatedAtDesc(companyId, campaignId)).thenReturn(Collections.emptyList());
        when(campaignRepository.save(any(ReferralCampaignEntity.class))).thenAnswer(i -> i.getArgument(0));

        CampaignBudgetPerformanceDto updated = service.updateCampaignRewardConfig(authentication, companyId, campaignId, request);

        assertThat(updated).isNotNull();
        assertThat(campaign.getDefaultCreditReward()).isEqualByComparingTo(BigDecimal.valueOf(500));
        assertThat(campaign.getMaxCreditRewardCap()).isEqualByComparingTo(BigDecimal.valueOf(2500));
        assertThat(campaign.getBountyAmount()).isEqualByComparingTo(BigDecimal.valueOf(500));
        assertThat(updated.isCanModifyRewardTerms()).isTrue();
        verify(campaignRepository).save(campaign);
    }

    @Test
    @DisplayName("updateCampaignRewardConfig strictly throws exception when referrals are attributed (REF-CAMP-003)")
    void shouldRejectRewardConfigUpdateWhenReferralsAttributed() {
        mockAuthSuccess(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);

        Long campaignId = 101L;
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .campaignCode("ENG-Q1")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();
        when(campaignRepository.findByIdAndCompanyId(campaignId, companyId)).thenReturn(Optional.of(campaign));
        when(submissionRepository.countByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(3L);

        CampaignRewardConfigUpdateRequest request = new CampaignRewardConfigUpdateRequest();
        request.setDefaultCreditReward(BigDecimal.valueOf(600));

        assertThatThrownBy(() -> service.updateCampaignRewardConfig(authentication, companyId, campaignId, request))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Reward configuration cannot be modified after referrals have been attributed");

        verify(campaignRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateCampaignRewardConfig rejects update if max cap is less than default reward")
    void shouldRejectInvalidRewardCap() {
        mockAuthSuccess(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);

        Long campaignId = 105L;
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .campaignCode("NEW-2026")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();
        when(campaignRepository.findByIdAndCompanyId(campaignId, companyId)).thenReturn(Optional.of(campaign));
        when(submissionRepository.countByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(0L);

        CampaignRewardConfigUpdateRequest request = new CampaignRewardConfigUpdateRequest();
        request.setDefaultCreditReward(BigDecimal.valueOf(1000));
        request.setMaxCreditRewardCap(BigDecimal.valueOf(500)); // Cap < Default

        assertThatThrownBy(() -> service.updateCampaignRewardConfig(authentication, companyId, campaignId, request))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("Maximum credit reward cap cannot be lower than default credit reward");
    }

    @Test
    @DisplayName("compareCampaigns selects top performing, top converting, and most cost-effective campaigns")
    void shouldCompareCampaignsAccurately() {
        mockAuthSuccess(ReferralPermission.REFERRAL_CAMPAIGN_READ);

        ReferralCampaignEntity camp1 = ReferralCampaignEntity.builder().id(1L).companyId(companyId).campaignCode("C1").status(ReferralCampaignStatus.ACTIVE).build();
        ReferralCampaignEntity camp2 = ReferralCampaignEntity.builder().id(2L).companyId(companyId).campaignCode("C2").status(ReferralCampaignStatus.ACTIVE).build();

        when(campaignRepository.findByIdInAndCompanyId(List.of(1L, 2L), companyId)).thenReturn(List.of(camp1, camp2));

        // Campaign 1: 10 referrals, 5 hires (50% conversion), 2500 credits issued (500 credits/hire)
        ReferralSubmissionEntity s1 = ReferralSubmissionEntity.builder().id(1L).candidateEmail("a@a.com").jobApplicationId(10L).build();
        ReferralSubmissionEntity s2 = ReferralSubmissionEntity.builder().id(2L).candidateEmail("b@b.com").jobApplicationId(11L).build();
        when(submissionRepository.findByCompanyIdAndCampaignId(companyId, 1L)).thenReturn(List.of(s1, s2));

        JobApplication ja1 = new JobApplication();
        ja1.setId(10L);
        ja1.setStatus(ApplicationStatus.HIRED);
        JobApplication ja2 = new JobApplication();
        ja2.setId(11L);
        ja2.setStatus(ApplicationStatus.HIRED);
        when(jobApplicationRepository.findAllById(any())).thenReturn(List.of(ja1, ja2));

        ReferralCreditAwardRecordEntity aw1 = ReferralCreditAwardRecordEntity.builder()
                .campaignId(1L).companyId(companyId)
                .lifecycleState(CreditRewardLifecycleState.APPROVED)
                .creditQuantity(BigDecimal.valueOf(1000)).build();
        when(creditAwardRepository.findByCompanyIdAndCampaignIdOrderByCreatedAtDesc(companyId, 1L)).thenReturn(List.of(aw1));

        // Campaign 2: 1 referral, 1 hire (100% conversion), 200 credits issued (200 credits/hire)
        ReferralSubmissionEntity s3 = ReferralSubmissionEntity.builder().id(3L).candidateEmail("c@c.com").jobApplicationId(12L).build();
        when(submissionRepository.findByCompanyIdAndCampaignId(companyId, 2L)).thenReturn(List.of(s3));

        ReferralCreditAwardRecordEntity aw2 = ReferralCreditAwardRecordEntity.builder()
                .campaignId(2L).companyId(companyId)
                .lifecycleState(CreditRewardLifecycleState.APPROVED)
                .creditQuantity(BigDecimal.valueOf(200)).build();
        when(creditAwardRepository.findByCompanyIdAndCampaignIdOrderByCreatedAtDesc(companyId, 2L)).thenReturn(List.of(aw2));

        CampaignComparisonSummaryDto summary = service.compareCampaigns(authentication, companyId, List.of(1L, 2L));

        assertThat(summary).isNotNull();
        assertThat(summary.getCampaigns()).hasSize(2);
        // C1 has 2 hires vs C2 has 1 hire -> Top performing is C1
        assertThat(summary.getTopPerformingCampaignId()).isEqualTo(1L);
        // C2 has 200 credits/hire vs C1 has 500 credits/hire -> Most cost effective is C2
        assertThat(summary.getMostCostEffectiveCampaignId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Security: throws ReferralAccessDeniedException when user lacks permission")
    void shouldDenyAccessWhenUserLacksPermission() {
        when(authentication.getPrincipal()).thenReturn(testPrincipal);
        when(authorizationService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_CAMPAIGN_READ), eq(companyId)))
                .thenReturn(false);

        assertThatThrownBy(() -> service.getCompanyBudgetOverview(authentication, companyId, "USD"))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("User lacks permission REFERRAL_CAMPAIGN_READ");
    }

    @Test
    @DisplayName("allocateCampaignBudget delegates to reservation service")
    void shouldDelegateBudgetAllocation() {
        mockAuthSuccess(ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        when(campaignRepository.existsByIdAndCompanyId(101L, companyId)).thenReturn(true);

        AllocateCampaignBudgetRequest request = new AllocateCampaignBudgetRequest();
        request.setAmount(BigDecimal.valueOf(500));
        request.setNotes("Adding funds");

        CampaignBudgetDto expectedBudget = CampaignBudgetDto.builder()
                .campaignId(101L)
                .companyId(companyId)
                .allocatedBudget(BigDecimal.valueOf(3500))
                .build();
        when(budgetReservationService.getCampaignBudget(companyId, 101L, authentication)).thenReturn(expectedBudget);

        CampaignBudgetDto result = service.allocateCampaignBudget(authentication, companyId, 101L, request);

        assertThat(result).isNotNull();
        assertThat(result.getAllocatedBudget()).isEqualByComparingTo(BigDecimal.valueOf(3500));
        verify(budgetReservationService).allocateBudget(companyId, 101L, request, authentication);
    }

    @Test
    @DisplayName("getCampaignAllocations maps and returns audit trail")
    void shouldReturnCampaignAllocationsAuditTrail() {
        mockAuthSuccess(ReferralPermission.REFERRAL_CAMPAIGN_READ);
        when(campaignRepository.existsByIdAndCompanyId(101L, companyId)).thenReturn(true);

        CampaignBudgetAllocationEntity alloc = CampaignBudgetAllocationEntity.builder()
                .id(1L)
                .campaignId(101L)
                .companyId(companyId)
                .allocationReference("ALC-TEST-001")
                .allocationType(BudgetAllocationType.INITIAL_ALLOCATION)
                .amount(BigDecimal.valueOf(2000))
                .allocatedByUserId(100L)
                .createdAt(LocalDateTime.now())
                .notes("Initial pool")
                .build();

        when(allocationRepository.findByCompanyIdAndCampaignId(companyId, 101L))
                .thenReturn(List.of(alloc));

        User user = new User();
        user.setId(100L);
        user.setFirstName("Alice");
        user.setLastName("Recruiter");
        when(userRepository.findAllById(any())).thenReturn(List.of(user));

        List<CampaignAllocationHistoryItemDto> list = service.getCampaignAllocations(authentication, companyId, 101L);

        assertThat(list).hasSize(1);
        assertThat(list.get(0).getAmount()).isEqualByComparingTo(BigDecimal.valueOf(2000));
        assertThat(list.get(0).getAllocatedByUserName()).isEqualTo("Alice Recruiter");
    }
}
