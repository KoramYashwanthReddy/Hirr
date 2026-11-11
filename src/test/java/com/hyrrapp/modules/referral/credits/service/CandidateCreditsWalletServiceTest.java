package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.CandidateCreditRewardDto;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditSourceType;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditWalletServiceImpl;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateCreditsWalletServiceTest {

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;

    @Mock
    private ReferralCampaignRepository campaignRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @InjectMocks
    private HirrCreditWalletServiceImpl walletService;

    private UserPrincipal candidatePrincipal;
    private Authentication candidateAuth;

    @BeforeEach
    void setUp() {
        candidatePrincipal = new UserPrincipal(
                77L, "candidate77", "candidate77@hirrapp.com", "pass", "Jane Candidate",
                Role.USER, true, List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
        candidateAuth = new UsernamePasswordAuthenticationToken(candidatePrincipal, null, candidatePrincipal.getAuthorities());
    }

    @Test
    @DisplayName("getMyCreditRewards enriches user rewards with campaign, company, job title and safe status explanations")
    void shouldReturnEnrichedCandidateRewards() {
        ReferralCreditAwardRecordEntity pendingAward = ReferralCreditAwardRecordEntity.builder()
                .id(1L)
                .creditAwardReference("RCA-PEND-7701")
                .companyId(10L)
                .campaignId(20L)
                .jobId(30L)
                .referralSubmissionId(40L)
                .referrerUserId(77L)
                .candidateUserId(99L)
                .accountPositionId(101L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .sourceType(HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .creditQuantity(new BigDecimal("600.00"))
                .availableCreditQuantity(BigDecimal.ZERO)
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .retentionDays(30)
                .retentionStartsAt(LocalDateTime.now().minusDays(5))
                .retentionEndsAt(LocalDateTime.now().plusDays(25))
                .createdAt(LocalDateTime.now().minusDays(5))
                .fraudInvestigationOpen(false)
                .fraudConfirmed(false)
                .build();

        ReferralCreditAwardRecordEntity availableAward = ReferralCreditAwardRecordEntity.builder()
                .id(2L)
                .creditAwardReference("RCA-AVAIL-7702")
                .companyId(10L)
                .campaignId(20L)
                .jobId(30L)
                .referralSubmissionId(41L)
                .referrerUserId(77L)
                .candidateUserId(98L)
                .accountPositionId(101L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .sourceType(HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .creditQuantity(new BigDecimal("400.00"))
                .availableCreditQuantity(new BigDecimal("400.00"))
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .retentionDays(30)
                .maturedAt(LocalDateTime.now().minusDays(2))
                .expirationAt(LocalDateTime.now().plusDays(360))
                .createdAt(LocalDateTime.now().minusDays(35))
                .fraudInvestigationOpen(false)
                .fraudConfirmed(false)
                .build();

        when(creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(77L))
                .thenReturn(List.of(pendingAward, availableAward));

        when(campaignRepository.findById(20L))
                .thenReturn(Optional.of(ReferralCampaignEntity.builder().id(20L).name("Winter Tech Referral Push").build()));

        when(companyRepository.findById(10L))
                .thenReturn(Optional.of(Company.builder().id(10L).name("Acme Software Inc").build()));

        when(jobPostingRepository.findById(30L))
                .thenReturn(Optional.of(JobPosting.builder().id(30L).title("Principal Software Architect").build()));

        // Test fetching all rewards
        Page<CandidateCreditRewardDto> allPage = walletService.getMyCreditRewards("ALL", PageRequest.of(0, 10), candidateAuth);
        assertThat(allPage.getTotalElements()).isEqualTo(2);

        CandidateCreditRewardDto dto1 = allPage.getContent().get(0);
        assertThat(dto1.getCreditAwardReference()).isEqualTo("RCA-PEND-7701");
        assertThat(dto1.getDisplayStatusLabel()).isEqualTo("Awaiting Maturation");
        assertThat(dto1.getStatusExplanation()).contains("30-day retention period");
        assertThat(dto1.getCampaignName()).isEqualTo("Winter Tech Referral Push");
        assertThat(dto1.getCompanyName()).isEqualTo("Acme Software Inc");
        assertThat(dto1.getJobTitle()).isEqualTo("Principal Software Architect");
        assertThat(dto1.isAvailableForRedemption()).isFalse();
        assertThat(dto1.isHasReferralProgress()).isTrue();

        CandidateCreditRewardDto dto2 = allPage.getContent().get(1);
        assertThat(dto2.getCreditAwardReference()).isEqualTo("RCA-AVAIL-7702");
        assertThat(dto2.getDisplayStatusLabel()).isEqualTo("Credits Available");
        assertThat(dto2.isAvailableForRedemption()).isTrue();

        // Test filtering by PENDING
        Page<CandidateCreditRewardDto> pendingPage = walletService.getMyCreditRewards("PENDING", PageRequest.of(0, 10), candidateAuth);
        assertThat(pendingPage.getTotalElements()).isEqualTo(1);
        assertThat(pendingPage.getContent().get(0).getCreditAwardReference()).isEqualTo("RCA-PEND-7701");

        // Test filtering by AVAILABLE
        Page<CandidateCreditRewardDto> availablePage = walletService.getMyCreditRewards("AVAILABLE", PageRequest.of(0, 10), candidateAuth);
        assertThat(availablePage.getTotalElements()).isEqualTo(1);
        assertThat(availablePage.getContent().get(0).getCreditAwardReference()).isEqualTo("RCA-AVAIL-7702");
    }

    @Test
    @DisplayName("Fraud review status is safely presented as Under Review without disclosing sensitive operational signals")
    void shouldSafelyMapFraudReviewState() {
        ReferralCreditAwardRecordEntity fraudReviewAward = ReferralCreditAwardRecordEntity.builder()
                .id(3L)
                .creditAwardReference("RCA-REV-7703")
                .companyId(10L)
                .campaignId(20L)
                .referrerUserId(77L)
                .accountPositionId(101L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .creditQuantity(new BigDecimal("1000.00"))
                .lifecycleState(CreditRewardLifecycleState.SUSPENDED_FRAUD_REVIEW)
                .fraudInvestigationOpen(true)
                .fraudConfirmed(false)
                .createdAt(LocalDateTime.now())
                .build();

        when(creditAwardRepository.findByReferrerUserIdOrderByCreatedAtDesc(77L))
                .thenReturn(List.of(fraudReviewAward));

        Page<CandidateCreditRewardDto> reviewPage = walletService.getMyCreditRewards("UNDER_REVIEW", PageRequest.of(0, 10), candidateAuth);
        assertThat(reviewPage.getTotalElements()).isEqualTo(1);

        CandidateCreditRewardDto dto = reviewPage.getContent().get(0);
        assertThat(dto.getDisplayStatusLabel()).isEqualTo("Under Review");
        assertThat(dto.getStatusExplanation()).isEqualTo("Reward qualification is undergoing routine verification before credits mature.");
        assertThat(dto.isAvailableForRedemption()).isFalse();
    }
}

